package fr.piko.storage;

import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.key;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Ce que l'encodeur retient d'une recette de JEI : les entrees s'additionnent, les sorties gardent la premiere case de chaque cle. */
class EncoderFillTest {
    private static List<Object> slot(Object... alternatives) {
        return Arrays.asList(alternatives);
    }

    @Test
    void equalInputCellsAreAdded() {
        List<CraftingMemory.Contents.Entry> in = EncoderFill.condense(
                List.of(slot(new ItemStack(Items.IRON_ORE, 1)), slot(new ItemStack(Items.IRON_ORE, 2))), stack -> false, 9);
        assertEquals(List.of(e(Items.IRON_ORE, 3)), in);
    }

    @Test
    void equalOutputCellsKeepTheFirstOne() {
        // « Farine + 25 % farine » : la seconde case n'est qu'une chance de plus de la meme sortie, pas une seconde farine
        List<CraftingMemory.Contents.Entry> out = EncoderFill.condenseOutputs(
                List.of(slot(new ItemStack(Items.WHEAT, 2)), slot(new ItemStack(Items.COAL)), slot(new ItemStack(Items.WHEAT, 1))), 3);
        assertEquals(List.of(e(Items.WHEAT, 2), e(Items.COAL, 1)), out);
        List<CraftingMemory.Contents.Entry> fluid = EncoderFill.condenseOutputs(
                List.of(slot(new FluidStack(Fluids.WATER, 250)), slot(new FluidStack(Fluids.WATER, 750))), 3);
        assertEquals(List.of(e(Fluids.WATER, 250)), fluid);
    }

    @Test
    void outputCellsAreBoundedByDistinctKeysOnly() {
        List<List<Object>> cells = new ArrayList<>();
        for (Item item : List.of(Items.STICK, Items.STICK, Items.COAL, Items.COAL, Items.DIRT)) {
            cells.add(slot(new ItemStack(item)));
        }
        assertEquals(List.of(e(Items.STICK, 1), e(Items.COAL, 1), e(Items.DIRT, 1)), EncoderFill.condenseOutputs(cells, 3));
        assertNull(EncoderFill.condenseOutputs(cells, 2), "trois cles distinctes, au plus deux : rien");
    }

