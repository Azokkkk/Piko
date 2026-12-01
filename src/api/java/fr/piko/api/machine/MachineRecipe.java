package fr.piko.api.machine;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Recette de machine : chaque ingredient (avec quantite) doit occuper un slot d'entree different,
 * et aucun slot d'entree ne doit contenir d'objet en trop.
 * time = 0 : duree par defaut de la machine. Le genre vient du serialiseur et ne figure pas dans le JSON.
 */
public record MachineRecipe(Holder<MachineRecipeKind> kind, List<SizedIngredient> ingredients, ItemStack result, int time)
        implements Recipe<MachineRecipeInput> {

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        return match(input) != null;
    }

    /** Pour chaque ingredient, l'index du slot qui le fournit ; null si la recette ne correspond pas. */
    @Nullable
    public int[] match(MachineRecipeInput input) {
        if (ingredients.size() > input.size()) {
            return null;
        }
        int[] slots = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            int found = -1;
            for (int slot = 0; slot < input.size(); slot++) {
                if (!used[slot] && ingredients.get(i).test(input.getItem(slot))) {
                    found = slot;
                    break;
                }
            }
            if (found < 0) {
                return null;
            }
            used[found] = true;
            slots[i] = found;
        }
        for (int slot = 0; slot < input.size(); slot++) {
            if (!used[slot] && !input.getItem(slot).isEmpty()) {
                return null;
            }
        }
        return slots;
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return kind.value().serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return kind.value().type();
    }

    /** Pas de livre de recettes pour les machines (evite les avertissements du client). */
    @Override
    public boolean isSpecial() {
        return true;
    }
}
