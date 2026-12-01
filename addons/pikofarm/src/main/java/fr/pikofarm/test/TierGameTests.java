package fr.pikofarm.test;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.SynthesisMath;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.disintegrator.DisintegratorBlockEntity;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les paliers des machines a modules : les kits de Piko, le lot de N traitements, la plage du spectrometre, le butin. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TierGameTests {
    private static final BlockPos MACHINE = new BlockPos(1, 1, 1);
    private static final Dna IRON = new Dna(PikoFarm.id("iron"), 50);

    private TierGameTests() {}

    /** Le kit de Piko, au clic droit d'un joueur sur la machine. */
    private static InteractionResult useKit(GameTestHelper helper, BlockPos pos, String kit) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", kit)));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        return stack.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
    }

    static <T extends FarmMachineBlockEntity> T place(GameTestHelper helper, BlockPos pos, Block block, MachineTier tier) {
        helper.setBlock(pos, block.defaultBlockState().setValue(MachineTier.PROPERTY, tier));
        @SuppressWarnings("unchecked")
        T machine = (T) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        return machine;
    }

    private static SynthesizerBlockEntity ultimateSynthesizer(GameTestHelper helper, int matter) {
        SynthesizerBlockEntity machine = place(helper, MACHINE, FarmBlocks.SYNTHESIZER.get(), MachineTier.ULTIMATE);
        machine.useRandom(WasteGameTests.neverFails());
        machine.items().setStackInSlot(SynthesizerBlockEntity.VIAL, DnaVialItem.of(IRON));
        machine.items().setStackInSlot(SynthesizerBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), matter));
        machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        return machine;
    }

    /** Les trois machines a modules prennent le kit avance ; la reserve suit le lot (le spectrometre n'en fait pas). */
    @GameTest(template = "empty")
    public static void modularMachinesTakeTheKit(GameTestHelper helper) {
        List<Block> machines = List.of(FarmBlocks.DISINTEGRATOR.get(), FarmBlocks.SPECTROMETER.get(), FarmBlocks.SYNTHESIZER.get());
        int[] capacities = {DisintegratorBlockEntity.CAPACITY * 3, SpectrometerBlockEntity.CAPACITY, SynthesizerBlockEntity.CAPACITY * 3};
        for (int i = 0; i < machines.size(); i++) {
            BlockPos pos = new BlockPos(i, 1, 1);
            helper.setBlock(pos, machines.get(i));
            InteractionResult result = useKit(helper, pos, "advanced_tier_kit");
            String name = BuiltInRegistries.BLOCK.getKey(machines.get(i)).getPath();
            helper.assertValueEqual(result, InteractionResult.CONSUME, "le kit monte " + name);
            helper.assertValueEqual(helper.getBlockState(pos).getValue(MachineTier.PROPERTY), MachineTier.ADVANCED, "palier de " + name);
            FarmMachineBlockEntity machine = (FarmMachineBlockEntity) helper.getBlockEntity(pos);
            helper.assertValueEqual(machine.tier(), MachineTier.ADVANCED, "le bloc-entite lit le palier de " + name);
            helper.assertValueEqual(machine.getEnergy().getMaxEnergyStored(), capacities[i], "reserve de " + name);
        }
        helper.succeed();
    }

    /** Le kit pose en plein cycle : le meme bloc-entite garde son energie, sa progression et ses cases. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void tierKitKeepsEnergyAndProgress(GameTestHelper helper) {
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, MACHINE, DnaVialItem.of(IRON), 4, true);
        int[] before = new int[2];
        helper.runAtTickTime(40, () -> {
            before[0] = machine.getEnergy().getEnergyStored();
            before[1] = machine.guiValue(PikoGuiValueIds.PROGRESS);
            helper.assertTrue(before[1] > 20, "la synthese avance ; obtenu " + before[1]);
            helper.assertValueEqual(useKit(helper, MACHINE, "advanced_tier_kit"), InteractionResult.CONSUME, "le kit monte la machine");
        });
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(helper.getBlockEntity(MACHINE) == machine, "le kit garde le meme bloc-entite");
            helper.assertValueEqual(machine.getEnergy().getMaxEnergyStored(), SynthesizerBlockEntity.CAPACITY * 3, "la reserve triple");
            helper.assertTrue(machine.getEnergy().getEnergyStored() >= before[0] - 1_000,
                    "l'energie reste : " + before[0] + " avant, " + machine.getEnergy().getEnergyStored() + " apres");
            helper.assertTrue(machine.guiValue(PikoGuiValueIds.PROGRESS) >= before[1], "la progression reprend");
            helper.assertValueEqual(DnaVialItem.dna(machine.items().getStackInSlot(SynthesizerBlockEntity.VIAL)).orElse(null), IRON,
                    "la fiole reste");
            helper.succeed();
        });
    }

    /** Ultime : un cycle de meme duree fait 7 lingots, use 7 fois le catalyseur et prend 7 x 2 matieres. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void ultimateSynthesizerMakesSeven(GameTestHelper helper) {
        SynthesizerBlockEntity machine = ultimateSynthesizer(helper, 28);
        helper.runAtTickTime(600, () -> helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT).isEmpty(),
                "le cycle dure toujours 632 ticks"));
        helper.runAtTickTime(660, () -> {
            ItemStack out = machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 7, "7 lingots de fer, obtenu " + out);
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).getDamageValue(), 7, "7 usages");
            helper.assertValueEqual(machine.matter(), 14, "14 matieres prises sur 28");
            helper.succeed();
        });
    }

    /** Le lot se regle sur ce qui est la : 6 matieres font 3 lingots, a 3 fois l'energie par tick. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void batchShrinksToWhatIsThere(GameTestHelper helper) {
        SynthesizerBlockEntity machine = ultimateSynthesizer(helper, 6);
        helper.runAtTickTime(40, () -> helper.assertValueEqual(machine.guiValue(FarmGuiValues.ENERGY_PER_TICK),
                3 * SynthesisMath.energyPerTick(95, IRON.quality(), 1.0), "3 traitements, 3 fois l'energie"));
        helper.runAtTickTime(660, () -> {
            ItemStack out = machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 3, "3 lingots de fer, obtenu " + out);
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).getDamageValue(), 3, "3 usages");
            helper.assertValueEqual(machine.matter(), 0, "toute la matiere est prise");
            helper.succeed();
        });
    }

    /** Le lot s'arrete aux usages qui restent au catalyseur : 2 usages, 2 lingots, et le catalyseur se casse. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void batchStopsAtCatalystUses(GameTestHelper helper) {
        SynthesizerBlockEntity machine = ultimateSynthesizer(helper, 28);
        machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).setDamageValue(14);
        helper.runAtTickTime(660, () -> {
            ItemStack out = machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 2, "2 lingots de fer, obtenu " + out);
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).isEmpty(), "le catalyseur est use");
            helper.assertValueEqual(machine.matter(), 24, "2 x 2 matieres prises");
            helper.succeed();
        });
    }

    /** Ultime : 56 pierres deviennent 7 matieres en un cycle de 100 ticks. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ultimateDisintegratorTakesFiftySix(GameTestHelper helper) {
        DisintegratorBlockEntity machine = place(helper, MACHINE, FarmBlocks.DISINTEGRATOR.get(), MachineTier.ULTIMATE);
        machine.items().setStackInSlot(DisintegratorBlockEntity.INPUT, new ItemStack(Items.COBBLESTONE, 60));
        helper.runAtTickTime(110, () -> {
            ItemStack out = machine.items().getStackInSlot(DisintegratorBlockEntity.OUTPUT);
            helper.assertTrue(out.is(FarmItems.RAW_MATTER.get()) && out.getCount() == 7, "7 matieres brutes, obtenu " + out);
            helper.assertValueEqual(machine.items().getStackInSlot(DisintegratorBlockEntity.INPUT).getCount(), 4, "4 pierres restent");
            helper.succeed();
        });
    }

    /** Elite : 100 analyses tombent entre 60 et 85 %, et au-dessus de la plage de base au moins une fois. */
    @GameTest(template = "empty")
    public static void eliteSpectrometerRollsInItsRange(GameTestHelper helper) {
        SpectrometerBlockEntity machine = place(helper, MACHINE, FarmBlocks.SPECTROMETER.get(), MachineTier.ELITE);
        ResourceDefinition iron = ResourceCatalog.get().definition(IRON.resource()).orElseThrow();
        int above = 0;
        for (int i = 0; i < 100; i++) {
            int quality = machine.rollQuality(helper.getLevel().random, iron);
            helper.assertTrue(quality >= 60 && quality <= 85, "qualite hors de 60-85 : " + quality);
            above += quality > 65 ? 1 : 0;
        }
        helper.assertTrue(above > 0, "aucune analyse au-dessus de la plage de base");
        helper.succeed();
    }

    /** Cassee, la machine elite tombe avec son palier ; reposee, elle l'a encore. */
    @GameTest(template = "empty")
    public static void brokenMachineKeepsItsTier(GameTestHelper helper) {
        place(helper, MACHINE, FarmBlocks.SYNTHESIZER.get(), MachineTier.ELITE);
        BlockPos at = helper.absolutePos(MACHINE);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(MACHINE), helper.getLevel(), at, helper.getBlockEntity(MACHINE), null,
                new ItemStack(Items.NETHERITE_PICKAXE));
        ItemStack dropped = drops.stream().filter(s -> s.is(FarmBlocks.SYNTHESIZER.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        BlockItemStateProperties properties = dropped.get(DataComponents.BLOCK_STATE);
        helper.assertTrue(properties != null && properties.get(MachineTier.PROPERTY) == MachineTier.ELITE, "le butin porte le palier : " + dropped);
        helper.setBlock(MACHINE, Blocks.AIR);
        BlockPos below = MACHINE.below();
        helper.setBlock(below, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, dropped);
        BlockPos floor = helper.absolutePos(below);
        dropped.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
        BlockState placed = helper.getBlockState(MACHINE);
        helper.assertTrue(placed.is(FarmBlocks.SYNTHESIZER.get()), "la machine est reposee : " + placed);
        helper.assertValueEqual(placed.getValue(MachineTier.PROPERTY), MachineTier.ELITE, "reposee, elle garde son palier");
        helper.assertValueEqual(((FarmMachineBlockEntity) helper.getBlockEntity(MACHINE)).getEnergy().getMaxEnergyStored(),
                SynthesizerBlockEntity.CAPACITY * 5, "la reserve suit le palier a la pose");
        helper.succeed();
    }

    /** Chaque machine a modules montre la bande de Piko de son palier, et les modeles de bande existent. */
    @GameTest(template = "empty")
    public static void tierBandModelsResolve(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        for (String machine : List.of("disintegrator", "spectrometer", "synthesizer")) {
            String json = read(PikoFarm.MOD_ID, "assets", "pikofarm", "blockstates", machine + ".json");
            for (MachineTier tier : List.of(MachineTier.ADVANCED, MachineTier.ELITE, MachineTier.ULTIMATE)) {
                String band = "piko:block/machine_tier_band_" + tier.getSerializedName();
                if (!json.contains(band) || !json.contains("\"tier\":\"" + tier.getSerializedName() + "\"")) {
                    faults.add(machine + " sans " + band);
                }
            }
        }
        for (MachineTier tier : List.of(MachineTier.ADVANCED, MachineTier.ELITE, MachineTier.ULTIMATE)) {
            if (read("piko", "assets", "piko", "models", "block", "machine_tier_band_" + tier.getSerializedName() + ".json").isEmpty()) {
                faults.add("modele de bande " + tier.getSerializedName() + " absent");
            }
        }
        helper.assertTrue(faults.isEmpty(), "bandes de palier : " + faults);
        helper.succeed();
    }

    /** Un fichier d'un mod (ses ressources), sans espaces ni retours ; vide s'il manque. */
    static String read(String mod, String... path) {
        try {
            Path file = ModList.get().getModFileById(mod).getFile().findResource(path);
            return Files.exists(file) ? Files.readString(file).replace(" ", "").replace("\n", "") : "";
        } catch (java.io.IOException | RuntimeException e) {
            return "";
        }
    }

    /** Vrai si le fichier existe dans les ressources du mod (une image). */
    static boolean exists(String mod, String... path) {
        try {
            return Files.exists(ModList.get().getModFileById(mod).getFile().findResource(path));
        } catch (RuntimeException e) {
            return false;
        }
    }
}
