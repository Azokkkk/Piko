package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SynthesizerGameTests {
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);
    private static final BlockPos ON_CABLE = new BlockPos(1, 2, 1);
    private static final Dna IRON = new Dna(PikoFarm.id("iron"), 50);

    private SynthesizerGameTests() {}

    static SynthesizerBlockEntity synthesizer(GameTestHelper helper, BlockPos pos, ItemStack vial, int matter, boolean catalyst) {
        helper.setBlock(pos, FarmBlocks.SYNTHESIZER.get());
        SynthesizerBlockEntity machine = (SynthesizerBlockEntity) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        // sans rate : les dechets ont leurs propres tests (WasteGameTests)
        machine.useRandom(WasteGameTests.neverFails());
        machine.items().setStackInSlot(SynthesizerBlockEntity.VIAL, vial);
        if (matter > 0) {
            machine.items().setStackInSlot(SynthesizerBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), matter));
        }
        if (catalyst) {
            machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        }
        return machine;
    }

    private static ItemStack out(SynthesizerBlockEntity machine) {
        return machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT);
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void ironVialMatterAndCarbonMakeIron(GameTestHelper helper) {
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, DnaVialItem.of(IRON), 2, true);
        helper.runAtTickTime(600, () -> helper.assertTrue(out(machine).isEmpty(), "632 ticks pour du fer de stabilite 95"));
        helper.runAtTickTime(660, () -> {
            helper.assertTrue(out(machine).is(Items.IRON_INGOT) && out(machine).getCount() == 1, "un lingot de fer, obtenu " + out(machine));
            helper.assertValueEqual(DnaVialItem.dna(machine.items().getStackInSlot(SynthesizerBlockEntity.VIAL)).orElse(null), IRON,
                    "la fiole n'est jamais consommee");
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).getDamageValue(), 1, "le catalyseur s'use de 1");
            helper.assertValueEqual(machine.matter(), 0, "les 2 matieres sont prises");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void catalystWearsOutAfterSixteen(GameTestHelper helper) {
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, DnaVialItem.of(IRON), 4, true);
        machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).setDamageValue(15);
        helper.runAtTickTime(660, () -> {
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).isEmpty(), "le seizieme usage casse le catalyseur");
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_NO_CATALYST, "il faut un nouveau catalyseur");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void speedModulesShortenTheCycle(GameTestHelper helper) {
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, DnaVialItem.of(IRON), 2, true);
        ModuleGameTests.bay(helper, ModuleGameTests.ABOVE, net.minecraft.core.Direction.UP, FarmItems.SPEED_MODULE.get());
        helper.runAtTickTime(450, () -> {
            helper.assertTrue(out(machine).is(Items.IRON_INGOT), "avec un module de vitesse, 421 ticks ; obtenu " + out(machine));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void unknownDnaIsKeptAndRefused(GameTestHelper helper) {
        ItemStack vial = DnaVialItem.of(new Dna(PikoFarm.id("disparu"), 80));
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, vial.copy(), 8, true);
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_UNKNOWN, "une matiere inconnue est refusee");
            helper.assertTrue(ItemStack.isSameItemSameComponents(machine.items().getStackInSlot(SynthesizerBlockEntity.VIAL), vial), "la fiole reste");
            helper.assertTrue(out(machine).isEmpty(), "rien n'est produit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hopperCanFeedMatter(GameTestHelper helper) {
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, ItemStack.EMPTY, 0, false);
        machine.items().setStackInSlot(SynthesizerBlockEntity.OUTPUT, new ItemStack(Items.IRON_INGOT, 3));
        var items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ALONE), Direction.UP);
        helper.assertTrue(items.insertItem(SynthesizerBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), 5), false).isEmpty(),
                "la matiere entre par l'automatisation");
        helper.assertTrue(items.insertItem(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.CARBON_CATALYST.get()), false).isEmpty(),
                "le catalyseur aussi");
        helper.assertValueEqual(items.extractItem(SynthesizerBlockEntity.OUTPUT, 64, false).getCount(), 3, "la sortie se vide");
        helper.assertTrue(items.extractItem(SynthesizerBlockEntity.CATALYST, 1, true).isEmpty(), "le catalyseur ne ressort pas");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void offlineNetworkFallsBackToSlots(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ((fr.piko.api.machine.PoweredBlockEntity) helper.getBlockEntity(FarmTestNetworks.CONTROLLER)).getEnergy().setStored(0);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 0);
        SynthesizerBlockEntity machine = synthesizer(helper, ON_CABLE, DnaVialItem.of(IRON), 2, true);
        helper.runAtTickTime(700, () -> {
            helper.assertFalse(FarmTestNetworks.active(helper), "le reseau est hors ligne");
            helper.assertTrue(out(machine).is(Items.IRON_INGOT), "hors ligne, la machine marche seule avec ses cases ; obtenu " + out(machine));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void withoutResearchNetworkIsIgnored(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        DnaServerGameTests.server(helper, new BlockPos(1, 1, 2), true, IRON);
        SynthesizerBlockEntity machine = synthesizer(helper, ON_CABLE, ItemStack.EMPTY, 8, true);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAtTickTime(60, () -> machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(machine.selected().isEmpty(), "sans synthese de base, l'ADN du reseau ne se choisit pas");
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_NO_DNA, "pas d'ADN");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void selectionCyclesThroughNetworkDna(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 0);
        DnaServerGameTests.server(helper, new BlockPos(1, 1, 2), true, IRON, new Dna(PikoFarm.id("gold"), 40));
        SynthesizerBlockEntity machine = synthesizer(helper, ON_CABLE, ItemStack.EMPTY, 0, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAtTickTime(80, () -> {
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT);
            helper.assertValueEqual(machine.selected().orElse(null), PikoFarm.id("gold"), "d'abord l'or (ordre des identifiants)");
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT);
            helper.assertValueEqual(machine.selected().orElse(null), PikoFarm.id("iron"), "puis le fer");
            // apres le dernier, « aucun » : la machine s'arrete et ne tire plus rien du reseau (I3)
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT);
            helper.assertTrue(machine.selected().isEmpty(), "apres le fer : aucun choix, la machine s'arrete");
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT);
            helper.assertValueEqual(machine.selected().orElse(null), PikoFarm.id("gold"), "et on revient a l'or");
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_PREVIOUS);
            helper.assertTrue(machine.selected().isEmpty(), "precedent de l'or : aucun");
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_PREVIOUS);
            helper.assertValueEqual(machine.selected().orElse(null), PikoFarm.id("iron"), "precedent : le fer");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void linkedSynthesizerUsesNetwork(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        FarmTestNetworks.addDrive(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 0);
        DnaServerGameTests.server(helper, new BlockPos(1, 1, 2), true, IRON);
        SynthesizerBlockEntity machine = synthesizer(helper, ON_CABLE, ItemStack.EMPTY, 0, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAtTickTime(60, () -> {
            var network = FarmTestNetworks.network(helper);
            helper.assertTrue(network.insert(new ItemStack(FarmItems.RAW_MATTER.get(), 4), false).isEmpty(), "la matiere entre au reseau");
            helper.assertTrue(network.insert(new ItemStack(FarmItems.CARBON_CATALYST.get()), false).isEmpty(), "le catalyseur aussi");
            machine.menuButton(player, SynthesizerBlockEntity.BUTTON_NEXT);
        });
        helper.runAtTickTime(780, () -> {
            var network = FarmTestNetworks.network(helper);
            helper.assertTrue(network.extract(new ItemStack(Items.IRON_INGOT), 1, true).getCount() == 1, "le lingot est dans le reseau");
            helper.assertTrue(out(machine).isEmpty(), "rien dans la case de sortie");
            helper.succeed();
        });
    }

    /** La reserve interne de matiere tombe avec la machine cassee. */
    @GameTest(template = "empty")
    public static void brokenSynthesizerDropsItsMatter(GameTestHelper helper) {
        SynthesizerBlockEntity machine = synthesizer(helper, ALONE, ItemStack.EMPTY, 16, false);
        helper.runAtTickTime(5, () -> {
            helper.assertValueEqual(machine.matter(), 16, "la matiere passe dans la reserve");
            helper.destroyBlock(ALONE);
            int dropped = 0;
            for (ItemEntity item : helper.getEntities(EntityType.ITEM)) {
                dropped += item.getItem().is(FarmItems.RAW_MATTER.get()) ? item.getItem().getCount() : 0;
            }
            helper.assertValueEqual(dropped, 16, "la reserve tombe en matiere brute");
            helper.succeed();
        });
    }

    /** Une synthese entamee reprend ou elle en etait apres une relecture. */
    @GameTest(template = "empty")
    public static void progressSurvivesReload(GameTestHelper helper) {
        synthesizer(helper, ALONE, DnaVialItem.of(IRON), 4, true);
        int[] before = new int[1];
        helper.runAtTickTime(40, () -> {
            SynthesizerBlockEntity machine = (SynthesizerBlockEntity) helper.getBlockEntity(ALONE);
            before[0] = machine.guiValue(fr.piko.api.menu.PikoGuiValueIds.PROGRESS);
            helper.assertTrue(before[0] > 20, "la synthese avance ; obtenu " + before[0]);
            FarmTestReload.<SynthesizerBlockEntity>reload(helper, ALONE);
        });
        helper.runAtTickTime(45, () -> {
            SynthesizerBlockEntity machine = (SynthesizerBlockEntity) helper.getBlockEntity(ALONE);
            int now = machine.guiValue(fr.piko.api.menu.PikoGuiValueIds.PROGRESS);
            helper.assertTrue(now >= before[0], "la progression reprend : " + before[0] + " avant, " + now + " apres");
            helper.succeed();
        });
    }

    /** I5 : relie, ce qui est reste dans la sortie (reseau plein ou coupe un moment) repart au reseau. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void linkedSynthesizerSendsLeftoversToTheNetwork(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        FarmTestNetworks.addDrive(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 0);
        SynthesizerBlockEntity machine = synthesizer(helper, ON_CABLE, ItemStack.EMPTY, 0, false);
        machine.items().setStackInSlot(SynthesizerBlockEntity.OUTPUT, new ItemStack(Items.IRON_INGOT, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(out(machine).isEmpty(), "la sortie se vide");
            helper.assertValueEqual(FarmTestNetworks.network(helper).extract(new ItemStack(Items.IRON_INGOT), 3, true).getCount(), 3,
                    "les 3 lingots sont dans le reseau");
        });
    }

    /**
     * un synthetiseur ultime (7 syntheses par cycle) au module de rendement, 16 matieres (8 syntheses de fer, en deux cycles) et
     * l'energie remise au plein a chaque tick (le rendement double le cout).
     */
    private static SynthesizerBlockEntity yieldSynthesizer(GameTestHelper helper, Dna dna) {
        SynthesizerBlockEntity machine = ultimateSynthesizer(helper, dna, 16);
        ModuleGameTests.bay(helper, ModuleGameTests.ABOVE, Direction.UP, FarmItems.YIELD_MODULE.get());
        return machine;
    }

    /** Un synthetiseur ultime sans rate, au catalyseur de carbone, et son energie remise au plein a chaque tick. */
    private static SynthesizerBlockEntity ultimateSynthesizer(GameTestHelper helper, Dna dna, int matter) {
        SynthesizerBlockEntity machine = TierGameTests.place(helper, ALONE, FarmBlocks.SYNTHESIZER.get(), fr.piko.api.machine.MachineTier.ULTIMATE);
        machine.useRandom(WasteGameTests.neverFails());
        machine.items().setStackInSlot(SynthesizerBlockEntity.VIAL, DnaVialItem.of(dna));
        machine.items().setStackInSlot(SynthesizerBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), matter));
        machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        helper.onEachTick(() -> machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored()));
        return machine;
    }

    /** avec un module de rendement, 8 syntheses de fer Q 60 donnent 9 lingots (le huitieme cycle en rend un de plus). */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void yieldModuleAddsOneEveryEight(GameTestHelper helper) {
        SynthesizerBlockEntity machine = yieldSynthesizer(helper, new Dna(PikoFarm.id("iron"), 60));
        helper.runAtTickTime(660, () -> helper.assertTrue(out(machine).is(Items.IRON_INGOT) && out(machine).getCount() == 7,
                "7 cycles, pas encore de bonus ; obtenu " + out(machine)));
        helper.runAtTickTime(1320, () -> {
            helper.assertTrue(out(machine).is(Items.IRON_INGOT) && out(machine).getCount() == 9, "8 cycles et 1 de plus ; obtenu " + out(machine));
            helper.succeed();
        });
    }

    /** le module de rendement double l'energie par tick de la synthese. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void yieldModuleDoublesEnergy(GameTestHelper helper) {
        SynthesizerBlockEntity plain = synthesizer(helper, ALONE, DnaVialItem.of(IRON), 2, true);
        BlockPos other = new BlockPos(3, 1, 1);
        SynthesizerBlockEntity doubled = synthesizer(helper, other, DnaVialItem.of(IRON), 2, true);
        ModuleGameTests.bay(helper, other.above(), Direction.UP, FarmItems.YIELD_MODULE.get());
        helper.runAtTickTime(40, () -> {
            var perTick = fr.pikofarm.registry.FarmGuiValues.ENERGY_PER_TICK;
            helper.assertValueEqual(plain.guiValue(perTick), fr.pikofarm.logic.SynthesisMath.energyPerTick(95, IRON.quality(), 1.0), "sans module");
            helper.assertValueEqual(doubled.guiValue(perTick),
                    fr.pikofarm.logic.SynthesisMath.energyPerTick(95, IRON.quality(), fr.pikofarm.logic.SynthesisMath.YIELD_ENERGY_FACTOR),
                    "avec un module de rendement, l'energie double");
            helper.succeed();
        });
    }

    /** le rendement s'ajoute au bonus d'un ADN parfait (tous les 4 cycles) : Q 100, 8 syntheses, 11 lingots. */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void yieldStacksWithPerfectDna(GameTestHelper helper) {
        SynthesizerBlockEntity machine = yieldSynthesizer(helper, new Dna(PikoFarm.id("iron"), 100));
        helper.runAtTickTime(1320, () -> {
            helper.assertTrue(out(machine).is(Items.IRON_INGOT) && out(machine).getCount() == 11,
                    "8 + 2 (ADN parfait) + 1 (rendement) ; obtenu " + out(machine));
            helper.succeed();
        });
    }

    /** un acier fusionne se synthetise a la stabilite pleine de sa definition (90) ; l'acier analyse, a 70. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fusedSteelSynthesizesAtFullStability(GameTestHelper helper) {
        Dna analysed = new Dna(PikoFarm.id("steel"), 70);
        SynthesizerBlockEntity plain = synthesizer(helper, ALONE, DnaVialItem.of(analysed), 2, true);
        SynthesizerBlockEntity fused = synthesizer(helper, new BlockPos(3, 1, 1), DnaVialItem.of(analysed.withFused()), 2, true);
        helper.runAtTickTime(40, () -> {
            var max = fr.piko.api.menu.PikoGuiValueIds.MAX_PROGRESS;
            helper.assertValueEqual(fused.state(), SynthesizerBlockEntity.STATE_WORKING, "l'acier fusionne se synthetise");
            helper.assertValueEqual(plain.guiValue(max), fr.pikofarm.logic.SynthesisMath.ticks(70, 1.0), "analyse : stabilite 70");
            helper.assertValueEqual(fused.guiValue(max), fr.pikofarm.logic.SynthesisMath.ticks(90, 1.0), "fusionne : stabilite 90");
            helper.succeed();
        });
    }

    /** le fer renforce Q 60 rend un lingot de plus tous les 2 cycles : 4 syntheses, 6 lingots de fer. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void reinforcedIronGivesOneMoreEveryTwo(GameTestHelper helper) {
        SynthesizerBlockEntity machine = ultimateSynthesizer(helper, new Dna(fr.pikofarm.datagen.FarmResources.REINFORCED_IRON, 60), 8);
        helper.runAtTickTime(660, () -> {
            helper.assertTrue(out(machine).is(Items.IRON_INGOT) && out(machine).getCount() == 6, "4 cycles et 2 de plus ; obtenu " + out(machine));
            helper.succeed();
        });
    }
}
