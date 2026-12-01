package fr.piko.machine;

import java.util.function.BiPredicate;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Inventaire interne d'une machine : validation par slot, limite par slot, notification de changement. */
public class MachineItemHandler extends ItemStackHandler implements fr.piko.api.menu.SlotChangeListener {
    private final BiPredicate<Integer, ItemStack> validator;
    private final IntUnaryOperator slotLimits;
    private final IntConsumer onChanged;

    public MachineItemHandler(int size, BiPredicate<Integer, ItemStack> validator, IntUnaryOperator slotLimits, IntConsumer onChanged) {
        super(size);
        this.validator = validator;
        this.slotLimits = slotLimits;
        this.onChanged = onChanged;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return validator.test(slot, stack);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slotLimits.applyAsInt(slot);
    }

    @Override
    protected void onContentsChanged(int slot) {
        onChanged.accept(slot);
    }

    /**
     * Les sauvegardes d'avant l'ajout d'emplacements (ameliorations d'ejection et de capacite) ont moins de slots :
     * on garde la taille actuelle et on recopie ce qui a ete sauve.
     */
    @Override
    public void deserializeNBT(net.minecraft.core.HolderLookup.Provider provider, net.minecraft.nbt.CompoundTag nbt) {
        int size = getSlots();
        super.deserializeNBT(provider, nbt);
        if (getSlots() != size) {
            net.minecraft.core.NonNullList<ItemStack> kept = net.minecraft.core.NonNullList.withSize(size, ItemStack.EMPTY);
            for (int i = 0; i < Math.min(size, stacks.size()); i++) {
                kept.set(i, stacks.get(i));
            }
            stacks = kept;
        }
    }

    /** Toutes les piles, dans l'ordre des cases (lecture seule). */
    public java.util.List<ItemStack> stacks() {
        return java.util.Collections.unmodifiableList(stacks);
    }

    /** Remplace le contenu par {@code loaded}, case par case, a la taille actuelle (sans notification : c'est un chargement). */
    public void load(java.util.List<ItemStack> loaded) {
        for (int i = 0; i < stacks.size(); i++) {
            stacks.set(i, i < loaded.size() ? loaded.get(i) : ItemStack.EMPTY);
        }
    }

    /** Signale une modification faite directement sur la pile du slot (Maj-clic, fusion de piles...). */
    public void notifyChanged(int slot) {
        onContentsChanged(slot);
    }

    /** Une case du menu a modifie sa pile en place : la meme chose que {@link #notifyChanged}. */
    @Override
    public void slotChanged(int slot) {
        notifyChanged(slot);
    }

    /** Ajoute dans un slot de sortie (sans passer par la validation, que les sorties refusent). */
    public void addToOutput(int slot, ItemStack stack) {
        ItemStack current = getStackInSlot(slot);
        if (current.isEmpty()) {
            setStackInSlot(slot, stack.copy());
        } else {
            current.grow(stack.getCount());
            onContentsChanged(slot);
        }
    }

    /** Vrai si {@code stack} rentre entierement dans le slot de sortie. */
    public boolean fitsInOutput(int slot, ItemStack stack) {
        ItemStack current = getStackInSlot(slot);
        return current.isEmpty()
                || (ItemStack.isSameItemSameComponents(current, stack) && current.getCount() + stack.getCount() <= current.getMaxStackSize());
    }
}
