package fr.piko.storage.craft;

import static fr.piko.storage.craft.CraftFixtures.PLANK_ALTS;
import static fr.piko.storage.craft.CraftFixtures.STICKS_SUB;
import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import fr.piko.storage.ProcessingPattern;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

class CraftPlannerTest {
    static CraftingPattern craft(Map<Integer, Item> cells, Item result, int count) {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(cells.containsKey(i) ? new ItemStack(cells.get(i)) : ItemStack.EMPTY);
        }
        return new CraftingPattern(grid, new ItemStack(result, count));
    }

    static final CraftingPattern PLANKS = craft(Map.of(0, Items.OAK_LOG), Items.OAK_PLANKS, 4);
    static final CraftingPattern STICKS = craft(Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS), Items.STICK, 4);

    static CraftKey key(Item item) {
        return CraftKey.of(new ItemStack(item));
    }

    static Map<Integer, Item> allNine(Item item) {
        Map<Integer, Item> cells = new HashMap<>();
        for (int i = 0; i < 9; i++) {
            cells.put(i, item);
        }
        return cells;
    }

    // (Items.OAK_LOG, 1, Items.STICK, 10) -> {cle: quantite}
    static Map<CraftKey, Long> stock(Object... itemThenCount) {
        Map<CraftKey, Long> out = new HashMap<>();
        for (int i = 0; i < itemThenCount.length; i += 2) {
            out.put(key((Item) itemThenCount[i]), ((Number) itemThenCount[i + 1]).longValue());
        }
        return out;
    }

    static List<CraftPlanner.Candidate> cands(Pattern... patterns) {
        List<CraftPlanner.Candidate> out = new ArrayList<>();
        for (Pattern pattern : patterns) {
            out.add(new CraftPlanner.Candidate(pattern, 0));
        }
        return out;
    }

    @Test
    void simpleChain() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertTrue(p.ok());
        assertEquals(List.of(PLANKS, STICKS), List.copyOf(p.steps().keySet()));
        assertEquals(1L, p.steps().get(PLANKS));
        assertEquals(1L, p.steps().get(STICKS));
        assertEquals(new CraftPlan.KeyTotal(1, 0, 0), p.totals().get(key(Items.OAK_LOG)));
        assertEquals(2, p.operations());
        assertEquals(40, p.energy());
        assertEquals(9, p.memory()); // 1 buche + 4 planches + 4 batons
    }

    @Test
    void requestedKeyIsNeverTakenFromStock() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1, Items.STICK, 10), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertEquals(0, p.totals().get(key(Items.STICK)).fromStock());
        assertEquals(4, p.totals().get(key(Items.STICK)).crafted());
    }

    @Test
    void surplusIsReused() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 8);
        assertTrue(p.ok());
        assertEquals(2L, p.steps().get(STICKS));
        assertEquals(1L, p.steps().get(PLANKS));
    }

    @Test
    void reportsMissing() {
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertFalse(p.ok());
        assertFalse(p.tooComplex());
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), p.missing());
    }

    @Test
    void fallsBackToNextRecipe() {
        CraftingPattern birch = craft(Map.of(0, Items.BIRCH_LOG), Items.OAK_PLANKS, 4);
        List<CraftPlanner.Candidate> c = List.of(new CraftPlanner.Candidate(birch, 5), new CraftPlanner.Candidate(PLANKS, 0), new CraftPlanner.Candidate(STICKS, 0));
        CraftPlan ok = CraftPlanner.plan(stock(Items.OAK_LOG, 1), c, key(Items.STICK), 4);
        assertTrue(ok.ok());
        assertTrue(ok.steps().containsKey(PLANKS));
        assertFalse(ok.steps().containsKey(birch));
        CraftPlan none = CraftPlanner.plan(Map.of(), c, key(Items.STICK), 4);
        assertEquals(Map.of(key(Items.BIRCH_LOG), 1L), none.missing()); // le manque du meilleur motif
    }

    @Test
    void duplicatePatternsCountOnce() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, PLANKS, STICKS, STICKS), key(Items.STICK), 4);
        assertTrue(p.ok());
        assertEquals(2, p.steps().size());
        assertEquals(2, p.operations());
    }

    @Test
    void ingotBlockLoopTerminates() {
        CraftingPattern block = craft(allNine(Items.IRON_INGOT), Items.IRON_BLOCK, 1);
        CraftingPattern ingots = craft(Map.of(0, Items.IRON_BLOCK), Items.IRON_INGOT, 9);
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(block, ingots), key(Items.IRON_INGOT), 9);
        assertFalse(p.ok());
        assertFalse(p.tooComplex());
        assertEquals(Map.of(key(Items.IRON_INGOT), 9L), p.missing());
    }

    @Test
    void hugeAmountsDoNotOverflow() {
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(PLANKS, STICKS), key(Items.STICK), Long.MAX_VALUE);
        long logs = p.missing().get(key(Items.OAK_LOG));
        assertTrue(logs > 0 && logs <= CraftPlanner.CAP);
        assertTrue(p.operations() >= 0 && p.operations() <= CraftPlanner.CAP && p.memory() >= 0);
    }

    @Test
    void nodeLimitStopsExplodingTrees() {
        // A_i <- A_{i+1} + B_{i+1}, B_i <- A_{i+1} + B_{i+1} : 2^k besoins au niveau k
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(34).toList();
        List<CraftingPattern> patterns = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Map<Integer, Item> grid = Map.of(0, items.get(2 * i + 2), 1, items.get(2 * i + 3));
            patterns.add(craft(grid, items.get(2 * i), 1));
            patterns.add(craft(grid, items.get(2 * i + 1), 1));
        }
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(patterns.toArray(CraftingPattern[]::new)), key(items.get(0)), 1);
        assertTrue(p.tooComplex());
        assertFalse(p.ok());
    }

    // ---- regles que les tests de la conception ne fixent pas ----

    @Test
    void higherPriorityIsTriedFirstAndTiesKeepListOrder() {
        CraftingPattern birch = craft(Map.of(0, Items.BIRCH_LOG), Items.OAK_PLANKS, 4);
        Map<CraftKey, Long> both = stock(Items.OAK_LOG, 1, Items.BIRCH_LOG, 1);
        // la priorite 5 passe avant, meme si elle est listee apres
        List<CraftPlanner.Candidate> byPriority = List.of(new CraftPlanner.Candidate(PLANKS, 0), new CraftPlanner.Candidate(birch, 5), new CraftPlanner.Candidate(STICKS, 0));
        assertTrue(CraftPlanner.plan(both, byPriority, key(Items.STICK), 4).steps().containsKey(birch));
        // a egalite, l'ordre de la liste decide
        List<CraftPlanner.Candidate> tie = List.of(new CraftPlanner.Candidate(PLANKS, 3), new CraftPlanner.Candidate(birch, 3), new CraftPlanner.Candidate(STICKS, 0));
        CraftPlan p = CraftPlanner.plan(both, tie, key(Items.STICK), 4);
        assertTrue(p.steps().containsKey(PLANKS));
        assertFalse(p.steps().containsKey(birch));
    }

    @Test
    void failedFallbackAttemptLeavesNoTrace() {
        // le meilleur motif prend la buche du stock puis manque de bouleau : l'essai suivant doit retrouver la buche
        CraftingPattern greedy = craft(Map.of(0, Items.OAK_LOG, 1, Items.BIRCH_LOG), Items.OAK_PLANKS, 4);
        List<CraftPlanner.Candidate> c = List.of(new CraftPlanner.Candidate(greedy, 5), new CraftPlanner.Candidate(PLANKS, 0));
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), c, key(Items.OAK_PLANKS), 4);
        assertTrue(p.ok());
        assertEquals(List.of(PLANKS), List.copyOf(p.steps().keySet()));
        assertEquals(new CraftPlan.KeyTotal(1, 0, 0), p.totals().get(key(Items.OAK_LOG)));
        assertNull(p.totals().get(key(Items.BIRCH_LOG)));
        assertTrue(p.missing().isEmpty());
        assertEquals(PLANKS, p.root().pattern());
    }

    @Test
    void surplusReuseIsNotCountedAsNetworkStock() {
        // coffre <- 1 planche + 1 baton : les planches du baton viennent du surplus de la premiere fabrication
        CraftingPattern chest = craft(Map.of(0, Items.OAK_PLANKS, 1, Items.STICK), Items.CHEST, 1);
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS, chest), key(Items.CHEST), 1);
        assertTrue(p.ok());
        assertEquals(1L, p.steps().get(PLANKS));
        assertEquals(1L, p.steps().get(STICKS));
        assertEquals(List.of(PLANKS, STICKS, chest), List.copyOf(p.steps().keySet()));
        assertEquals(new CraftPlan.KeyTotal(0, 4, 0), p.totals().get(key(Items.OAK_PLANKS)));
        assertEquals(new CraftPlan.KeyTotal(1, 0, 0), p.totals().get(key(Items.OAK_LOG)));
        assertEquals(10, p.memory()); // 1 buche + 4 planches + 4 batons + 1 coffre
        // dans l'arbre, le noeud des planches du baton les prend dans le stock du plan
        CraftPlan.Node sticks = p.root().children().get(1);
        CraftPlan.Node planks = sticks.children().get(0);
        assertEquals(key(Items.OAK_PLANKS), planks.key());
        assertEquals(2, planks.requested());
        assertEquals(2, planks.fromStock());
        assertNull(planks.pattern());
    }

    @Test
    void depthLimitMakesDeepNeedsMissing() {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(20).toList();
        List<CraftingPattern> chain = new ArrayList<>();
        for (int i = 0; i < 19; i++) {
            chain.add(craft(Map.of(0, items.get(i + 1)), items.get(i), 1));
        }
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(chain.toArray(CraftingPattern[]::new)), key(items.get(0)), 1);
        assertFalse(p.ok());
        assertFalse(p.tooComplex());
        // la cle d'indice 16 (profondeur 16) se fabrique encore, celle d'indice 17 manque
        assertEquals(Map.of(key(items.get(17)), 1L), p.missing());
        assertEquals(17, p.steps().size());
    }

    @Test
    void treeReflectsTheKeptChoice() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 4);
        CraftPlan.Node root = p.root();
        assertEquals(new CraftPlan.Node(key(Items.STICK), 4, 0, 4, 0, STICKS, 1, root.children()), root);
        CraftPlan.Node planks = root.children().get(0);
        assertEquals(key(Items.OAK_PLANKS), planks.key());
        assertEquals(2, planks.requested());
        assertEquals(2, planks.crafted());
        assertEquals(PLANKS, planks.pattern());
        CraftPlan.Node log = planks.children().get(0);
        assertEquals(new CraftPlan.Node(key(Items.OAK_LOG), 1, 1, 0, 0, null, 0, List.of()), log);
    }

    @Test
    void nonPositiveAmountGivesAnEmptyPlan() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 0);
        assertTrue(p.ok());
        assertTrue(p.steps().isEmpty());
        assertEquals(0, p.operations());
    }

    @Test
    void partialPlanIsReturnedWhenTooComplex() {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(34).toList();
        List<CraftingPattern> patterns = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Map<Integer, Item> grid = Map.of(0, items.get(2 * i + 2), 1, items.get(2 * i + 3));
            patterns.add(craft(grid, items.get(2 * i), 1));
            patterns.add(craft(grid, items.get(2 * i + 1), 1));
        }
        CraftPlan p = CraftPlanner.plan(Map.of(), cands(patterns.toArray(CraftingPattern[]::new)), key(items.get(0)), 1);
        assertEquals(key(items.get(0)), p.root().key());
        assertFalse(p.root().children().isEmpty());
        assertTrue(p.operations() >= 0 && p.energy() >= 0 && p.memory() >= 0);
    }

    @Test
    void resultMapsAreUnmodifiableAndOrdered() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertThrows(UnsupportedOperationException.class, () -> p.steps().clear());
        assertThrows(UnsupportedOperationException.class, () -> p.totals().clear());
        assertThrows(UnsupportedOperationException.class, () -> p.missing().clear());
        // totaux dans l'ordre de decouverte : les ingredients avant ce qui les utilise
        assertEquals(List.of(key(Items.OAK_LOG), key(Items.OAK_PLANKS), key(Items.STICK)), List.copyOf(p.totals().keySet()));
    }

    // ---- substitution et sorties secondaires (phase 2) ----

    @Test
    void substitutionTakesExactThenMostAbundant() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_PLANKS, 1, Items.BIRCH_PLANKS, 5, Items.SPRUCE_PLANKS, 3),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 8);
        assertTrue(p.ok());
        assertEquals(1, p.totals().get(key(Items.OAK_PLANKS)).fromStock());
        assertEquals(3, p.totals().get(key(Items.BIRCH_PLANKS)).fromStock());
        assertNull(p.totals().get(key(Items.SPRUCE_PLANKS)));
    }

    @Test
    void substitutionThenCraftsTheExactKey() {
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 1, Items.OAK_LOG, 1),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(PLANKS, 0)), key(Items.STICK), 4);
        assertTrue(p.ok());
        assertEquals(1L, p.steps().get(PLANKS));
        assertEquals(1, p.totals().get(key(Items.BIRCH_PLANKS)).fromStock());
    }

    @Test
    void substitutionTiesKeepListOrder() {
        CraftPlan p = CraftPlanner.plan(stock(Items.SPRUCE_PLANKS, 2, Items.BIRCH_PLANKS, 2),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 4);
        assertEquals(2, p.totals().get(key(Items.SPRUCE_PLANKS)).fromStock());
        assertNull(p.totals().get(key(Items.BIRCH_PLANKS)));
    }

    @Test
    void noSubstitutionWithoutAlternatives() {
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 5), cands(STICKS), key(Items.STICK), 4);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), p.missing());
    }

    // test de non-regression : la phase 1 compte deja les sorties secondaires comme surplus
    @Test
    void secondaryOutputsAreReused() {
        ProcessingPattern crush = proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 2), e(Items.GRAVEL, 1)));
        ProcessingPattern mix = proc(List.of(e(Items.RAW_IRON, 2), e(Items.GRAVEL, 1)), List.of(e(Items.IRON_BLOCK, 1)));
        CraftPlan p = CraftPlanner.plan(stock(Items.IRON_ORE, 1), cands(crush, mix), key(Items.IRON_BLOCK), 1);
        assertTrue(p.ok());
        assertEquals(List.of(crush, mix), List.copyOf(p.steps().keySet()));
        assertEquals(new CraftPlan.KeyTotal(0, 1, 0), p.totals().get(key(Items.GRAVEL)));
    }

    // test de non-regression : les liquides se prennent deja dans le stock comme les objets
    @Test
    void fluidInputsComeFromStock() {
        ProcessingPattern wash = proc(List.of(e(Items.IRON_ORE, 1), e(Fluids.WATER, 100)), List.of(e(Items.RAW_IRON, 2)));
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        CraftPlan p = CraftPlanner.plan(Map.of(key(Items.IRON_ORE), 1L, water, 1_000L), cands(wash), key(Items.RAW_IRON), 2);
        assertTrue(p.ok());
        assertEquals(100, p.totals().get(water).fromStock());
        assertEquals(4, p.memory()); // 1 minerai + 1 unite d'eau + 2 fers bruts
        assertEquals(0, p.energy());
    }

    // test de non-regression : la priorite du porteur va deja de -99 a 99
    @Test
    void holderPriorityRangeOrdersPatterns() {
        ProcessingPattern low = proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 2)));
        ProcessingPattern high = proc(List.of(e(Items.GRAVEL, 1)), List.of(e(Items.RAW_IRON, 2)));
        CraftPlan p = CraftPlanner.plan(stock(Items.IRON_ORE, 1, Items.GRAVEL, 1),
                List.of(new CraftPlanner.Candidate(low, -99), new CraftPlanner.Candidate(high, 99)), key(Items.RAW_IRON), 2);
        assertTrue(p.steps().containsKey(high));
        assertFalse(p.steps().containsKey(low));
    }

    @Test
    void requestedKeyIsNeverTakenAsAnAlternative() {
        // l'alternative est la cle demandee : elle est en stock mais on la fabrique toujours, jamais on ne la consomme
        Map<CraftKey, List<CraftKey>> alts = Map.of(key(Items.OAK_PLANKS), List.of(key(Items.STICK), key(Items.BIRCH_PLANKS)));
        CraftPlan p = CraftPlanner.plan(stock(Items.STICK, 10, Items.BIRCH_PLANKS, 1),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, alts)), key(Items.STICK), 4);
        assertEquals(0, p.totals().get(key(Items.STICK)).fromStock());
        assertEquals(1, p.totals().get(key(Items.BIRCH_PLANKS)).fromStock());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), p.missing()); // la deuxieme planche manque : le baton du stock ne la remplace pas
    }

    @Test
    void requestedKeyAsExactInputIsNeverTakenFromStock() {
        // boucle lingot <-> bloc : l'entree exacte du bloc est la cle demandee, meme avec des alternatives elle ne sort pas du stock
        CraftingPattern block = craft(allNine(Items.IRON_INGOT), Items.IRON_BLOCK, 1);
        CraftingPattern ingots = craft(Map.of(0, Items.IRON_BLOCK), Items.IRON_INGOT, 9);
        Map<CraftKey, List<CraftKey>> alts = Map.of(key(Items.IRON_INGOT), List.of(key(Items.GOLD_INGOT)));
        List<CraftPlanner.Candidate> c = List.of(new CraftPlanner.Candidate(block, 0, alts), new CraftPlanner.Candidate(ingots, 0));
        CraftPlan p = CraftPlanner.plan(stock(Items.IRON_INGOT, 9, Items.GOLD_INGOT, 9), c, key(Items.IRON_INGOT), 9);
        assertTrue(p.ok());
        assertEquals(0, p.totals().get(key(Items.IRON_INGOT)).fromStock());
        assertEquals(9, p.totals().get(key(Items.GOLD_INGOT)).fromStock());
        // sans alternative en stock, la boucle reste un manque
        CraftPlan none = CraftPlanner.plan(stock(Items.IRON_INGOT, 9), c, key(Items.IRON_INGOT), 9);
        assertFalse(none.ok());
        assertEquals(Map.of(key(Items.IRON_INGOT), 9L), none.missing());
        assertEquals(0, none.totals().get(key(Items.IRON_INGOT)).fromStock());
    }

    @Test
    void substitutionNodesAppearInTheTree() {
        CraftPlan exact = CraftPlanner.plan(stock(Items.OAK_PLANKS, 1, Items.BIRCH_PLANKS, 5, Items.SPRUCE_PLANKS, 3),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 8);
        assertEquals(List.of(
                new CraftPlan.Node(key(Items.OAK_PLANKS), 1, 1, 0, 0, null, 0, List.of()),
                new CraftPlan.Node(key(Items.BIRCH_PLANKS), 3, 3, 0, 0, null, 0, List.of())), exact.root().children());
        CraftPlan crafted = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 1, Items.OAK_LOG, 1),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(PLANKS, 0)), key(Items.STICK), 4);
        assertEquals(List.of(
                new CraftPlan.Node(key(Items.BIRCH_PLANKS), 1, 1, 0, 0, null, 0, List.of()),
                new CraftPlan.Node(key(Items.OAK_PLANKS), 1, 0, 1, 0, PLANKS, 1,
                        List.of(new CraftPlan.Node(key(Items.OAK_LOG), 1, 1, 0, 0, null, 0, List.of())))), crafted.root().children());
    }

    @Test
    void exactItemOfThePatternIsTakenFromSurplusBeforeAlternatives() {
        // les planches du baton viennent du surplus de la fabrication de planches : l'objet du motif passe avant les alternatives
        CraftingPattern chest = craft(Map.of(0, Items.OAK_PLANKS, 1, Items.STICK), Items.CHEST, 1);
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1, Items.BIRCH_PLANKS, 9),
                List.of(new CraftPlanner.Candidate(PLANKS, 0), new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(chest, 0)),
                key(Items.CHEST), 1);
        assertTrue(p.ok());
        assertNull(p.totals().get(key(Items.BIRCH_PLANKS)));
        assertEquals(new CraftPlan.KeyTotal(0, 4, 0), p.totals().get(key(Items.OAK_PLANKS)));
    }

    @Test
    void secondaryOutputIsTakenAsAnAlternative() {
        // le broyeur donne 2 planches de bouleau en sortie secondaire : elles remplacent les planches de chene du baton
        ProcessingPattern crush = proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 2), e(Items.BIRCH_PLANKS, 2)));
        CraftingPattern chest = craft(Map.of(0, Items.RAW_IRON, 1, Items.STICK), Items.CHEST, 1);
        CraftPlan p = CraftPlanner.plan(stock(Items.IRON_ORE, 1),
                List.of(new CraftPlanner.Candidate(crush, 0), new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(chest, 0)),
                key(Items.CHEST), 1);
        assertTrue(p.ok());
        assertEquals(List.of(crush, STICKS_SUB, chest), List.copyOf(p.steps().keySet()));
        assertEquals(new CraftPlan.KeyTotal(0, 2, 0), p.totals().get(key(Items.BIRCH_PLANKS))); // produites, jamais lues dans le stock
        assertNull(p.totals().get(key(Items.OAK_PLANKS)));
    }

    @Test
    void substitutionRespectsStockReservedByOtherNeeds() {
        // le coffre prend d'abord une planche de bouleau : il n'en reste qu'une pour le baton, qui manque donc d'une planche
        CraftingPattern chest = craft(Map.of(0, Items.BIRCH_PLANKS, 1, Items.STICK), Items.CHEST, 1);
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 2),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(chest, 0)), key(Items.CHEST), 1);
        assertEquals(2, p.totals().get(key(Items.BIRCH_PLANKS)).fromStock());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), p.missing());
    }

    @Test
    void failedFallbackAttemptReleasesSubstitutedStock() {
        // le meilleur motif prend une planche de bouleau puis manque de pierre : l'essai suivant doit retrouver les deux planches
        CraftingPattern greedy = craft(Map.of(0, Items.OAK_PLANKS, 1, Items.COBBLESTONE), Items.STICK, 4);
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 2),
                List.of(new CraftPlanner.Candidate(greedy, 5, PLANK_ALTS), new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 4);
        assertTrue(p.ok());
        assertEquals(List.of(STICKS_SUB), List.copyOf(p.steps().keySet()));
        assertEquals(2, p.totals().get(key(Items.BIRCH_PLANKS)).fromStock());
        assertNull(p.totals().get(key(Items.COBBLESTONE)));
    }

    @Test
    void duplicatePatternKeepsTheAlternativesOfItsFirstCandidate() {
        Map<CraftKey, Long> birchOnly = stock(Items.BIRCH_PLANKS, 2);
        CraftPlanner.Candidate withAlts = new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS);
        CraftPlanner.Candidate without = new CraftPlanner.Candidate(STICKS_SUB, 0);
        // a priorite egale, le premier de la liste gagne
        assertTrue(CraftPlanner.plan(birchOnly, List.of(withAlts, without), key(Items.STICK), 4).ok());
        assertFalse(CraftPlanner.plan(birchOnly, List.of(without, withAlts), key(Items.STICK), 4).ok());
        // la priorite decide avant l'ordre de la liste
        assertTrue(CraftPlanner.plan(birchOnly, List.of(new CraftPlanner.Candidate(STICKS_SUB, 0), new CraftPlanner.Candidate(STICKS_SUB, 3, PLANK_ALTS)), key(Items.STICK), 4).ok());
    }

    @Test
    void substitutionKeepsTheDepthLimit() {
        // meme chaine que depthLimitMakesDeepNeedsMissing, mais chaque entree porte une alternative sans stock
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(20).toList();
        List<CraftPlanner.Candidate> chain = new ArrayList<>();
        for (int i = 0; i < 19; i++) {
            Map<CraftKey, List<CraftKey>> alts = Map.of(key(items.get(i + 1)), List.of(key(Items.NETHERITE_INGOT)));
            chain.add(new CraftPlanner.Candidate(craft(Map.of(0, items.get(i + 1)), items.get(i), 1), 0, alts));
        }
        CraftPlan p = CraftPlanner.plan(Map.of(), chain, key(items.get(0)), 1);
        assertFalse(p.ok());
        assertFalse(p.tooComplex());
        assertEquals(Map.of(key(items.get(17)), 1L), p.missing());
        assertEquals(17, p.steps().size());
    }

    @Test
    void substitutionKeepsTheNodeLimit() {
        // meme arbre qui explose que nodeLimitStopsExplodingTrees, avec des alternatives (sans stock) sur chaque entree
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(34).toList();
        List<CraftPlanner.Candidate> patterns = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Map<Integer, Item> grid = Map.of(0, items.get(2 * i + 2), 1, items.get(2 * i + 3));
            Map<CraftKey, List<CraftKey>> alts = Map.of(key(items.get(2 * i + 2)), List.of(key(Items.NETHERITE_INGOT)), key(items.get(2 * i + 3)), List.of(key(Items.NETHERITE_INGOT)));
            patterns.add(new CraftPlanner.Candidate(craft(grid, items.get(2 * i), 1), 0, alts));
            patterns.add(new CraftPlanner.Candidate(craft(grid, items.get(2 * i + 1), 1), 0, alts));
        }
        CraftPlan p = CraftPlanner.plan(Map.of(), patterns, key(items.get(0)), 1);
        assertTrue(p.tooComplex());
        assertFalse(p.ok());
    }

    // --- Consommation par etape : le budget que le plan donne a chaque motif ---

    @Test
    void consumptionRecordsTheExactInputsOfEveryStep() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), p.consumption().get(PLANKS));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), p.consumption().get(STICKS), "les planches sont fabriquees, elles comptent quand meme");
        assertEquals(p.steps().keySet(), p.consumption().keySet(), "une entree par etape, et seulement par etape");
    }

    @Test
    void consumptionMultipliesByTheOperations() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 2), cands(PLANKS, STICKS), key(Items.STICK), 12);
        assertEquals(3L, p.steps().get(STICKS));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 6L), p.consumption().get(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 2L), p.consumption().get(PLANKS));
    }

    @Test
    void consumptionCountsTheExactItemAndEachAlternativeTaken() {
        // 8 batons = 2 operations = 4 planches : 1 de chene (exact), puis 3 de bouleau, la plus abondante (comme l'arbre du plan)
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_PLANKS, 1, Items.BIRCH_PLANKS, 5, Items.SPRUCE_PLANKS, 3),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 8);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L, key(Items.BIRCH_PLANKS), 3L), p.consumption().get(STICKS_SUB));
    }

    @Test
    void consumptionCountsTheCraftedRemainderUnderTheKeyOfThePattern() {
        // 1 de bouleau en stock, le reste (1 planche) est fabrique : il compte sous la planche de chene, la cle du motif
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 1, Items.OAK_LOG, 1),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS), new CraftPlanner.Candidate(PLANKS, 0)), key(Items.STICK), 4);
        assertTrue(p.ok());
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 1L, key(Items.OAK_PLANKS), 1L), p.consumption().get(STICKS_SUB));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), p.consumption().get(PLANKS));
    }

    @Test
    void consumptionCountsTheMissingRemainderUnderTheKeyOfThePattern() {
        CraftPlan p = CraftPlanner.plan(stock(Items.SPRUCE_PLANKS, 1),
                List.of(new CraftPlanner.Candidate(STICKS_SUB, 0, PLANK_ALTS)), key(Items.STICK), 4);
        assertFalse(p.ok());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), p.missing());
        assertEquals(Map.of(key(Items.SPRUCE_PLANKS), 1L, key(Items.OAK_PLANKS), 1L), p.consumption().get(STICKS_SUB));
    }

    @Test
    void consumptionIsSummedOverEveryPlaceThePatternIsVisited() {
        // deux etapes qui veulent chacune 4 batons : les batons sont fabriques deux fois, 2 + 2 planches
        ProcessingPattern diamond = proc(List.of(e(Items.STICK, 4)), List.of(e(Items.DIAMOND, 1)));
        ProcessingPattern emerald = proc(List.of(e(Items.STICK, 4)), List.of(e(Items.EMERALD, 1)));
        ProcessingPattern gold = proc(List.of(e(Items.DIAMOND, 1), e(Items.EMERALD, 1)), List.of(e(Items.GOLD_INGOT, 1)));
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_PLANKS, 4), cands(STICKS, diamond, emerald, gold), key(Items.GOLD_INGOT), 1);
        assertTrue(p.ok());
        assertEquals(2L, p.steps().get(STICKS));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 4L), p.consumption().get(STICKS));
        assertEquals(Map.of(key(Items.STICK), 4L), p.consumption().get(diamond));
        assertEquals(Map.of(key(Items.DIAMOND), 1L, key(Items.EMERALD), 1L), p.consumption().get(gold));
    }

    @Test
    void consumptionOfAFailedFallbackIsRolledBack() {
        // le premier motif du fer a besoin d'un diamant que personne n'a : l'essai echoue, le second est garde, et la
        // consommation du premier ne reste nulle part
        ProcessingPattern needsDiamond = proc(List.of(e(Items.DIAMOND, 1)), List.of(e(Items.IRON_INGOT, 1)));
        ProcessingPattern needsLog = proc(List.of(e(Items.OAK_LOG, 1)), List.of(e(Items.IRON_INGOT, 1)));
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(needsDiamond, needsLog), key(Items.IRON_INGOT), 1);
        assertTrue(p.ok());
        assertEquals(List.of(needsLog), List.copyOf(p.steps().keySet()));
        assertEquals(List.of(needsLog), List.copyOf(p.consumption().keySet()), "rien du motif abandonne");
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), p.consumption().get(needsLog));
    }

    @Test
    void consumptionOfASubstitutionInsideAFailedFallbackIsRolledBack() {
        // le premier motif du fer substitue (1 bouleau pris, le reste en manque) puis echoue : sa consommation disparait avec l'essai
        CraftingPattern ironFromPlanks = craft(Map.of(0, Items.OAK_PLANKS, 1, Items.DIAMOND), Items.IRON_INGOT, 1);
        CraftingPattern altOnly = new CraftingPattern(ironFromPlanks.grid(), ironFromPlanks.result(), true);
        ProcessingPattern needsLog = proc(List.of(e(Items.OAK_LOG, 1)), List.of(e(Items.IRON_INGOT, 1)));
        CraftPlan p = CraftPlanner.plan(stock(Items.BIRCH_PLANKS, 1, Items.OAK_LOG, 1),
                List.of(new CraftPlanner.Candidate(altOnly, 0, PLANK_ALTS), new CraftPlanner.Candidate(needsLog, 0)), key(Items.IRON_INGOT), 1);
        assertTrue(p.ok());
        assertEquals(List.of(needsLog), List.copyOf(p.consumption().keySet()));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), p.consumption().get(needsLog));
    }

    @Test
    void theConsumptionIsAnImmutableCopy() {
        CraftPlan p = CraftPlanner.plan(stock(Items.OAK_LOG, 1), cands(PLANKS, STICKS), key(Items.STICK), 4);
        assertThrows(UnsupportedOperationException.class, () -> p.consumption().clear());
        assertThrows(UnsupportedOperationException.class, () -> p.consumption().get(STICKS).clear());
        assertTrue(CraftPlanner.plan(stock(), cands(PLANKS, STICKS), key(Items.STICK), 0).consumption().isEmpty());
    }

    // --- Cases a liquide : le liquide du stock par seaux entiers, puis les seaux pleins du stock ---

    static final CraftKey WATER = CraftKey.of(new FluidStack(Fluids.WATER, 1));
    // trois seaux d'eau et un sable : un « gateau » d'eau, les trois cases prennent l'eau du reseau
    static final CraftingPattern WET = wet();

    private static CraftingPattern wet() {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i < 3 ? new ItemStack(Items.WATER_BUCKET) : i == 4 ? new ItemStack(Items.SAND) : ItemStack.EMPTY);
        }
        return new CraftingPattern(grid, new ItemStack(Items.CAKE), false, 0b111);
    }

    static List<CraftPlanner.Candidate> wetCandidate() {
        return List.of(new CraftPlanner.Candidate(WET, 0, Map.of(WATER, List.of(key(Items.WATER_BUCKET)))));
    }

    @Test
    void fluidCellsTakeTheFluidOfTheStock() {
        Map<CraftKey, Long> stock = stock(Items.SAND, 1);
        stock.put(WATER, 5_000L);
        CraftPlan plan = CraftPlanner.plan(stock, wetCandidate(), key(Items.CAKE), 1);
        assertTrue(plan.ok(), "rien ne manque : " + plan.missing());
        assertEquals(Map.of(WATER, 3_000L, key(Items.SAND), 1L), plan.consumption().get(WET));
        assertEquals(3_000L, plan.totals().get(WATER).fromStock());
        assertNull(plan.totals().get(key(Items.WATER_BUCKET)), "aucun seau");
    }

    @Test
    void filledBucketsCoverWhatTheFluidLacksByWholeBuckets() {
        // 2 500 mB : deux seaux entiers d'eau, puis un seau plein du stock pour la troisieme case
        Map<CraftKey, Long> stock = stock(Items.SAND, 1, Items.WATER_BUCKET, 4);
        stock.put(WATER, 2_500L);
        CraftPlan plan = CraftPlanner.plan(stock, wetCandidate(), key(Items.CAKE), 1);
        assertTrue(plan.ok(), "rien ne manque : " + plan.missing());
        assertEquals(Map.of(WATER, 2_000L, key(Items.WATER_BUCKET), 1L, key(Items.SAND), 1L), plan.consumption().get(WET));
    }

    @Test
    void withoutFluidTheBucketsAreTaken() {
        Map<CraftKey, Long> stock = stock(Items.SAND, 2, Items.WATER_BUCKET, 6);
        CraftPlan plan = CraftPlanner.plan(stock, wetCandidate(), key(Items.CAKE), 2);
        assertTrue(plan.ok(), "rien ne manque : " + plan.missing());
        assertEquals(Map.of(key(Items.WATER_BUCKET), 6L, key(Items.SAND), 2L), plan.consumption().get(WET));
    }

    @Test
    void aMissingFluidIsCountedInMillibuckets() {
        Map<CraftKey, Long> stock = stock(Items.SAND, 1);
        stock.put(WATER, 500L);
        CraftPlan plan = CraftPlanner.plan(stock, wetCandidate(), key(Items.CAKE), 1);
        assertFalse(plan.ok());
        assertEquals(Map.of(WATER, 2_500L), plan.missing(), "les 500 mB du stock servent, 2 500 manquent");
    }

    @Test
    void coverageIsABucketOnlyForAnItemInPlaceOfAFluid() {
        assertEquals(1_000, CraftPlanner.coverage(WATER, key(Items.WATER_BUCKET)));
        assertEquals(1, CraftPlanner.coverage(key(Items.OAK_PLANKS), key(Items.BIRCH_PLANKS)));
        assertEquals(1, CraftPlanner.coverage(key(Items.WATER_BUCKET), WATER));
    }
}
