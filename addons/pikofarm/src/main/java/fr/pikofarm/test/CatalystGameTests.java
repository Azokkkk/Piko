package fr.pikofarm.test;

import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeInput;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le catalyseur de carbone se fait dans tous les mondes, Mekanism compris : avec lui, Piko broie le charbon en poudre de Mekanism, et la
 * presse de Piko choisit la premiere recette qui prend la pile. Chaque entree du catalyseur n'a donc qu'une recette par machine.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class CatalystGameTests {
    private static final List<Item> COALS = List.of(Items.COAL, Items.CHARCOAL);

    @SuppressWarnings("unchecked")
    private static RecipeType<MachineRecipe> type(String machine) {
        return (RecipeType<MachineRecipe>) BuiltInRegistries.RECIPE_TYPE.get(ResourceLocation.fromNamespaceAndPath("piko", machine));
    }

    /** Ce que la machine de Piko fait de cette pile : la premiere recette qui la prend, comme la machine elle-meme. */
    private static ItemStack made(GameTestHelper helper, String machine, ItemStack input) {
        var level = helper.getLevel();
        return level.getRecipeManager().getRecipeFor(type(machine), new MachineRecipeInput(List.of(input)), level)
                .map(holder -> holder.value().result().copy()).orElse(ItemStack.EMPTY);
    }

    /** Toutes les recettes de cette machine qui prennent cette pile. */
    private static List<ResourceLocation> takers(GameTestHelper helper, String machine, ItemStack input) {
        var level = helper.getLevel();
        MachineRecipeInput recipeInput = new MachineRecipeInput(List.of(input));
        List<ResourceLocation> found = new ArrayList<>();
        for (RecipeHolder<MachineRecipe> holder : level.getRecipeManager().getAllRecipesFor(type(machine))) {
            if (holder.value().matches(recipeInput, level)) {
                found.add(holder.id());
            }
        }
        return found;
    }

    @GameTest(template = "empty")
    public static void twoCoalsPressIntoACarbonCatalyst(GameTestHelper helper) {
        for (Item coal : COALS) {
            ItemStack made = made(helper, "pressing", new ItemStack(coal, 2));
            helper.assertTrue(made.is(FarmItems.CARBON_CATALYST.get()) && made.getCount() == 1,
                    "2 " + BuiltInRegistries.ITEM.getKey(coal) + " presses donnent un catalyseur, obtenu " + made);
        }
        helper.succeed();
    }

    /** Une pile pleine de charbon (ou de poudre de carbone) n'est prise que par une recette du broyeur et une de la presse. */
    @GameTest(template = "empty")
    public static void carbonInputsHaveNoRival(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        List<Item> inputs = new ArrayList<>(COALS);
        inputs.add(FarmItems.CARBON_DUST.get());
        for (Item input : inputs) {
            for (String machine : List.of("crushing", "pressing")) {
                List<ResourceLocation> takers = takers(helper, machine, new ItemStack(input, 64));
                if (takers.size() > 1) {
                    faults.add(machine + " de " + BuiltInRegistries.ITEM.getKey(input) + " : " + takers);
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "recettes rivales : " + faults);
        helper.succeed();
    }
}
