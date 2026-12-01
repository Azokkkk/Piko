package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Disque qui ne garde qu'un compte : les points d'un disque d'experience, les FE d'un disque d'energie. Le compte vit dans les donnees du monde
 * comme le contenu des autres disques ({@link DiskStore}) ; l'objet en porte le total ({@link DiskSummary}) pour son infobulle et sa jauge.
 */
public abstract class CounterDiskItem extends Item {
    private final long capacity;

    protected CounterDiskItem(long capacity, Properties properties) {
        super(properties.stacksTo(1).component(PikoDataComponents.DISK_SUMMARY.get(), DiskSummary.EMPTY));
        this.capacity = capacity;
    }

    public long capacity() {
        return capacity;
    }

    /** Le compte du disque, des deux cotes. */
    public static long amount(ItemStack stack) {
        return DiskStore.summary(stack).total();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return amount(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * amount(stack) / capacity);
    }
}
