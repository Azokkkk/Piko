package fr.piko.machine;

import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Le distillateur lit ses recettes piko:distilling ; celles de Piko sont ecrites par la datagen. */
public final class DistillerRecipes {
    private DistillerRecipes() {}

    /** La distillation de l'objet (recettes piko:distilling du niveau), la premiere par identifiant. */
    public static Optional<fr.piko.api.forge.DistillingRecipe> find(net.minecraft.world.level.Level level, ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : level.getRecipeManager().getRecipesFor(fr.piko.api.forge.ForgeRecipeTypes.DISTILLING.get(),
                new net.minecraft.world.item.crafting.SingleRecipeInput(stack), level).stream().min(fr.piko.forge.ForgeRecipes.BY_ID)
                .map(net.minecraft.world.item.crafting.RecipeHolder::value);
    }
}