    @Test
    void outputsNeverChooseWhatThePlayerHas() {
        // une sortie n'a pas de choix : la premiere variante que JEI montre, jamais celle que le joueur a
        List<CraftingMemory.Contents.Entry> out = EncoderFill.condenseOutputs(
                List.of(slot(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS))), 3);
        assertEquals(List.of(e(Items.OAK_PLANKS, 1)), out);
        assertEquals(key(Items.OAK_PLANKS), out.getFirst().key());
    }

    // -- les piles refusees : le « + » de JEI les saute comme le fait la grille du terminal sans fil ------------------------------------

    private static final Predicate<ItemStack> NO_OAK = stack -> !stack.is(Items.OAK_PLANKS);

    private static ShapelessRecipe shapeless(Ingredient... ingredients) {
        return new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.STICK, 4), NonNullList.of(Ingredient.EMPTY, ingredients));
    }

    @Test
    void craftingGridTakesTheFirstAcceptedAlternative() {
        ShapelessRecipe recipe = shapeless(Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS));
        assertTrue(EncoderFill.craftingGrid(recipe, stack -> false, NO_OAK).getFirst().is(Items.BIRCH_PLANKS), "le chene est refuse : le bouleau le remplace");
        // et ce que le joueur a ne passe pas devant une exigence : l'objet refuse n'est pas pris, meme en stock
        assertTrue(EncoderFill.craftingGrid(recipe, stack -> stack.is(Items.OAK_PLANKS), NO_OAK).getFirst().is(Items.BIRCH_PLANKS));
        assertFalse(EncoderFill.refused(recipe, NO_OAK), "un ingredient qui a une alternative acceptee n'est pas bloque");
    }

    @Test
    void anIngredientWhoseAlternativesAreAllRefusedBlocksTheGrid() {
        ShapelessRecipe recipe = shapeless(Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.STICK));
        assertTrue(EncoderFill.refused(recipe, NO_OAK), "le seul chene de la recette est refuse");
        assertNull(EncoderFill.craftingGrid(recipe, stack -> false, NO_OAK), "la grille ne peut pas etre remplie");
        assertFalse(EncoderFill.refused(recipe, stack -> true));
    }

    @Test
    void condenseSkipsRefusedItemAlternatives() {
        List<CraftingMemory.Contents.Entry> in = EncoderFill.condense(
                List.of(slot(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS, 2))), stack -> false, 9, NO_OAK);
        assertEquals(List.of(e(Items.BIRCH_PLANKS, 2)), in, "la premiere alternative acceptee");
        // un liquide n'est jamais refuse : une case qui a un liquide en alternative n'est pas bloquee
        List<List<Object>> mixed = List.of(slot(new ItemStack(Items.OAK_PLANKS), new FluidStack(Fluids.WATER, 250)));
        assertFalse(EncoderFill.refused(mixed, NO_OAK));
        assertEquals(List.of(e(Fluids.WATER, 250)), EncoderFill.condense(mixed, stack -> false, 9, NO_OAK));
    }

    @Test
    void aSlotWhoseItemsAreAllRefusedIsBlockedAndGivesNothing() {
        List<List<Object>> slots = List.of(slot(new ItemStack(Items.OAK_PLANKS)), slot(new ItemStack(Items.STICK)));
        assertTrue(EncoderFill.refused(slots, NO_OAK));
        assertEquals(List.of(e(Items.STICK, 1)), EncoderFill.condense(slots, stack -> false, 9, NO_OAK), "ce qui est refuse ne devient jamais une entree");
        assertFalse(EncoderFill.refused(slots, stack -> true));
        assertFalse(EncoderFill.refused(List.of(slot(), slot(new ItemStack(Items.STICK))), NO_OAK), "une case sans rien de lisible n'est pas une case refusee");
    }

    @Test
    void anOutputHasNoAlternativeToFallBackOn() {
        // la sortie est la premiere variante lisible de JEI : si on la refuse, la sortie ne se grave pas, elle ne devient pas une autre sortie
        List<List<Object>> outputs = List.of(slot(new ItemStack(Items.OAK_PLANKS)));
        assertTrue(EncoderFill.refusedOutputs(outputs, NO_OAK));
        assertEquals(List.of(), EncoderFill.condenseOutputs(outputs, 3, NO_OAK), "rien n'est grave a la place");
        assertEquals(List.of(e(Items.STICK, 1)), EncoderFill.condenseOutputs(List.of(slot(new ItemStack(Items.STICK))), 3, NO_OAK));
        assertFalse(EncoderFill.refusedOutputs(List.of(slot(new ItemStack(Items.STICK))), NO_OAK));
    }

    @Test
    void anOutputIsItsFirstReadableVariantAndABlockedOneDoesNotFallBack() {
        // [refusee, acceptee] : la premiere variante est la sortie, elle est refusee, la case bloque et la deuxieme ne la remplace pas
        List<List<Object>> outputs = List.of(slot(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS)));
        assertTrue(EncoderFill.refusedOutputs(outputs, NO_OAK), "la premiere variante est refusee : la case est bloquee");
        assertEquals(List.of(), EncoderFill.condenseOutputs(outputs, 3, NO_OAK), "le bouleau ne prend pas la place du chene");
        // [acceptee, refusee] : la sortie est la premiere, elle passe, la seconde n'est jamais regardee
        List<List<Object>> accepted = List.of(slot(new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.OAK_PLANKS)));
        assertFalse(EncoderFill.refusedOutputs(accepted, NO_OAK));
        assertEquals(List.of(e(Items.BIRCH_PLANKS, 1)), EncoderFill.condenseOutputs(accepted, 3, NO_OAK));
        // une case sans rien de lisible, ou un liquide d'abord, ne bloque pas
        assertFalse(EncoderFill.refusedOutputs(List.of(slot(), slot(new FluidStack(Fluids.WATER, 250), new ItemStack(Items.OAK_PLANKS))), NO_OAK));
    }

    // -- le reseau voisin de l'encodeur passe devant l'inventaire ------------------------------------------------------------

    private static final Ingredient STONES = Ingredient.of(Items.DIORITE, Items.ANDESITE, Items.STONE);

    private static Predicate<CraftKey> only(Item... items) {
        List<CraftKey> keys = Arrays.stream(items).map(item -> key(item)).toList();
        return keys::contains;
    }

    private static Predicate<CraftKey> none() {
        return key -> false;
    }

    @Test
    void aCraftableAlternativeWinsOverOneInStock() {
        // le reseau fabrique l'andesite, la diorite (premiere de la liste) est en stock et dans l'inventaire : l'andesite est posee
        EncoderFill.Preference preference = new EncoderFill.Preference(only(Items.ANDESITE), only(Items.DIORITE), only(Items.DIORITE));
        assertTrue(EncoderFill.craftingGrid(shapeless(STONES), preference, stack -> true).getFirst().is(Items.ANDESITE));
        assertTrue(EncoderFill.pick(Arrays.asList(STONES.getItems()), preference, stack -> true).is(Items.ANDESITE));
    }

    @Test
    void networkStockBeatsTheInventory() {
        // rien de fabricable : la pierre du reseau passe devant la diorite de l'inventaire
        EncoderFill.Preference preference = new EncoderFill.Preference(none(), only(Items.STONE), only(Items.DIORITE));
        assertTrue(EncoderFill.craftingGrid(shapeless(STONES), preference, stack -> true).getFirst().is(Items.STONE));
        // a rang egal, l'ordre de la recette : deux alternatives fabricables, la premiere gagne
        EncoderFill.Preference both = new EncoderFill.Preference(only(Items.STONE, Items.ANDESITE), none(), none());
        assertTrue(EncoderFill.craftingGrid(shapeless(STONES), both, stack -> true).getFirst().is(Items.ANDESITE));
    }

    @Test
    void withoutNetworkTheOldOrderStays() {
        // sans reseau : l'inventaire, puis la premiere, comme l'ancienne surcharge
        ShapelessRecipe recipe = shapeless(STONES);
        EncoderFill.Preference inventory = EncoderFill.Preference.inventory(stack -> stack.is(Items.STONE));
        assertTrue(EncoderFill.craftingGrid(recipe, inventory, stack -> true).getFirst().is(Items.STONE));
        assertTrue(EncoderFill.craftingGrid(recipe, stack -> stack.is(Items.STONE)).getFirst().is(Items.STONE));
        assertTrue(EncoderFill.craftingGrid(recipe, EncoderFill.Preference.inventory(stack -> false), stack -> true).getFirst().is(Items.DIORITE));
        assertTrue(EncoderFill.craftingGrid(recipe, EncoderFill.Preference.NONE, stack -> true).getFirst().is(Items.DIORITE));
        // un liquide n'est jamais « dans l'inventaire »
        assertEquals(EncoderFill.Preference.OTHER, inventory.rank(CraftKey.of(new FluidStack(Fluids.WATER, 1000))));
    }

    @Test
    void aRefusedCraftableAlternativeIsSkipped() {
        Predicate<ItemStack> noAndesite = stack -> !stack.is(Items.ANDESITE);
        EncoderFill.Preference preference = new EncoderFill.Preference(only(Items.ANDESITE), none(), only(Items.STONE));
        assertTrue(EncoderFill.craftingGrid(shapeless(STONES), preference, noAndesite).getFirst().is(Items.STONE),
                "l'andesite est fabricable mais refusee : la pierre de l'inventaire la remplace");
        assertTrue(EncoderFill.pick(Arrays.asList(STONES.getItems()), preference, noAndesite).is(Items.STONE));
        assertFalse(EncoderFill.ranked(Arrays.asList(STONES.getItems()), preference, noAndesite, 32).stream().anyMatch(stack -> stack.is(Items.ANDESITE)));
    }

    @Test
    void pickFallsBackOnTheFirstWhenEverythingIsRefused() {
        // le serveur pose alors la premiere : le menu la refuse et le dit, comme une pile envoyee seule
        assertTrue(EncoderFill.pick(List.of(new ItemStack(Items.OAK_PLANKS)), EncoderFill.Preference.NONE, NO_OAK).is(Items.OAK_PLANKS));
        assertTrue(EncoderFill.pick(List.of(), EncoderFill.Preference.NONE, stack -> true).isEmpty());
        assertTrue(EncoderFill.pick(List.of(ItemStack.EMPTY), EncoderFill.Preference.NONE, stack -> true).isEmpty());
    }

    @Test
    void rankedPutsCraftablesThenTheInventoryFirstAndIsBounded() {
        EncoderFill.Preference preference = new EncoderFill.Preference(only(Items.STONE), none(), only(Items.ANDESITE));
        List<ItemStack> ranked = EncoderFill.ranked(Arrays.asList(STONES.getItems()), preference, stack -> true, 32);
        assertEquals(List.of(Items.STONE, Items.ANDESITE, Items.DIORITE), ranked.stream().map(ItemStack::getItem).toList());
        assertEquals(List.of(Items.STONE, Items.ANDESITE), EncoderFill.ranked(Arrays.asList(STONES.getItems()), preference, stack -> true, 2)
                .stream().map(ItemStack::getItem).toList(), "au plus 2 : ce qui sert reste");
        assertTrue(EncoderFill.ranked(List.of(new ItemStack(Items.STONE, 12)), preference, stack -> true, 32).getFirst().getCount() == 1);
    }

    @Test
    void craftingCellsKeepEveryAlternativeInPlace() {
        List<List<ItemStack>> cells = EncoderFill.craftingCells(shapeless(STONES, Ingredient.of(Items.STICK)));
        assertEquals(9, cells.size());
        assertEquals(3, cells.get(0).size());
        assertTrue(cells.get(1).getFirst().is(Items.STICK));
        assertTrue(cells.subList(2, 9).stream().allMatch(List::isEmpty));
        assertNull(EncoderFill.craftingCells(shapeless()), "aucun ingredient : pas de grille");
    }

    @Test
    void processingInputsFollowThePreference() {
        // une case « eau ou seau d'eau » : le reseau fabrique l'eau, le joueur a le seau ; une case de pierres : la pierre du reseau
        List<List<Object>> slots = List.of(slot(new ItemStack(Items.WATER_BUCKET), new FluidStack(Fluids.WATER, 1000)), slot((Object[]) STONES.getItems()));
        Predicate<CraftKey> water = key -> key.equals(CraftKey.of(new FluidStack(Fluids.WATER, 1)));
        EncoderFill.Preference preference = new EncoderFill.Preference(water, only(Items.STONE), only(Items.WATER_BUCKET, Items.DIORITE));
        assertEquals(List.of(e(Fluids.WATER, 1000), e(Items.STONE, 1)), EncoderFill.condense(slots, preference, 9, stack -> true));
        // sans reseau : le seau de l'inventaire, la diorite (premiere)
        assertEquals(List.of(e(Items.WATER_BUCKET, 1), e(Items.DIORITE, 1)), EncoderFill.condense(slots, stack -> stack.is(Items.WATER_BUCKET), 9));
        List<CraftingMemory.Contents.Entry> ranked = EncoderFill.rankedEntries(slots.getFirst(), preference, stack -> true, 32);
        assertEquals(List.of(e(Fluids.WATER, 1000), e(Items.WATER_BUCKET, 1)), ranked, "l'eau fabricable d'abord");
    }

    @Test
    void identicalProcessingCasesAreGroupedAndChosenOnTheServer() {
        List<CraftingMemory.Contents.Entry> stones = List.of(e(Items.DIORITE, 1), e(Items.STONE, 1));
        List<List<CraftingMemory.Contents.Entry>> grouped = EncoderFill.grouped(List.of(stones, List.of(), stones, List.of(e(Items.STICK, 2)),
                List.of(e(Items.DIORITE, 3), e(Items.STONE, 3))));
        assertEquals(List.of(List.of(e(Items.DIORITE, 5), e(Items.STONE, 5)), List.of(e(Items.STICK, 2))), grouped,
                "trois cases aux memes cles n'en font qu'une, les quantites s'ajoutent ; la case vide disparait");
        assertEquals(List.of(List.of(e(Items.STICK, Long.MAX_VALUE))), EncoderFill.grouped(List.of(List.of(e(Items.STICK, Long.MAX_VALUE)), List.of(e(Items.STICK, 5)))),
                "l'addition sature");

        EncoderFill.Preference preference = new EncoderFill.Preference(only(Items.STONE), none(), none());
        assertEquals(List.of(e(Items.STONE, 5), e(Items.STICK, 2)), EncoderFill.condenseChoices(grouped, preference, key -> true));
        assertEquals(List.of(e(Items.DIORITE, 5), e(Items.STICK, 2)), EncoderFill.condenseChoices(grouped, EncoderFill.Preference.NONE, key -> true));
        // une alternative refusee n'est pas choisie ; si tout est refuse, la premiere part (le menu la refusera en le disant) ; l'air n'est jamais choisi
        assertEquals(List.of(e(Items.DIORITE, 5), e(Items.STICK, 2)), EncoderFill.condenseChoices(grouped, preference, key -> !key.equals(key(Items.STONE))));
        assertEquals(List.of(e(Items.STICK, 2)), EncoderFill.condenseChoices(List.of(List.of(e(Items.AIR, 4)), List.of(e(Items.AIR, 1), e(Items.STICK, 2))),
                EncoderFill.Preference.NONE, key -> true));
        assertEquals(List.of(e(Items.STICK, 3)), EncoderFill.condenseChoices(List.of(List.of(e(Items.STICK, 1)), List.of(e(Items.STICK, 2))),
                EncoderFill.Preference.NONE, key -> false), "les cles identiques s'additionnent");
    }

    @Test
    void aChemicalReadByTheRecipeViewerIsAnInputAndAnOutput() {
        // l'afficheur de recettes traduit un produit chimique de Mekanism en ressource de motif : elle passe telle quelle
        CraftingMemory.Contents.Entry redstone = new CraftingMemory.Contents.Entry(
                CraftKey.chemical(ResourceLocation.fromNamespaceAndPath("mekanism", "redstone")), 10);
        List<CraftingMemory.Contents.Entry> in = EncoderFill.condense(List.of(slot(new ItemStack(Items.COPPER_INGOT)), slot(redstone)),
                stack -> false, 9);
        assertEquals(List.of(e(Items.COPPER_INGOT, 1), redstone), in);
        assertEquals(List.of(redstone), EncoderFill.condenseOutputs(List.of(slot(redstone)), 3));
        assertFalse(EncoderFill.refused(List.of(slot(redstone)), stack -> false));
    }
}
