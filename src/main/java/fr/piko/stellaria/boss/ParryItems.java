package fr.piko.stellaria.boss;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Les objets de parade : ils agissent depuis n'importe quelle case de l'inventaire (rangees, armure, main secondaire). */
public final class ParryItems {
    private ParryItems() {}

    /** Vrai si le joueur porte l'objet dans une case quelconque de son inventaire. */
    public static boolean has(Player player, ItemLike item) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(item.asItem())) {
                return true;
            }
        }
        return false;
    }
}
