package fr.piko.energy;

import fr.piko.registry.PikoDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Les objets a energie tenus en main : le jeu compare l'ancienne et la nouvelle pile pour relancer l'animation de la main et remettre a zero
 * le minage en cours. Une recharge (chargeur sans fil, batterie portable) ne change que l'energie : elle ne doit faire ni l'un ni l'autre.
 */
public final class EnergyItems {
    private EnergyItems() {}

    /** Vrai si les deux piles sont le meme objet et ne different que par leur energie (et leur usure, que le jeu ignore deja). */
    public static boolean onlyEnergyChanged(ItemStack from, ItemStack to) {
        if (from.getItem() != to.getItem()) {
            return false;
        }
        ItemStack a = from.copy();
        ItemStack b = to.copy();
        a.remove(PikoDataComponents.ENERGY.get());
        b.remove(PikoDataComponents.ENERGY.get());
        a.remove(DataComponents.DAMAGE);
        b.remove(DataComponents.DAMAGE);
        return ItemStack.isSameItemSameComponents(a, b);
    }
}
