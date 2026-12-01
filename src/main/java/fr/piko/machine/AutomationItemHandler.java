package fr.piko.machine;

import java.util.function.IntPredicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Vue de l'inventaire pour les entonnoirs et tuyaux : on n'insere qu'en entree, on ne retire qu'en sortie. */
public class AutomationItemHandler implements IItemHandler {
    private final IItemHandler inner;
    private final IntPredicate canInsert;
    private final IntPredicate canExtract;

    public AutomationItemHandler(IItemHandler inner, IntPredicate canInsert, IntPredicate canExtract) {
        this.inner = inner;
        this.canInsert = canInsert;
        this.canExtract = canExtract;
    }

    @Override
    public int getSlots() {
        return inner.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inner.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return canInsert.test(slot) ? inner.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return canExtract.test(slot) ? inner.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return inner.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return canInsert.test(slot) && inner.isItemValid(slot, stack);
    }
}
