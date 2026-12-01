package fr.piko.storage;

import fr.piko.Piko;
import fr.piko.recipe.EngineeringRecipe;
import fr.piko.test.CraftingTerminalGameTests;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La recherche de recette d'une grille, {@link GridCraft#find}. Cette classe est dans le paquet de {@code GridCraft}, qui n'est pas public :
 * c'est la seule facon de l'appeler directement, sans passer par un des appelants qui la masqueraient.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class GridCraftGameTests {
    private static CraftingInput sticks() {
        return CraftingInput.of(3, 3, List.of(new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
    }

    /** Une recette par son identifiant (plusieurs recettes donnent des batons : on veut celle des planches). */
    private static RecipeHolder<?> recipe(Level level, ResourceLocation id) {
        return level.getRecipeManager().byKey(id).orElseThrow();
    }

    private static RecipeHolder<?> stickRecipe(Level level) {
        return recipe(level, ResourceLocation.withDefaultNamespace("stick"));
    }

    private static RecipeHolder<?> encoderRecipe(Level level) {
        return recipe(level, Piko.id("engineering/pattern_encoder"));
    }

    /** Une recette d'etabli, une d'ingenierie : chacune est trouvee, avec son type. */
    @GameTest(template = "empty")
    public static void findReturnsTheRecipeOfEachType(GameTestHelper helper) {
        Level level = helper.getLevel();
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> workbench = GridCraft.find(level, sticks(), null);
        helper.assertTrue(workbench.isPresent() && workbench.get().value().getType() == RecipeType.CRAFTING
                && workbench.get().value().getResultItem(level.registryAccess()).is(Items.STICK), "deux planches : la recette d'etabli des batons : " + workbench);

        RecipeHolder<?> encoder = encoderRecipe(level);
        List<ItemStack> cells = EncoderFill.craftingGrid(encoder.value(), stack -> false);
        helper.assertTrue(cells != null, "l'encodeur a une grille");
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> engineering = GridCraft.find(level, CraftingInput.of(3, 3, cells), null);
        helper.assertTrue(engineering.isPresent() && engineering.get().id().equals(encoder.id()), "la grille de l'encodeur : sa recette d'ingenierie : " + engineering);

        helper.assertTrue(GridCraft.find(level, CraftingInput.of(3, 3, List.of(new ItemStack(Items.DIRT), ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY)), null).isEmpty(),
                "une terre seule ne fait rien");
        helper.succeed();
    }

    /**
     * La recette d'ingenierie passe avant celle d'etabli : on ajoute pour un instant une recette d'ingenierie dont la grille est celle des batons
     * (deux planches l'une sur l'autre, un diamant en resultat), et la recherche la prefere a celle des batons. Les recettes sont remises
     * telles qu'elles etaient dans la meme foulee (le serveur n'a qu'un fil : aucun autre test ne la voit).
     */
    @GameTest(template = "empty")
    public static void findPrefersTheEngineeringRecipeOverTheWorkbench(GameTestHelper helper) {
        Level level = helper.getLevel();
        RecipeManager recipes = level.getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        RecipeHolder<EngineeringRecipe> fake = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "test_batons_d_ingenieur"),
                new EngineeringRecipe(ShapedRecipePattern.of(Map.of('P', Ingredient.of(Items.OAK_PLANKS)), List.of("P", "P")), new ItemStack(Items.DIAMOND)));
        try {
            List<RecipeHolder<?>> both = new ArrayList<>(original);
            both.add(fake);
            recipes.replaceRecipes(both);
            Optional<RecipeHolder<? extends Recipe<CraftingInput>>> found = GridCraft.find(level, sticks(), null);
            helper.assertTrue(found.isPresent() && found.get().id().equals(fake.id()), "la recette d'ingenierie passe avant celle d'etabli : " + found);
            helper.assertTrue(GridCraft.preview(level, List.of(new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS)))
                    .is(Items.DIAMOND), "l'apercu est ce que cette recette fabrique");
        } finally {
            recipes.replaceRecipes(original);
        }
        helper.assertTrue(GridCraft.find(level, sticks(), null).map(found -> found.value().getResultItem(level.registryAccess()).is(Items.STICK)).orElse(false),
                "les recettes sont remises : de nouveau des batons");
        helper.succeed();
    }

    /**
     * La derniere recette trouvee ({@code last}) est essayee en premier quand elle est du type cherche, et ignoree quand elle est d'un autre
     * type : une recette d'ingenierie ne se passe pas a la recherche d'etabli (et inversement), ni ne fausse le resultat.
     */
    @GameTest(template = "empty")
    public static void findIgnoresALastRecipeOfAnotherType(GameTestHelper helper) {
        Level level = helper.getLevel();
        RecipeHolder<?> encoder = encoderRecipe(level);
        RecipeHolder<?> stickRecipe = stickRecipe(level);

        // une derniere recette d'ingenierie, une grille d'etabli : la bonne recette d'etabli, sans erreur de type
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> workbench = GridCraft.find(level, sticks(), encoder);
        helper.assertTrue(workbench.isPresent() && workbench.get().id().equals(stickRecipe.id()), "une derniere recette d'ingenierie est ignoree : " + workbench);

        // une derniere recette d'etabli, une grille d'ingenierie : la recette d'ingenierie
        List<ItemStack> cells = EncoderFill.craftingGrid(encoder.value(), stack -> false);
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> engineering = GridCraft.find(level, CraftingInput.of(3, 3, cells), stickRecipe);
        helper.assertTrue(engineering.isPresent() && engineering.get().id().equals(encoder.id()), "une derniere recette d'etabli est ignoree : " + engineering);

        // une derniere recette du bon type est reprise telle quelle quand la grille lui va encore
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> again = GridCraft.find(level, sticks(), stickRecipe);
        helper.assertTrue(again.isPresent() && again.get().id().equals(stickRecipe.id()), "la derniere recette du bon type est reprise : " + again);

        // et une derniere recette du bon type que la grille n'accepte plus ne la fausse pas
        CraftingInput dirt = CraftingInput.of(3, 3, List.of(new ItemStack(Items.DIRT), ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(GridCraft.find(level, dirt, stickRecipe).isEmpty(), "une derniere recette qui ne va plus n'invente rien");
        helper.succeed();
    }

    /**
     * Les deux assembleurs (celui du processeur et l'assembleur moleculaire) rangent tout ce que rend {@link GridCraft#craft}, et la fabrication
     * automatique ne voit que cela. Un cristal qui se rend lui-meme ({@link CraftingTerminalGameTests#crystalRecipe}) y est une seule fois :
     * abime d'un point (ou intact, pour le cristal maitre), apres le resultat et avant le surplus des cases. Use, il ne rend rien. Ni perdu ni
     * double, et la grille donnee n'est pas touchee.
     */
    @GameTest(template = "empty")
    public static void craftGivesTheCrystalBackOnce(GameTestHelper helper) {
        Level level = helper.getLevel();
        RecipeManager recipes = level.getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        try {
            List<RecipeHolder<?>> both = new ArrayList<>(original);
            both.add(CraftingTerminalGameTests.crystalRecipe());
            recipes.replaceRecipes(both);

            List<ItemStack> grid = crystalCells(new ItemStack(Items.SHEARS), 3);
            GridCraft.Outcome outcome = GridCraft.craft(level, grid);
            List<ItemStack> stacks = outcome.stacks();
            helper.assertTrue(outcome.crafted() && stacks.size() == 6 && stacks.get(0).is(Items.DIAMOND), "le diamant d'abord : " + stacks);
            helper.assertTrue(stacks.get(1).is(Items.SHEARS) && stacks.get(1).getDamageValue() == 1, "puis le cristal abime d'un point : " + stacks);
            helper.assertTrue(stacks.subList(2, 6).stream().allMatch(stack -> stack.is(Items.GOLD_NUGGET) && stack.getCount() == 2), "puis le surplus : " + stacks);
            helper.assertTrue(stacks.stream().filter(stack -> stack.is(Items.SHEARS)).count() == 1, "un seul cristal : " + stacks);
            helper.assertTrue(grid.get(4).getDamageValue() == 0 && grid.get(1).getCount() == 3, "la grille donnee n'est pas touchee : " + grid);

            List<ItemStack> master = GridCraft.craft(level, crystalCells(new ItemStack(Items.TOTEM_OF_UNDYING), 1)).stacks();
            helper.assertTrue(master.size() == 2 && master.get(0).is(Items.DIAMOND) && master.get(1).is(Items.TOTEM_OF_UNDYING) && master.get(1).getCount() == 1,
                    "le cristal maitre revient intact, une fois : " + master);

            ItemStack worn = new ItemStack(Items.SHEARS);
            worn.setDamageValue(worn.getMaxDamage());
            List<ItemStack> spent = GridCraft.craft(level, crystalCells(worn, 1)).stacks();
            helper.assertTrue(spent.size() == 1 && spent.get(0).is(Items.DIAMOND), "le cristal use ne rend rien : " + spent);
        } finally {
            recipes.replaceRecipes(original);
        }
        helper.succeed();
    }

    // les neuf cases de la recette du cristal : le cristal au centre, autant de pepites dans chacune des quatre cases autour
    private static List<ItemStack> crystalCells(ItemStack crystal, int nuggets) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(ItemStack.EMPTY);
        }
        CraftingTerminalGameTests.crystalGrid(crystal, nuggets).forEach(cells::set);
        return cells;
    }
}
