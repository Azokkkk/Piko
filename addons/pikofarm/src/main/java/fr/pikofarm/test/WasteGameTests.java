package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.WasteMath;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les dechets de synthese : un rate par operation, la case des dechets, le reseau, les modules de stabilite. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WasteGameTests {
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);
    private static final BlockPos ON_CABLE = new BlockPos(1, 2, 1);
    private static final Dna IRON = new Dna(PikoFarm.id("iron"), 50);

    private WasteGameTests() {}

    /** Un hasard qui ne rate jamais (il tire 0,999...) : les tests du synthetiseur restent exacts malgre les dechets. */
    static RandomSource neverFails() {
        return new LegacyRandomSource(0) {
            @Override
            public double nextDouble() {
                return 0.999_999;
            }

            @Override
            public float nextFloat() {
                return 0.999_999f;
            }
        };
    }

    /** Un hasard qui tire toujours 0 : chaque operation a un risque non nul rate. */
    static RandomSource alwaysZero() {
        return new LegacyRandomSource(0) {
            @Override
            public double nextDouble() {
                return 0;
            }

            @Override
            public float nextFloat() {
                return 0;
            }
        };
    }

    private static ItemStack waste(SynthesizerBlockEntity machine) {
        return machine.items().getStackInSlot(SynthesizerBlockEntity.WASTE);
    }

    /** Un rate rend un dechet de matiere au lieu du fer, et prend quand meme la matiere et un usage du catalyseur. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void failedOperationGivesMatterWaste(GameTestHelper helper) {
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ALONE, DnaVialItem.of(IRON), 2, true);
        machine.useRandom(alwaysZero());
        helper.runAtTickTime(660, () -> {
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT).isEmpty(), "pas de fer");
            helper.assertTrue(waste(machine).is(FarmItems.MATTER_WASTE.get()) && waste(machine).getCount() == 1, "un dechet : " + waste(machine));
            helper.assertValueEqual(machine.matter(), 0, "la matiere est prise");
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).getDamageValue(), 1, "un usage aussi");
            helper.succeed();
        });
    }

    /** Un ADN parfait (100 %) ne rate jamais, meme avec un hasard a 0. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void perfectDnaNeverWastes(GameTestHelper helper) {
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ALONE, DnaVialItem.of(new Dna(PikoFarm.id("iron"), 100)), 2, true);
        machine.useRandom(alwaysZero());
        helper.runAtTickTime(660, () -> {
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT).is(Items.IRON_INGOT), "le fer sort");
            helper.assertTrue(waste(machine).isEmpty(), "aucun dechet");
            helper.succeed();
        });
    }

    /** Sur 2 000 operations tirees comme la machine, la part de rates suit le risque a 3 points pres, et chaque module de stabilite la baisse. */
    @GameTest(template = "empty")
    public static void stabilityModulesLowerWaste(GameTestHelper helper) {
        RandomSource random = RandomSource.create(42);
        double previous = 1;
        for (int modules = 0; modules <= 2; modules++) {
            double risk = WasteMath.risk(20, 60, modules);
            int failed = 0;
            for (int i = 0; i < 2_000; i++) {
                failed += random.nextDouble() < risk ? 1 : 0;
            }
            double observed = failed / 2_000.0;
            helper.assertTrue(Math.abs(observed - risk) <= 0.03, modules + " module(s) : " + observed + " observe pour " + risk);
            helper.assertTrue(risk < previous, "chaque module baisse le risque");
            previous = risk;
        }
        helper.succeed();
    }

    /** Relie, le dechet part au reseau comme la sortie. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void networkTakesTheWaste(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        FarmTestNetworks.addDrive(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 0);
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ON_CABLE, DnaVialItem.of(IRON), 2, true);
        machine.useRandom(alwaysZero());
        helper.runAtTickTime(700, () -> {
            var network = FarmTestNetworks.network(helper);
            helper.assertValueEqual(network.extract(new ItemStack(FarmItems.MATTER_WASTE.get()), 1, true).getCount(), 1, "le dechet est au reseau");
            helper.assertTrue(waste(machine).isEmpty(), "la case des dechets est vide");
            helper.succeed();
        });
    }

    /** La matiere instable ne s'empile pas. */
    @GameTest(template = "empty")
    public static void unstableMatterDoesNotStack(GameTestHelper helper) {
        helper.assertValueEqual(new ItemStack(FarmItems.UNSTABLE_MATTER.get()).getMaxStackSize(), 1, "pile de 1");
        helper.assertValueEqual(new ItemStack(FarmItems.MATTER_WASTE.get()).getMaxStackSize(), 64, "le dechet de matiere s'empile");
        helper.succeed();
    }

    /** Review Focus 1 : un synthetiseur (4 cases) relu garde sa fiole et sa sortie, et gagne la case des dechets. */
    @GameTest(template = "empty")
    public static void lotOneSynthesizerKeepsItsSlots(GameTestHelper helper) {
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ALONE, DnaVialItem.of(IRON), 0, false);
        machine.items().setStackInSlot(SynthesizerBlockEntity.OUTPUT, new ItemStack(Items.IRON_INGOT, 5));
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = machine.saveWithoutMetadata(registries);
        // l'etiquette d'un synthetiseur quatre cases, sans celle des dechets
        CompoundTag items = tag.getCompound("items");
        items.putInt("Size", 4);
        ListTag kept = new ListTag();
        for (var entry : items.getList("Items", 10)) {
            if (((CompoundTag) entry).getInt("Slot") < 4) {
                kept.add(entry);
            }
        }
        items.put("Items", kept);
        machine.loadWithComponents(tag, registries);
        helper.assertValueEqual(machine.items().getSlots(), 5, "la poignee reprend ses 5 cases");
        helper.assertValueEqual(DnaVialItem.dna(machine.items().getStackInSlot(SynthesizerBlockEntity.VIAL)).orElse(null), IRON, "la fiole reste");
        helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT).getCount(), 5, "la sortie reste");
        helper.assertTrue(waste(machine).isEmpty(), "la case des dechets est vide");
        helper.succeed();
    }

    /**
     * relie, la matiere instable (pile de 1) part au reseau : elle ne bride plus le lot. La netherite (stabilite 35) d'un
     * synthetiseur ultime fait ses 7 syntheses, et les 7 rates vont au reseau.
     */
    @GameTest(template = "empty", timeoutTicks = 1900)
    public static void networkedUnstableWasteDoesNotThrottle(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        FarmTestNetworks.addDrive(helper, new BlockPos(1, 1, 2));
        ResearchGameTests.computer(helper, new BlockPos(1, 2, 1), ResearchGameTests.disk(RankThreeGameTests.withRankTwo(ResearchTree.QUANTUM_RESEARCH)), 0);
        BlockPos pos = new BlockPos(2, 1, 1);
        SynthesizerBlockEntity machine = TierGameTests.place(helper, pos, FarmBlocks.SYNTHESIZER.get(), fr.piko.api.machine.MachineTier.ULTIMATE);
        machine.useRandom(alwaysZero());
        Dna netherite = new Dna(PikoFarm.id("netherite"), 60);
        machine.items().setStackInSlot(SynthesizerBlockEntity.VIAL, DnaVialItem.of(netherite));
        machine.items().setStackInSlot(SynthesizerBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), 64));
        machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.NETHER_CATALYST.get()));
        helper.onEachTick(() -> machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored()));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "la netherite se synthetise");
            helper.assertValueEqual(machine.guiValue(fr.pikofarm.registry.FarmGuiValues.ENERGY_PER_TICK),
                    fr.pikofarm.logic.SynthesisMath.energyPerTick(35, 60, 1.0) * 7, "le lot de 7 tourne");
        });
        helper.runAtTickTime(1800, () -> {
            helper.assertValueEqual(FarmTestNetworks.network(helper).extract(new ItemStack(FarmItems.UNSTABLE_MATTER.get()), 7, true).getCount(), 7,
                    "les 7 rates sont au reseau");
            helper.succeed();
        });
    }
}
