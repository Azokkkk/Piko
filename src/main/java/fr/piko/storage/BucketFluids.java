package fr.piko.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * Les vrais seaux pleins, que les liquides du reseau remplacent dans les fabrications : un seau de Minecraft ou d'un mod ({@link BucketItem})
 * et le seau de lait (quand le lait liquide de NeoForge est actif), qui contient exactement 1 000 mB. Les autres contenants (bonbonne, fioles,
 * reservoirs) ne comptent pas : on ne sait pas ce qu'ils font du liquide. La regle est celle d'AE2 ({@code AECraftingPattern.getItemOrFluidInput}),
 * reecrite : une case de seau ne passe au liquide que si la recette y rend un seau vide.
 */
public final class BucketFluids {
    /** mB d'un seau. */
    public static final int BUCKET = FluidType.BUCKET_VOLUME;

    private BucketFluids() {}

    /**
     * Le liquide d'un vrai seau plein, 1 000 mB, ou vide si la pile n'en est pas un (ou en a plusieurs). Par la poignee de liquide de l'objet,
     * ou, sans elle, comme NeoForge la donne aux seaux de Minecraft ({@link FluidBucketWrapper}).
     */
    public static FluidStack fluidOf(ItemStack stack) {
        if (stack.getCount() != 1 || !(stack.getItem() instanceof BucketItem || stack.is(Items.MILK_BUCKET))) {
            return FluidStack.EMPTY;
        }
        FluidStack fluid = FluidUtil.getFluidContained(stack).orElseGet(() -> new FluidBucketWrapper(stack.copy()).getFluid());
        return fluid.getAmount() == BUCKET ? fluid : FluidStack.EMPTY;
    }

    /** Vrai si la pile est un vrai seau plein. */
    public static boolean isFilled(ItemStack stack) {
        return !fluidOf(stack).isEmpty();
    }

    /**
     * Les cases de la grille ({@code 1 << i} pour la case {@code i}, des 9 de la recette) qui peuvent prendre le liquide du reseau a la place de
     * leur seau : un vrai seau plein, d'un seul exemplaire, ou la recette de la grille rend exactement un seau vide. 0 si la grille n'a pas de
     * recette. Les restes se lisent sur la grille telle quelle : certains mods regardent le contenant.
     */
    public static int fluidCells(Level level, List<ItemStack> grid) {
        List<ItemStack> cells = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            cells.add(i < grid.size() ? grid.get(i).copy() : ItemStack.EMPTY);
        }
        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, cells);
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> recipe = GridCraft.find(level, positioned.input(), null);
        if (recipe.isEmpty()) {
            return 0;
        }
        NonNullList<ItemStack> remaining = recipe.get().value().getRemainingItems(positioned.input());
        int mask = 0;
        for (int i = 0; i < 9; i++) {
            int index = GridCraft.remainderIndex(positioned, i);
            if (isFilled(cells.get(i)) && index >= 0 && index < remaining.size()) {
                ItemStack rest = remaining.get(index);
                if (rest.getCount() == 1 && rest.is(Items.BUCKET)) {
                    mask |= 1 << i;
                }
            }
        }
        return mask;
    }
}
