package fr.piko.machine;

import fr.piko.api.machine.MachineRecipe;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Ce qu'une machine accepte dans ses entrees : un ingredient d'au moins une de ses recettes (recettes de cuisson
 * pour le four electrique). Evite qu'un tuyau ou un entonnoir bouche une machine avec des objets inutiles.
 */
public final class MachineIngredients {
    /** Par gestionnaire de recettes (client et serveur ont chacun le leur ; un /reload en cree un nouveau). */
    private static final Map<RecipeManager, Map<MachineKind, Map<Item, Boolean>>> CACHE = new WeakHashMap<>();

    private MachineIngredients() {}

    public static boolean accepts(Level level, MachineKind kind, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return CACHE.computeIfAbsent(level.getRecipeManager(), recipes -> new HashMap<>())
                .computeIfAbsent(kind, k -> new HashMap<>())
                .computeIfAbsent(stack.getItem(), item -> compute(level, kind, stack));
    }

    private static boolean compute(Level level, MachineKind kind, ItemStack stack) {
        ItemStack one = stack.copyWithCount(1);
        if (kind.recipeKind() == null) {
            return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(one), level).isPresent();
        }
        for (var holder : level.getRecipeManager().getAllRecipesFor(kind.recipeKind().type())) {
            MachineRecipe recipe = holder.value();
            if (recipe.ingredients().stream().anyMatch(sized -> sized.ingredient().test(one))) {
                return true;
            }
        }
        return false;
    }
}
