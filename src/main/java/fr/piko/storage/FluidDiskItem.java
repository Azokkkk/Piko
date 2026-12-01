package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import fr.piko.api.text.Grouping;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;

/** Disque de liquides : se range dans un lecteur comme un disque d'objets, et garde liquides et gaz du reseau. */
public class FluidDiskItem extends Item {
    private final int capacity;

    public FluidDiskItem(int capacity, Properties properties) {
        super(properties.stacksTo(1).component(PikoDataComponents.FLUID_DISK_SUMMARY.get(), DiskSummary.Fluids.EMPTY));
        this.capacity = capacity;
    }

    /** Contenance en mB. */
    public int capacity() {
        return capacity;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return DiskStore.fluidSummary(stack).total() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * DiskStore.fluidSummary(stack).total() / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.55f, 0.8f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DiskSummary.Fluids summary = DiskStore.fluidSummary(stack);
        // l'infobulle d'un objet est ecrite ici, pas par un ecran : les milliers suivent la regle neutre des textes du serveur
        tooltip.add(Component.translatable("tooltip.piko.fluid_disk", Grouping.grouped(summary.total()), Grouping.grouped(capacity),
                summary.types()).withStyle(ChatFormatting.GRAY));
        for (FluidStack fluid : summary.preview()) {
            tooltip.add(Component.literal(" · ").append(fluid.getHoverName()).append(" " + Grouping.grouped(fluid.getAmount()) + "\u00a0mB")
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (summary.types() > summary.preview().size()) {
            tooltip.add(Component.translatable("tooltip.piko.fluid_disk_more", summary.types() - summary.preview().size())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
