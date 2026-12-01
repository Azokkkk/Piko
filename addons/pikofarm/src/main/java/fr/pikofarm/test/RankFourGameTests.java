package fr.pikofarm.test;

import static fr.pikofarm.research.ResearchTree.ADVANCED_MATTER;
import static fr.pikofarm.research.ResearchTree.MOLECULAR_RESEARCH;
import static fr.pikofarm.research.ResearchTree.PIKO_TECHNOLOGY;
import static fr.pikofarm.research.ResearchTree.QUANTUM_RESEARCH;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchNode;
import fr.pikofarm.research.ResearchTree;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le rang IV : cinq materiaux synthetiques, la Technologie Piko, et le synthetiseur qui renvoie au fabricateur Piko. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RankFourGameTests {
    /** Contre le cable du reseau de test, comme aux rangs II et III. */
    private static final BlockPos ON_CABLE = new BlockPos(2, 1, 1);
    static final String[] LAB = {ADVANCED_MATTER, QUANTUM_RESEARCH, MOLECULAR_RESEARCH};

    private RankFourGameTests() {}

    /** « 16 x minecraft:ender_eye », pour comparer les objets d'un noeud. */
    private static List<String> items(ResearchNode node) {
        return node.items().stream().map(s -> s.count() + " x " + BuiltInRegistries.ITEM.getKey(s.ingredient().getItems()[0].getItem()))
                .toList();
    }

    static String[] with(String[] base, String... more) {
        String[] all = java.util.Arrays.copyOf(base, base.length + more.length);
        System.arraycopy(more, 0, all, base.length, more.length);
        return all;
    }

    /** cinq definitions du rang IV, sans entrees (jamais analysees), au catalyseur quantique, sauf l'alliage (stellaire, l'amorce). */
    @GameTest(template = "empty")
    public static void rankFourDefinitionsExist(GameTestHelper helper) {
        Object[][] expected = {
                {"synthetic_crystal", FarmItems.SYNTHETIC_CRYSTAL.get(), 60, 6, "quantum_catalyst"},
                {"nanocarbon", FarmItems.NANOCARBON.get(), 55, 6, "quantum_catalyst"},
                {"superconductor", FarmItems.SUPERCONDUCTOR_INGOT.get(), 45, 8, "quantum_catalyst"},
                {"quantum_alloy", FarmItems.QUANTUM_ALLOY_INGOT.get(), 35, 10, "stellar_catalyst"},
                {"pikoium", FarmItems.PIKOIUM_INGOT.get(), 25, 16, "quantum_catalyst"}};
        ResourceCatalog catalog = ResourceCatalog.get();
        for (Object[] row : expected) {
            ResourceDefinition definition = catalog.definition(PikoFarm.id((String) row[0])).orElse(null);
            helper.assertTrue(definition != null && definition.rank() == 4 && definition.inputs().isEmpty()
                    && definition.product().test(new ItemStack((Item) row[1])) && definition.stability() == (int) row[2]
                    && definition.matter() == (int) row[3] && definition.catalyst().equals(PikoFarm.id((String) row[4])),
                    "la definition " + row[0] + " : " + definition);
        }
        helper.succeed();
    }

    /** la Technologie Piko en (5, 1), enfant des trois noeuds 20 000 donnees, 1 etoile du Nether et 16 yeux de l'Ender. */
    @GameTest(template = "empty")
    public static void pikoTechnologyNode(GameTestHelper helper) {
        ResearchNode node = ResearchTree.node(PIKO_TECHNOLOGY).orElse(null);
        helper.assertTrue(node != null && node.x() == 5 && node.y() == 1 && node.dataCost() == 20_000 && node.consumesItems()
                && node.parents().equals(List.of(LAB)) && items(node).equals(List.of("1 x minecraft:nether_star", "16 x minecraft:ender_eye")),
                "le noeud : " + node);
        ResearchComputerBlockEntity without = ResearchGameTests.computer(helper, new BlockPos(1, 1, 1),
                ResearchGameTests.disk(RankThreeGameTests.withRankTwo(ADVANCED_MATTER, QUANTUM_RESEARCH)), 20_000);
        without.items().setStackInSlot(1, new ItemStack(Items.NETHER_STAR));
        without.items().setStackInSlot(2, new ItemStack(Items.ENDER_EYE, 16));
        helper.assertTrue(without.start(PIKO_TECHNOLOGY).isPresent(), "sans la recherche moleculaire, refusee");
        ResearchComputerBlockEntity with = ResearchGameTests.computer(helper, new BlockPos(1, 2, 1),
                ResearchGameTests.disk(RankThreeGameTests.withRankTwo(LAB)), 20_000);
        with.items().setStackInSlot(1, new ItemStack(Items.NETHER_STAR));
        with.items().setStackInSlot(2, new ItemStack(Items.ENDER_EYE, 16));
        helper.assertTrue(with.start(PIKO_TECHNOLOGY).isEmpty(), "avec les trois, elle demarre");
        helper.succeed();
    }

    /** le reseau passe au rang IV avec la Technologie Piko ; sans elle, il reste au rang III. */
    @GameTest(template = "empty")
    public static void maxRankIsFourWithPikoTechnology(GameTestHelper helper) {
        helper.assertValueEqual(FarmNetwork.maxRank(ResearchDiskItem.state(ResearchGameTests.disk(RankThreeGameTests.withRankTwo(LAB)))), 3,
                "le laboratoire avance : rang III");
        helper.assertValueEqual(FarmNetwork.maxRank(ResearchDiskItem.state(ResearchGameTests.disk(
                RankThreeGameTests.withRankTwo(with(LAB, PIKO_TECHNOLOGY))))), 4, "la Technologie Piko : rang IV");
        helper.succeed();
    }

    /** le synthetiseur ne fait pas le rang IV, meme avec la Technologie Piko : il le dit, et ne prend ni matiere ni catalyseur. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void synthesizerRefusesRankFour(GameTestHelper helper) {
        RankThreeGameTests.network(helper, with(LAB, PIKO_TECHNOLOGY));
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ON_CABLE,
                DnaVialItem.of(new Dna(PikoFarm.id("nanocarbon"), 60)), 8, false);
        machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.QUANTUM_CATALYST.get()));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_FABRICATOR, "rang IV : fabricateur Piko necessaire");
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.MATTER).getCount() + machine.matter(), 8,
                    "la matiere reste (case et reserve, R22)");
            helper.assertValueEqual(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).getDamageValue(), 0, "le catalyseur reste");
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.OUTPUT).isEmpty(), "rien ne sort");
            helper.succeed();
        });
    }
}
