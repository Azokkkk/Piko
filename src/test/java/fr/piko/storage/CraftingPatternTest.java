package fr.piko.storage;

import static fr.piko.storage.craft.CraftFixtures.PLANK_ALTS;
import static fr.piko.storage.craft.CraftFixtures.STICKS_SUB;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class CraftingPatternTest {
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

    @Test
    void kindIsCrafting() {
        assertEquals("crafting", STICKS.kind());
    }

    @Test
    void inputsAndOutputs() {
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), STICKS.inputs());
        assertEquals(Map.of(key(Items.STICK), 4L), STICKS.outputs());
        assertEquals(key(Items.STICK), STICKS.primaryOutput());
        assertEquals(4, STICKS.primaryCount());
        assertEquals(20, STICKS.energyPerOperation());
    }

    @Test
    void inputsKeepGridOrder() {
        // trois ingredients distincts : l'ordre des cles doit suivre celui de la grille, et non un ordre de hachage
        CraftingPattern pattern = craft(Map.of(0, Items.STICK, 1, Items.OAK_LOG, 2, Items.COBBLESTONE), Items.CHEST, 1);
        assertEquals(List.of(key(Items.STICK), key(Items.OAK_LOG), key(Items.COBBLESTONE)),
                new ArrayList<>(pattern.inputs().keySet()));
    }

    @Test
    void storedFormatUnchanged() {
        CompoundTag tag = (CompoundTag) CraftingPattern.CODEC.encodeStart(NbtOps.INSTANCE, STICKS).getOrThrow();
        assertEquals(Set.of("grid", "result"), tag.getAllKeys());
        assertEquals(STICKS, CraftingPattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void storedFormatMatchesEngravedPatterns() {
        // etat exact d'un motif deja grave : grille de 9 cases (vides = {}), puis le resultat, sans champ "kind"
        Tag tag = CraftingPattern.CODEC.encodeStart(NbtOps.INSTANCE, STICKS).getOrThrow();
        assertEquals("{grid:[{count:1,id:\"minecraft:oak_planks\"},{},{},{count:1,id:\"minecraft:oak_planks\"},{},{},{},{},{}],"
                + "result:{count:4,id:\"minecraft:stick\"}}", tag.toString());
    }

    @Test
    void patternCodecNamesTheKind() {
        CompoundTag tag = (CompoundTag) Pattern.CODEC.encodeStart(NbtOps.INSTANCE, STICKS).getOrThrow();
        assertEquals("crafting", tag.getString("kind"));
        assertEquals(STICKS, Pattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void unknownKindIsAnErrorNotAnException() {
        CompoundTag tag = new CompoundTag();
        tag.putString("kind", "inconnu");
        assertTrue(Pattern.CODEC.parse(NbtOps.INSTANCE, tag).error().isPresent());
    }

    @Test
    void substitutesRoundTripAndChangesEquality() {
        CompoundTag tag = (CompoundTag) CraftingPattern.CODEC.encodeStart(NbtOps.INSTANCE, STICKS_SUB).getOrThrow();
        assertTrue(tag.getBoolean("substitutes"));
        assertEquals(STICKS_SUB, CraftingPattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        assertNotEquals(STICKS, STICKS_SUB);
        assertFalse(STICKS.substitutes());
    }

    @Test
    void substitutesChangesHashAndKeepsTwoArgumentConstructorOff() {
        assertNotEquals(STICKS.hashCode(), STICKS_SUB.hashCode());
        assertEquals(STICKS, new CraftingPattern(STICKS.grid(), STICKS.result(), false));
    }

    @Test
    void allocatePrefersExactThenMostAbundant() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 1);
        m.add(key(Items.BIRCH_PLANKS), 1);
        m.add(key(Items.SPRUCE_PLANKS), 3);
        CraftingPattern real = STICKS_SUB.allocate(m, PLANK_ALTS);
        assertTrue(real.slot(0).is(Items.OAK_PLANKS));
        assertTrue(real.slot(3).is(Items.SPRUCE_PLANKS));
        CraftingMemory one = new CraftingMemory();
        one.add(key(Items.BIRCH_PLANKS), 1);
        assertNull(STICKS_SUB.allocate(one, PLANK_ALTS));
    }

    @Test
    void allocateRendersARealGridCoveredByTheMemory() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 2);
        CraftingPattern real = STICKS_SUB.allocate(m, PLANK_ALTS);
        assertNotNull(real);
        assertFalse(real.substitutes(), "la grille reelle ne substitue plus");
        assertEquals(STICKS_SUB.result().getItem(), real.result().getItem());
        assertEquals(STICKS_SUB.result().getCount(), real.result().getCount());
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 2L), real.inputs());
        assertTrue(m.containsAll(real.inputs()), "tout ce que la grille reelle demande est en memoire");
        for (int i = 0; i < 9; i++) {
            assertEquals(i == 0 || i == 3, !real.slot(i).isEmpty(), "les cases vides restent a leur place : " + i);
        }
    }

    @Test
    void allocateOnlyReadsTheMemory() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 1);
        m.add(key(Items.SPRUCE_PLANKS), 3);
        Map<CraftKey, Long> before = Map.copyOf(m.view());
        assertNotNull(STICKS_SUB.allocate(m, PLANK_ALTS));
        assertEquals(before, m.view());
    }

    @Test
    void allocateBreaksTiesInListOrder() {
        // epicea puis bouleau : a egalite, la premiere de la liste passe
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 1);
        m.add(key(Items.SPRUCE_PLANKS), 1);
        CraftingPattern real = STICKS_SUB.allocate(m, PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.SPRUCE_PLANKS));
        assertTrue(real.slot(3).is(Items.BIRCH_PLANKS));
    }

    @Test
    void allocateKeepsTheExactItemAsLongAsOneIsLeft() {
        // la planche de chene d'abord, meme si l'epicea est plus abondante
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        m.add(key(Items.SPRUCE_PLANKS), 9);
        CraftingPattern real = STICKS_SUB.allocate(m, PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.OAK_PLANKS) && real.slot(3).is(Items.OAK_PLANKS));
    }

    @Test
    void allocateWithoutAlternativesNeedsTheExactItems() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 2);
        assertNull(STICKS_SUB.allocate(m, Map.of()));
        m.add(key(Items.OAK_PLANKS), 2);
        assertTrue(ItemStack.listMatches(STICKS.grid(), STICKS_SUB.allocate(m, Map.of()).grid()), "la grille reelle est celle du motif");
    }

    @Test
    void allocateNeedsAWholeCellFromOneKey() {
        // une case de 2 planches ne se partage pas entre deux cles
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 0 ? new ItemStack(Items.OAK_PLANKS, 2) : ItemStack.EMPTY);
        }
        CraftingPattern pattern = new CraftingPattern(cells, new ItemStack(Items.STICK, 4), true);
        CraftingMemory split = new CraftingMemory();
        split.add(key(Items.SPRUCE_PLANKS), 1);
        split.add(key(Items.BIRCH_PLANKS), 1);
        assertNull(pattern.allocate(split, PLANK_ALTS));
        CraftingMemory whole = new CraftingMemory();
        whole.add(key(Items.SPRUCE_PLANKS), 2);
        CraftingPattern real = pattern.allocate(whole, PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.SPRUCE_PLANKS) && real.slot(0).getCount() == 2);
    }

    @Test
    void allocateReadsTheOffGridCellsToo() {
        // le motif d'un monde ancien peut avoir plus de 9 cases : leur contenu est quand meme pris dans la memoire
        List<ItemStack> cells = new ArrayList<>(STICKS_SUB.grid());
        cells.add(new ItemStack(Items.OAK_PLANKS));
        CraftingPattern pattern = new CraftingPattern(cells, STICKS_SUB.result(), true);
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        assertNull(pattern.allocate(m, PLANK_ALTS), "trois planches sont demandees");
        m.add(key(Items.OAK_PLANKS), 1);
        CraftingPattern real = pattern.allocate(m, PLANK_ALTS);
        assertNotNull(real);
        assertEquals(10, real.grid().size());
        // une case hors de la recette n'est jamais remplacee : l'epicea ne la couvre pas
        CraftingMemory spruce = new CraftingMemory();
        spruce.add(key(Items.OAK_PLANKS), 2);
        spruce.add(key(Items.SPRUCE_PLANKS), 5);
        assertNull(pattern.allocate(spruce, PLANK_ALTS));
    }

    // --- Budget et deux passes : une etape ne prend de la memoire que ce que le plan lui a donne ---

    @Test
    void allocateDrawsOnlyWithinTheBudget() {
        // le plan a donne 4 planches de bouleau a une autre etape et l'epicea a celle-ci : les batons prennent l'epicea
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 4);
        m.add(key(Items.SPRUCE_PLANKS), 2);
        CraftingPattern real = STICKS_SUB.allocate(m, Map.of(key(Items.SPRUCE_PLANKS), 2L), PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.SPRUCE_PLANKS) && real.slot(3).is(Items.SPRUCE_PLANKS));
        // sans budget (la forme a deux arguments), c'est le bouleau, le plus abondant, qui part
        CraftingPattern greedy = STICKS_SUB.allocate(m, PLANK_ALTS);
        assertNotNull(greedy);
        assertTrue(greedy.slot(0).is(Items.BIRCH_PLANKS) && greedy.slot(3).is(Items.BIRCH_PLANKS));
    }

    @Test
    void theExactItemIsRefusedWhenItIsOutsideTheBudget() {
        // la memoire a 4 planches de chene mais le plan les a donnees a une autre etape : le budget de celle-ci est du bouleau
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 4);
        m.add(key(Items.BIRCH_PLANKS), 2);
        CraftingPattern real = STICKS_SUB.allocate(m, Map.of(key(Items.BIRCH_PLANKS), 2L), PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.BIRCH_PLANKS) && real.slot(3).is(Items.BIRCH_PLANKS), "pas un seul chene : il n'est pas au budget");
        // un motif qui ne substitue pas ne peut alors rien prendre
        CraftingMemory oak = new CraftingMemory();
        oak.add(key(Items.OAK_PLANKS), 4);
        assertNull(STICKS.allocate(oak, Map.of(), Map.of()));
        assertNull(STICKS.allocate(oak, Map.of(key(Items.OAK_PLANKS), 1L), Map.of()), "1 au budget, 2 demandes");
    }

    @Test
    void anExactBudgetIsEnoughForAGridWithoutSubstitution() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 5);
        CraftingPattern real = STICKS.allocate(m, Map.of(key(Items.OAK_PLANKS), 2L), Map.of());
        assertNotNull(real);
        assertTrue(ItemStack.listMatches(STICKS.grid(), real.grid()));
    }

    @Test
    void theBudgetIsAnUpperBoundNotAGrant() {
        // un budget de 9 ne fait pas apparaitre ce que la memoire n'a pas : le plus petit des deux compte
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 1);
        assertNull(STICKS_SUB.allocate(m, Map.of(key(Items.BIRCH_PLANKS), 9L), PLANK_ALTS));
        m.add(key(Items.BIRCH_PLANKS), 1);
        assertNotNull(STICKS_SUB.allocate(m, Map.of(key(Items.BIRCH_PLANKS), 9L), PLANK_ALTS));
    }

    @Test
    void alternativesAreRankedWithinTheBudgetTiesInListOrder() {
        // la memoire a beaucoup de bouleau, mais le budget n'en laisse qu'un, comme a l'epicea : a egalite, l'epicea (premier de la liste)
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 9);
        m.add(key(Items.SPRUCE_PLANKS), 9);
        CraftingPattern real = STICKS_SUB.allocate(m, Map.of(key(Items.BIRCH_PLANKS), 1L, key(Items.SPRUCE_PLANKS), 1L), PLANK_ALTS);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.SPRUCE_PLANKS), "egalite : l'epicea d'abord");
        assertTrue(real.slot(3).is(Items.BIRCH_PLANKS), "l'epicea est epuise au budget : le bouleau");
    }

    @Test
    void allocateNeverReadsBeyondTheBudgetOnItsOwnCells() {
        // deux cases de la meme cle : le budget compte les deux
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        assertNotNull(STICKS_SUB.allocate(m, Map.of(key(Items.OAK_PLANKS), 2L), PLANK_ALTS));
        assertNull(STICKS_SUB.allocate(m, Map.of(key(Items.OAK_PLANKS), 1L), PLANK_ALTS));
    }

    @Test
    void everyCellTakesItsExactItemBeforeAnyCellTakesAnAlternative() {
        // case 0 : chene (remplacable par le bouleau puis l'epicea) ; case 1 : bouleau, sans alternative
        List<ItemStack> cells = new ArrayList<>();
        cells.add(new ItemStack(Items.OAK_PLANKS));
        cells.add(new ItemStack(Items.BIRCH_PLANKS));
        CraftingPattern pattern = new CraftingPattern(cells, new ItemStack(Items.STICK, 4), true);
        Map<CraftKey, List<CraftKey>> alts = Map.of(key(Items.OAK_PLANKS), List.of(key(Items.BIRCH_PLANKS), key(Items.SPRUCE_PLANKS)));
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.BIRCH_PLANKS), 1);
        m.add(key(Items.SPRUCE_PLANKS), 1);
        // pris case par case, la case 0 prendrait le bouleau (premier de la liste a egalite) et la case 1 n'aurait plus le sien
        CraftingPattern real = pattern.allocate(m, alts);
        assertNotNull(real);
        assertTrue(real.slot(0).is(Items.SPRUCE_PLANKS), "la case 0 prend l'epicea");
        assertTrue(real.slot(1).is(Items.BIRCH_PLANKS), "la case 1 garde son bouleau");
        // la meme chose dans un budget : un seul bouleau au budget, pour la case exacte
        CraftingPattern bounded = pattern.allocate(m, Map.of(key(Items.BIRCH_PLANKS), 1L, key(Items.SPRUCE_PLANKS), 1L), alts);
        assertNotNull(bounded);
        assertTrue(bounded.slot(0).is(Items.SPRUCE_PLANKS) && bounded.slot(1).is(Items.BIRCH_PLANKS));
    }

    @Test
    void anAlternativeNeverSpendsAUnitAnExactCellAlreadyHolds() {
        List<ItemStack> cells = new ArrayList<>();
        cells.add(new ItemStack(Items.OAK_PLANKS));
        cells.add(new ItemStack(Items.BIRCH_PLANKS));
        CraftingPattern pattern = new CraftingPattern(cells, new ItemStack(Items.STICK, 4), true);
        Map<CraftKey, List<CraftKey>> alts = Map.of(key(Items.OAK_PLANKS), List.of(key(Items.BIRCH_PLANKS)));
        CraftingMemory two = new CraftingMemory();
        two.add(key(Items.BIRCH_PLANKS), 2);
        assertNotNull(pattern.allocate(two, Map.of(key(Items.BIRCH_PLANKS), 2L), alts), "2 au budget : une a la case exacte, une a l'alternative");
        assertNull(pattern.allocate(two, Map.of(key(Items.BIRCH_PLANKS), 1L), alts), "1 seul au budget ne paie pas les deux cases");
        CraftingMemory one = new CraftingMemory();
        one.add(key(Items.BIRCH_PLANKS), 1);
        assertNull(pattern.allocate(one, Map.of(key(Items.BIRCH_PLANKS), 2L), alts), "la memoire n'a qu'une unite");
        assertNull(pattern.allocate(one, alts), "la meme unite ne sert pas deux fois, sans budget non plus");
    }

    /**
     * Recette factice : ses deux ingredients acceptent plusieurs objets, mais la recette elle-meme peut refuser une grille
     * ou en tirer un autre resultat. Elle note chaque grille qu'on lui soumet. Aucune recette de vanilla ne le fait : leurs
     * ingredients et leur {@code matches} disent la meme chose.
     */
    private static final class StubRecipe implements Recipe<CraftingInput> {
        private final Predicate<CraftingInput> accepts;
        private final Function<CraftingInput, ItemStack> assembles;
        private final NonNullList<Ingredient> ingredients;
        final List<CraftingInput> seen = new ArrayList<>();

        StubRecipe(Predicate<CraftingInput> accepts, Function<CraftingInput, ItemStack> assembles, Ingredient ingredient) {
            this.accepts = accepts;
            this.assembles = assembles;
            this.ingredients = NonNullList.of(Ingredient.EMPTY, ingredient, ingredient);
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            seen.add(input);
            return accepts.test(input);
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return assembles.apply(input);
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            return true;
        }

        @Override
        public ItemStack getResultItem(HolderLookup.Provider registries) {
            return new ItemStack(Items.OAK_BOAT);
        }

        @Override
        public NonNullList<Ingredient> getIngredients() {
            return ingredients;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return null;
        }

        @Override
        public RecipeType<?> getType() {
            return null;
        }
    }

    static boolean has(CraftingInput input, Item item) {
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    // deux planches de chene qui font un bateau, avec la case « substituer »
    static final CraftingPattern BOAT = new CraftingPattern(STICKS_SUB.grid(), new ItemStack(Items.OAK_BOAT), true);
    static final Ingredient ANY_PLANKS = Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS, Items.JUNGLE_PLANKS);

    @Test
    void alternativesKeepOnlyWhatTheOwnRecipeStillMakesIdentically() {
        // le bouleau donne un bateau de bouleau (autre resultat), la jungle est refusee par la recette : seul l'epicea reste
        StubRecipe recipe = new StubRecipe(input -> !has(input, Items.JUNGLE_PLANKS),
                input -> new ItemStack(has(input, Items.BIRCH_PLANKS) ? Items.BIRCH_BOAT : Items.OAK_BOAT), ANY_PLANKS);
        Map<CraftKey, List<CraftKey>> alternatives = BOAT.alternatives(recipe, null, null);
        assertEquals(Map.of(key(Items.OAK_PLANKS), List.of(key(Items.SPRUCE_PLANKS))), alternatives);
    }

    @Test
    void alternativesAreTestedWithEveryCellOfTheKeyReplaced() {
        StubRecipe recipe = new StubRecipe(input -> true, input -> new ItemStack(Items.OAK_BOAT), ANY_PLANKS);
        BOAT.alternatives(recipe, null, null);
        assertEquals(3, recipe.seen.size(), "bouleau, epicea et jungle : un essai chacun");
        for (CraftingInput input : recipe.seen) {
            // la grille 3x3 est rognee a sa forme : une colonne de deux cases (les cases 0 et 3 du motif)
            assertEquals(1, input.width());
            assertEquals(2, input.height());
            assertEquals(input.getItem(0).getItem(), input.getItem(1).getItem(), "les deux cases de la meme cle portent le meme objet");
            assertFalse(input.getItem(0).is(Items.OAK_PLANKS), "c'est bien le remplacant qui est dans la grille");
        }
    }

    @Test
    void alternativesAreAllKeptWhenTheRecipeAcceptsThemInIngredientOrder() {
        StubRecipe recipe = new StubRecipe(input -> true, input -> new ItemStack(Items.OAK_BOAT), ANY_PLANKS);
        assertEquals(Map.of(key(Items.OAK_PLANKS), List.of(key(Items.BIRCH_PLANKS), key(Items.SPRUCE_PLANKS), key(Items.JUNGLE_PLANKS))),
                BOAT.alternatives(recipe, null, null));
    }

    @Test
    void aKeyWhoseSubstitutesAreAllRefusedHasNoEntry() {
        StubRecipe recipe = new StubRecipe(input -> false, input -> new ItemStack(Items.OAK_BOAT), ANY_PLANKS);
        assertTrue(BOAT.alternatives(recipe, null, null).isEmpty());
    }

    @Test
    void alternativesTestAtMostTheCapAgainstTheRecipe() {
        List<ItemLike> many = new ArrayList<>(List.of(Items.OAK_PLANKS));
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && item != Items.OAK_PLANKS).limit(60).forEach(many::add);
        StubRecipe recipe = new StubRecipe(input -> true, input -> new ItemStack(Items.OAK_BOAT), Ingredient.of(many.toArray(ItemLike[]::new)));
        List<CraftKey> alternatives = BOAT.alternatives(recipe, null, null).get(key(Items.OAK_PLANKS));
        assertEquals(CraftingPattern.MAX_ALTERNATIVES, alternatives.size());
        assertEquals(CraftingPattern.MAX_ALTERNATIVES, recipe.seen.size(), "32 essais de recette au plus pour une cle");
    }

    @Test
    void aPatternThatDoesNotSubstituteAsksTheRecipeNothing() {
        StubRecipe recipe = new StubRecipe(input -> true, input -> new ItemStack(Items.OAK_BOAT), ANY_PLANKS);
        assertTrue(new CraftingPattern(BOAT.grid(), BOAT.result(), false).alternatives(recipe, null, null).isEmpty());
        assertTrue(recipe.seen.isEmpty());
    }

    // --- Cases a liquide : le seau plein se prend en liquide au reseau ---

    // trois seaux d'eau en haut, un sable au milieu (la recette importe peu : ces tests n'en cherchent pas)
    static final List<ItemStack> WATER_GRID = waterGrid();
    static final CraftKey WATER = CraftKey.of(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1));

    private static List<ItemStack> waterGrid() {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i < 3 ? new ItemStack(Items.WATER_BUCKET) : i == 4 ? new ItemStack(Items.SAND) : ItemStack.EMPTY);
        }
        return grid;
    }

    @Test
    void fluidCellsAreWrittenOnlyWhenSetAndOldPatternsReadWithout() {
        CraftingPattern wet = new CraftingPattern(WATER_GRID, new ItemStack(Items.CAKE), false, 0b111);
        CompoundTag tag = (CompoundTag) CraftingPattern.CODEC.encodeStart(NbtOps.INSTANCE, wet).getOrThrow();
        assertEquals(Set.of("grid", "result", "fluid_cells"), tag.getAllKeys());
        assertEquals(wet, CraftingPattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        tag.remove("fluid_cells");
        CraftingPattern old = CraftingPattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(0, old.fluidCells(), "un motif d'avant les liquides n'en prend pas");
        assertEquals(Map.of(key(Items.WATER_BUCKET), 3L, key(Items.SAND), 1L), old.inputs());
        assertNotEquals(wet, old);
        assertNotEquals(wet.hashCode(), old.hashCode());
    }

    @Test
    void onlyRealFilledBucketsKeepTheirFluidCell() {
        List<ItemStack> grid = new ArrayList<>(WATER_GRID);
        grid.set(1, new ItemStack(Items.BUCKET));
        CraftingPattern pattern = new CraftingPattern(grid, new ItemStack(Items.CAKE), false, 0b1_1111_1111);
        assertEquals(0b101, pattern.fluidCells(), "le seau vide et le sable ne prennent pas de liquide");
        assertEquals(0, new CraftingPattern(WATER_GRID, new ItemStack(Items.CAKE), false, 0b111 << 9).fluidCells(), "rien hors des 9 cases");
    }

    @Test
    void aFluidCellAsksForTheFluidNotTheBucket() {
        CraftingPattern pattern = new CraftingPattern(WATER_GRID, new ItemStack(Items.CAKE), false, 0b011);
        assertEquals(Map.of(WATER, 2_000L, key(Items.WATER_BUCKET), 1L, key(Items.SAND), 1L), pattern.inputs());
        assertEquals(List.of(WATER, key(Items.WATER_BUCKET), key(Items.SAND)), new ArrayList<>(pattern.inputs().keySet()), "l'ordre de la grille");
        assertTrue(pattern.hasAlternatives());
        assertEquals(Map.of(WATER, List.of(key(Items.WATER_BUCKET))), pattern.alternatives(null), "un seau plein vaut ses 1 000 mB");
    }

    @Test
    void allocateTakesTheFluidFirstThenAFilledBucket() {
        CraftingPattern pattern = new CraftingPattern(WATER_GRID, new ItemStack(Items.CAKE), false, 0b111);
        Map<CraftKey, List<CraftKey>> alternatives = pattern.alternatives(null);
        CraftingMemory wet = CraftingMemory.of(new CraftingMemory.Contents(List.of(
                new CraftingMemory.Contents.Entry(WATER, 3_000), new CraftingMemory.Contents.Entry(key(Items.SAND), 1))));
        CraftingPattern all = pattern.allocate(wet, alternatives);
        assertNotNull(all);
        assertEquals(0b111, all.fluidCells(), "les trois cases prennent l'eau");
        assertEquals(Map.of(WATER, 3_000L, key(Items.SAND), 1L), all.inputs());

        // 2 500 mB et un seau : deux cases d'eau, la troisieme prend le seau ; jamais une demi-case
        CraftingMemory mixed = CraftingMemory.of(new CraftingMemory.Contents(List.of(new CraftingMemory.Contents.Entry(WATER, 2_500),
                new CraftingMemory.Contents.Entry(key(Items.WATER_BUCKET), 1), new CraftingMemory.Contents.Entry(key(Items.SAND), 1))));
        CraftingPattern real = pattern.allocate(mixed, alternatives);
        assertNotNull(real);
        assertEquals(0b011, real.fluidCells());
        assertTrue(real.grid().get(2).is(Items.WATER_BUCKET) && real.grid().get(2).getCount() == 1, "un seau plein : " + real.grid().get(2));
        assertEquals(Map.of(WATER, 2_000L, key(Items.WATER_BUCKET), 1L, key(Items.SAND), 1L), real.inputs());

        // 2 500 mB sans seau : la troisieme case reste vide, rien ne part
        CraftingMemory dry = CraftingMemory.of(new CraftingMemory.Contents(List.of(
                new CraftingMemory.Contents.Entry(WATER, 2_500), new CraftingMemory.Contents.Entry(key(Items.SAND), 1))));
        assertNull(pattern.allocate(dry, alternatives));
    }
}
