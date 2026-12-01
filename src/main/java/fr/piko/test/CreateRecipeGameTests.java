package fr.piko.test;

import fr.piko.Piko;
import fr.piko.compat.create.CreateCompat;
import fr.piko.datagen.PikoCreateRecipes;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeInput;
import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les recettes de Create dans les machines Piko ({@link PikoCreateRecipes}). Aucune classe Create n'est importee : sans Create, les
 * recettes doivent etre absentes et les tests de machine reussissent tout de suite.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CreateRecipeGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** Chaque recette existe si le mod qu'elle reprend est charge (et pas celui qui l'efface), avec le bon resultat ; sinon non. */
    @GameTest(template = "empty")
    public static void createRecipesFollowTheirMod(GameTestHelper helper) {
        recipesFollowTheirMods(helper, PikoCreateRecipes.ALL);
    }

    static void recipesFollowTheirMods(GameTestHelper helper, List<PikoCreateRecipes.Recipe> all) {
        var recipes = helper.getLevel().getRecipeManager();
        for (PikoCreateRecipes.Recipe expected : all) {
            Optional<RecipeHolder<?>> holder = recipes.byKey(expected.id());
            if (!expected.active(ModList.get()::isLoaded)) {
                helper.assertTrue(holder.isEmpty(), "avec " + expected.mods() + " sans " + expected.unless() + " seulement : " + expected.id());
                continue;
            }
            helper.assertTrue(holder.isPresent(), "avec " + expected.mods() + ", recette " + expected.id());
            helper.assertTrue(holder.get().value() instanceof MachineRecipe recipe && expected.kind().is(recipe.kind())
                    && recipe.result().is(item(expected.result())) && recipe.result().getCount() == expected.count()
                    && recipe.ingredients().size() == expected.inputs().size(), "contenu de " + expected.id());
        }
        helper.succeed();
    }

    /**
     * Aucune autre recette de la machine ne prend les memes entrees : sinon la machine choisirait l'une ou l'autre au hasard. Pour une
     * recette a un ingredient, chaque objet de l'ingredient est essaye (toutes les laines, toutes les pierres d'un tag) ; au-dela, le
     * premier objet de chacun. Les piles sont pleines, pour trouver aussi une recette qui en demande plus.
     */
    @GameTest(template = "empty")
    public static void createRecipesHaveNoRival(GameTestHelper helper) {
        recipesHaveNoRival(helper, PikoCreateRecipes.ALL);
    }

    static void recipesHaveNoRival(GameTestHelper helper, List<PikoCreateRecipes.Recipe> all) {
        var recipes = helper.getLevel().getRecipeManager();
        for (PikoCreateRecipes.Recipe expected : all) {
            if (!expected.active(ModList.get()::isLoaded)) {
                continue;
            }
            MachineRecipe recipe = (MachineRecipe) recipes.byKey(expected.id()).orElseThrow().value();
            List<List<ItemStack>> inputs = new ArrayList<>();
            if (recipe.ingredients().size() == 1) {
                for (ItemStack stack : recipe.ingredients().getFirst().ingredient().getItems()) {
                    inputs.add(List.of(stack.copyWithCount(stack.getMaxStackSize())));
                }
            } else {
                List<ItemStack> stacks = new ArrayList<>();
                for (SizedIngredient ingredient : recipe.ingredients()) {
                    ItemStack stack = ingredient.ingredient().getItems()[0];
                    stacks.add(stack.copyWithCount(stack.getMaxStackSize()));
                }
                inputs.add(stacks);
            }
            helper.assertTrue(!inputs.isEmpty(), expected.id() + " : aucun objet en entree");
            for (List<ItemStack> stacks : inputs) {
                MachineRecipeInput input = new MachineRecipeInput(stacks);
                List<ResourceLocation> found = recipes.getAllRecipesFor(expected.kind().type()).stream()
                        .filter(holder -> holder.value().matches(input, helper.getLevel())).map(RecipeHolder::id).toList();
                helper.assertTrue(found.equals(List.of(expected.id())), stacks + " : " + found + " au lieu de " + expected.id());
            }
        }
        helper.succeed();
    }

    /** Pose la machine, la remplit d'energie et de ses entrees, puis attend le resultat dans sa sortie. */
    static void process(GameTestHelper helper, Block machine, String result, int count, ItemStack... inputs) {
        helper.setBlock(CENTER, machine);
        ProcessingMachineBlockEntity entity = helper.getBlockEntity(CENTER);
        entity.getEnergy().setStored(20_000);
        for (int slot = 0; slot < inputs.length; slot++) {
            entity.guiItems().setStackInSlot(slot, inputs[slot]);
        }
        int output = entity.kind().outputSlot();
        helper.succeedWhen(() -> {
            ItemStack made = entity.guiItems().getStackInSlot(output);
            helper.assertTrue(made.is(item(result)) && made.getCount() == count, count + " " + result + " attendus, obtenu " + made);
            for (int slot = 0; slot < inputs.length; slot++) {
                helper.assertTrue(entity.guiItems().getStackInSlot(slot).isEmpty(), "l'entree " + slot + " est consommee");
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void alloySmelterMakesBrass(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.ALLOY_SMELTER.get(), "create:brass_ingot", 2,
                new ItemStack(item("create:zinc_ingot")), new ItemStack(Items.COPPER_INGOT));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void pressMakesIronSheet(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.ELECTRIC_PRESS.get(), "create:iron_sheet", 1, new ItemStack(Items.IRON_INGOT));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherCrushesRawZinc(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CRUSHER.get(), "create:crushed_raw_zinc", 4, new ItemStack(item("create:raw_zinc"), 3));
    }

    /** Le minerai des abimes, que Create garde meme avec Mekanism (4 → 9 contre 1 → 2). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherDoublesDeepslateCoalOre(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CRUSHER.get(), "minecraft:coal", 9, new ItemStack(Items.DEEPSLATE_COAL_ORE, 4));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void purifierRefinesZincOre(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.PURIFIER.get(), "create:zinc_ingot", 3, new ItemStack(item("create:zinc_ore")));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void assemblerBuildsPrecisionMechanism(GameTestHelper helper) {
        if (!CreateCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), "create:precision_mechanism", 1, new ItemStack(item("create:large_cogwheel"), 5),
                new ItemStack(item("create:golden_sheet")), new ItemStack(item("create:cogwheel"), 5));
    }
}
