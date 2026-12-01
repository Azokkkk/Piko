package fr.piko.compat.jei;

import fr.piko.Piko;
import fr.piko.recipe.EngineeringRecipe;
import fr.piko.registry.PikoItems;
import java.util.Arrays;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;

/**
 * Recettes de l'etabli d'ingenieur : grille 3x3 et resultat. Les entrees passent par la grille d'etabli de JEI : toujours 9 cases, une
 * recette plus petite placee comme JEI place une recette d'etabli, pour que les « + » remplissent les bonnes cases.
 */
public class EngineeringRecipeCategory implements IRecipeCategory<RecipeHolder<EngineeringRecipe>> {
    public static final RecipeType<RecipeHolder<EngineeringRecipe>> TYPE = RecipeType.createRecipeHolderType(Piko.id("engineering"));
    private static final int SLOT = 18;

    private final IDrawable icon;
    private final IDrawableStatic arrow;
    private final ICraftingGridHelper craftingGridHelper;

    public EngineeringRecipeCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(PikoItems.ENGINEERING_TABLE.get());
        this.arrow = gui.getRecipeArrow();
        this.craftingGridHelper = gui.createCraftingGridHelper();
    }

    @Override
    public RecipeType<RecipeHolder<EngineeringRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.piko.engineering");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 3 * SLOT + 30 + SLOT + 4;
    }

    @Override
    public int getHeight() {
        return 3 * SLOT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<EngineeringRecipe> holder, IFocusGroup focuses) {
        EngineeringRecipe recipe = holder.value();
        List<List<ItemStack>> inputs = recipe.pattern().ingredients().stream().map(ingredient -> Arrays.asList(ingredient.getItems())).toList();
        List<IRecipeSlotBuilder> slots = craftingGridHelper.createAndSetInputs(builder, inputs, recipe.pattern().width(), recipe.pattern().height());
        slots.forEach(IRecipeSlotBuilder::setStandardSlotBackground);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 3 * SLOT + 31, SLOT + 1).setOutputSlotBackground().addItemStack(recipe.result());
    }

    @Override
    public void draw(RecipeHolder<EngineeringRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, 3 * SLOT + 4, SLOT + 1);
    }
}
