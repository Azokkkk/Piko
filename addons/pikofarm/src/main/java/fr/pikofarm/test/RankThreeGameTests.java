package fr.pikofarm.test;

import static fr.pikofarm.research.ResearchTree.ADVANCED_MATTER;
import static fr.pikofarm.research.ResearchTree.BASIC_SYNTHESIS;
import static fr.pikofarm.research.ResearchTree.DNA_EXTRACTION;
import static fr.pikofarm.research.ResearchTree.ENERGY_RESEARCH;
import static fr.pikofarm.research.ResearchTree.MATTER_SYNTHESIS;
import static fr.pikofarm.research.ResearchTree.MOLECULAR_RESEARCH;
import static fr.pikofarm.research.ResearchTree.QUANTUM_RESEARCH;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchNode;
import fr.pikofarm.research.ResearchTree;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le rang III : les trois recherches du laboratoire avance, le module quantique du spectrometre, le catalyseur du Nether. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RankThreeGameTests {
    /** Contre le cable du reseau de test, a l'est ; la baie se pose dessus, l'ordinateur de recherche sur le cable. */
    private static final BlockPos ON_CABLE = new BlockPos(2, 1, 1);
    private static final BlockPos ABOVE = new BlockPos(2, 2, 1);
    private static final BlockPos COMPUTER = new BlockPos(1, 2, 1);
    static final String[] RANK_TWO = {DNA_EXTRACTION, BASIC_SYNTHESIS, ENERGY_RESEARCH, MATTER_SYNTHESIS};

    private RankThreeGameTests() {}

    /** Le reseau de test et un ordinateur dont le disque connait le rang II et les recherches donnees. */
    static ResearchComputerBlockEntity network(GameTestHelper helper, String... more) {
        FarmTestNetworks.build(helper);
        return ResearchGameTests.computer(helper, COMPUTER, ResearchGameTests.disk(withRankTwo(more)), 0);
    }

    static String[] withRankTwo(String... more) {
        return Stream.concat(Arrays.stream(RANK_TWO), Arrays.stream(more)).toArray(String[]::new);
    }

    private static SpectrometerBlockEntity spectrometer(GameTestHelper helper, ItemStack input) {
        helper.setBlock(ON_CABLE, FarmBlocks.SPECTROMETER.get());
        SpectrometerBlockEntity machine = (SpectrometerBlockEntity) helper.getBlockEntity(ON_CABLE);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        machine.items().setStackInSlot(SpectrometerBlockEntity.INPUT, input);
        return machine;
    }

    private static int count(ResearchComputerBlockEntity computer, Item item) {
        int total = 0;
        for (int slot = 1; slot < computer.items().getSlots(); slot++) {
            ItemStack stack = computer.items().getStackInSlot(slot);
            total += stack.is(item) ? stack.getCount() : 0;
        }
        return total;
    }

    /** « 4 x minecraft:obsidian », pour comparer les objets d'un noeud. */
    private static List<String> items(ResearchNode node) {
        return node.items().stream().map(s -> s.count() + " x " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                s.ingredient().getItems()[0].getItem())).toList();
    }

    /** les trois noeuds du laboratoire avance, enfants de la synthese de la matiere, en colonne 4 ; leurs donnees et leurs objets. */
    @GameTest(template = "empty")
    public static void labNodesNeedMatterSynthesis(GameTestHelper helper) {
        Object[][] expected = {
                {ADVANCED_MATTER, 0, 3_000, List.of("4 x minecraft:obsidian")},
                {QUANTUM_RESEARCH, 1, 5_000, List.of("8 x minecraft:ender_pearl", "4 x minecraft:blaze_powder")},
                {MOLECULAR_RESEARCH, 2, 5_000, List.of("4 x minecraft:fermented_spider_eye", "4 x minecraft:glowstone_dust")}};
        for (Object[] row : expected) {
            ResearchNode node = ResearchTree.node((String) row[0]).orElse(null);
            helper.assertTrue(node != null && node.parents().equals(List.of(MATTER_SYNTHESIS)) && node.x() == 4 && node.y() == (int) row[1]
                    && node.dataCost() == (int) row[2] && node.consumesItems() && items(node).equals(row[3]), "le noeud " + row[0] + " : " + node);
        }
        ResearchComputerBlockEntity without = ResearchGameTests.computer(helper, new BlockPos(1, 1, 1),
                ResearchGameTests.disk(DNA_EXTRACTION, BASIC_SYNTHESIS, ENERGY_RESEARCH), 3_000);
        without.items().setStackInSlot(1, new ItemStack(Items.OBSIDIAN, 4));
        helper.assertTrue(without.start(ADVANCED_MATTER).isPresent(), "sans la synthese de la matiere, refusee");
        ResearchComputerBlockEntity with = ResearchGameTests.computer(helper, new BlockPos(1, 2, 1), ResearchGameTests.disk(RANK_TWO), 3_000);
        with.items().setStackInSlot(1, new ItemStack(Items.OBSIDIAN, 4));
        helper.assertTrue(with.start(ADVANCED_MATTER).isEmpty(), "avec elle, la matiere avancee demarre");
        helper.succeed();
    }

    /** la recherche quantique prend 5 000 donnees, 8 perles de l'Ender et 4 poudres de blaze, qui ne reviennent pas. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void quantumResearchConsumesPearlsAndBlaze(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = ResearchGameTests.computer(helper, new BlockPos(1, 1, 1), ResearchGameTests.disk(RANK_TWO), 5_100);
        computer.items().setStackInSlot(1, new ItemStack(Items.ENDER_PEARL, 9));
        computer.items().setStackInSlot(2, new ItemStack(Items.BLAZE_POWDER, 5));
        helper.assertTrue(computer.start(QUANTUM_RESEARCH).isEmpty(), "la recherche demarre");
        helper.assertValueEqual(computer.dataStore().used(), 100L, "5 000 donnees prises");
        helper.runAtTickTime(640, () -> {
            helper.assertTrue(ResearchDiskItem.state(computer.items().getStackInSlot(0)).has(QUANTUM_RESEARCH), "faite");
            helper.assertValueEqual(count(computer, Items.ENDER_PEARL), 1, "8 perles consommees");
            helper.assertValueEqual(count(computer, Items.BLAZE_POWDER), 1, "4 poudres consommees");
            helper.succeed();
        });
    }

    /** sur un reseau du rang II, la perle de l'Ender (rang III) est refusee, meme avec le module quantique. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rankThreeNeedsQuantumResearch(GameTestHelper helper) {
        network(helper);
        SpectrometerBlockEntity machine = spectrometer(helper, new ItemStack(Items.ENDER_PEARL, 4));
        ModuleGameTests.bay(helper, ABOVE, Direction.UP, FarmItems.QUANTUM_MODULE.get());
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_RANK, "le rang III refuse au rang II");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 4, "la perle reste");
            helper.succeed();
        });
    }

    /** relie a la recherche quantique, le spectrometre demande le module quantique ; avec lui, 1 perle donne une fiole. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void rankThreeAnalysisNeedsQuantumModule(GameTestHelper helper) {
        network(helper, QUANTUM_RESEARCH);
        SpectrometerBlockEntity machine = spectrometer(helper, new ItemStack(Items.ENDER_PEARL, 4));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_QUANTUM, "module quantique necessaire");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 4, "la perle reste");
            ModuleGameTests.bay(helper, ABOVE, Direction.UP, FarmItems.QUANTUM_MODULE.get());
        });
        helper.runAtTickTime(60, () -> helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_WORKING, "avec le module, elle s'analyse"));
        helper.runAtTickTime(600, () -> {
            ItemStack vial = machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT);
            helper.assertValueEqual(DnaVialItem.dna(vial).map(Dna::resource).orElse(null), PikoFarm.id("ender_pearl"), "une fiole de perle");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 3, "1 perle prise");
            helper.succeed();
        });
    }

    /** R48 et relie a la recherche quantique, la perle se synthetise avec le catalyseur du Nether, pas avec le carbone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rankThreeSynthesisNeedsNetherCatalyst(GameTestHelper helper) {
        network(helper, QUANTUM_RESEARCH);
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ON_CABLE, DnaVialItem.of(new Dna(PikoFarm.id("ender_pearl"), 60)),
                16, true);
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_NO_CATALYST, "le carbone ne sert pas a la perle");
            machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.NETHER_CATALYST.get()));
        });
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "le catalyseur du Nether, si");
            helper.succeed();
        });
    }

    /** l'automatisation n'apporte une perle de l'Ender (rang III) qu'a un spectrometre qui a son module quantique. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void automationWaitsForTheQuantumModule(GameTestHelper helper) {
        network(helper, QUANTUM_RESEARCH);
        spectrometer(helper, ItemStack.EMPTY);
        helper.runAtTickTime(40, () -> {
            var items = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(ON_CABLE), Direction.UP);
            helper.assertValueEqual(items.insertItem(SpectrometerBlockEntity.INPUT, new ItemStack(Items.ENDER_PEARL), true).getCount(), 1,
                    "sans le module, la perle est refusee");
            ModuleGameTests.bay(helper, ABOVE, Direction.UP, FarmItems.QUANTUM_MODULE.get());
        });
        helper.runAtTickTime(60, () -> {
            var items = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(ON_CABLE), Direction.UP);
            helper.assertTrue(items.insertItem(SpectrometerBlockEntity.INPUT, new ItemStack(Items.ENDER_PEARL), true).isEmpty(),
                    "avec le module, elle entre");
            helper.succeed();
        });
    }
}
