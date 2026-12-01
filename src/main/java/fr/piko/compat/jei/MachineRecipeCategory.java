package fr.piko.compat.jei;

import fr.piko.api.machine.MachineRecipe;
import java.util.Arrays;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Une categorie JEI par machine : entrees, fleche animee, sortie et duree. */
public class MachineRecipeCategory implements IRecipeCategory<RecipeHolder<MachineRecipe>> {
    private static final int SLOT = 18;
    private static final int MAX_INPUTS = 3;

    private final RecipeType<RecipeHolder<MachineRecipe>> type;
    private final Component title;
    private final IDrawable icon;
    private final IDrawableAnimated arrow;
    private final int defaultTicks;

    MachineRecipeCategory(RecipeType<RecipeHolder<MachineRecipe>> type, CategoryLook look, IGuiHelper gui) {
        this.type = type;
        this.title = look.title();
        this.icon = gui.createDrawableItemLike(look.icon());
        this.arrow = gui.createAnimatedRecipeArrow(look.ticks());
        this.defaultTicks = look.ticks();
    }

    @Override
    public RecipeType<RecipeHolder<MachineRecipe>> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return MAX_INPUTS * SLOT + 32 + SLOT + 4;
    }

    @Override
    public int getHeight() {
        return 30;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MachineRecipe> holder, IFocusGroup focuses) {
        MachineRecipe recipe = holder.value();
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            SizedIngredient ingredient = recipe.ingredients().get(i);
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * SLOT, 1)
                    .setStandardSlotBackground()
                    .addItemStacks(Arrays.asList(ingredient.getItems()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, MAX_INPUTS * SLOT + 33, 1)
                .setOutputSlotBackground()
                .addItemStack(recipe.result());
    }

    @Override
    public void draw(RecipeHolder<MachineRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, MAX_INPUTS * SLOT + 4, 2);
        int ticks = holder.value().time() > 0 ? holder.value().time() : defaultTicks;
        Component time = Component.translatable("gui.piko.seconds", String.format("%.1f", ticks / 20.0));
        graphics.drawString(Minecraft.getInstance().font, time, 1, 21, 0xFF808080, false);
    }
}
