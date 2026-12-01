package fr.piko.api.storage;

import net.minecraft.world.item.ItemStack;

/** Cle de comparaison d'objets du reseau : l'objet et ses composants, sans la quantite (la pile est ramenee a une unite). */
public record StackKey(ItemStack stack) {
    public StackKey {
        stack = stack.copyWithCount(1);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StackKey key && ItemStack.isSameItemSameComponents(stack, key.stack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(stack);
    }
}
