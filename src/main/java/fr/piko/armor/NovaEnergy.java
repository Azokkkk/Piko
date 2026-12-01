package fr.piko.armor;

import fr.piko.registry.PikoDataComponents;
import net.minecraft.world.item.ItemStack;

/** Energie stockee dans une piece d'armure Nova (composant piko:energy). */
public final class NovaEnergy {
    public static final int CAPACITY = 1_000_000;
    public static final int MAX_RECEIVE = 20_000;

    private NovaEnergy() {}

    public static int get(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0);
    }

    public static boolean tryDrain(ItemStack stack, int amount) {
        if (amount <= 0) {
            return true;
        }
        int stored = get(stack);
        if (stored < amount) {
            return false;
        }
        stack.set(PikoDataComponents.ENERGY.get(), stored - amount);
        return true;
    }

    public static void add(ItemStack stack, int amount) {
        stack.set(PikoDataComponents.ENERGY.get(), Math.min(CAPACITY, get(stack) + amount));
    }
}
