package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Disque de donnees : stocke jusqu'a {@code capacity} objets, de types aussi varies qu'on veut. */
public class StorageDiskItem extends Item {
    private final int capacity;

    public StorageDiskItem(int capacity, Properties properties) {
        super(properties.stacksTo(1).component(PikoDataComponents.DISK_SUMMARY.get(), DiskSummary.EMPTY));
        this.capacity = capacity;
    }

    public int capacity() {
        return capacity;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return DiskStore.summary(stack).total() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * DiskStore.summary(stack).total() / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFF4FD8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DiskSummary summary = DiskStore.summary(stack);
        tooltip.add(Component.translatable("tooltip.piko.disk_items", summary.total(), capacity).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.piko.disk_types", summary.types()).withStyle(ChatFormatting.GRAY));
    }
}
