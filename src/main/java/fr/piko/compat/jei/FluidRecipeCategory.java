package fr.piko.compat.jei;

import fr.piko.Piko;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;

/** Categorie JEI des recettes a liquides (forge, autel, moulage, distillateur) : entrees, fleche, sorties, note. */
public class FluidRecipeCategory implements IRecipeCategory<FluidDisplay> {
    private static final int SLOT = 18;
    private static final int MAX_INPUTS = 4;
    private static final int ARROW_X = MAX_INPUTS * SLOT + 4;
    private static final int OUTPUT_X = ARROW_X + 28;

    private final RecipeType<FluidDisplay> type;
    private final Component title;
    private final IDrawable icon;
    private final IDrawable arrow;

    public FluidRecipeCategory(String id, ItemLike catalyst, IGuiHelper gui) {
        this.type = type(id);
        this.title = Component.translatable("jei.piko." + id);
        this.icon = gui.createDrawableItemLike(catalyst);
        this.arrow = gui.getRecipeArrow();
    }

    public static RecipeType<FluidDisplay> type(String id) {
        return RecipeType.create(Piko.MOD_ID, id, FluidDisplay.class);
    }

    @Override
    public RecipeType<FluidDisplay> getRecipeType() {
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
        return OUTPUT_X + 2 * SLOT + 2;
    }

    @Override
    public int getHeight() {
        return 32;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FluidDisplay display, IFocusGroup focuses) {
        int x = 1;
        for (var items : display.items()) {
            builder.addSlot(RecipeIngredientRole.INPUT, x, 1).setStandardSlotBackground().addItemStacks(items);
            x += SLOT;
        }
        for (FluidStack fluid : display.fluids()) {
            fluidSlot(builder, RecipeIngredientRole.INPUT, x, fluid);
            x += SLOT;
        }
        x = OUTPUT_X;
        for (var items : display.outItems()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, x, 1).setOutputSlotBackground().addItemStacks(items);
            x += SLOT;
        }
        for (FluidStack fluid : display.outFluids()) {
            fluidSlot(builder, RecipeIngredientRole.OUTPUT, x, fluid);
            x += SLOT;
        }
    }

    private static void fluidSlot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, FluidStack fluid) {
        builder.addSlot(role, x, 1).setStandardSlotBackground().setFluidRenderer(fluid.getAmount(), false, 16, 16)
                .addFluidStack(fluid.getFluid(), fluid.getAmount());
    }

    @Override
    public void draw(FluidDisplay display, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, ARROW_X, 1);
        graphics.drawString(Minecraft.getInstance().font, display.note(), 1, 22, 0xFF808080, false);
    }

    /** Raccourci : un seul choix d'objet. */
    static List<ItemStack> one(ItemStack stack) {
        return List.of(stack);
    }
}
