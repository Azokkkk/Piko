package fr.piko.storage;

import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.registry.PikoDataComponents;
import fr.piko.api.text.Grouping;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Disque chimique : les produits de Mekanism (hydrogene, oxygene, acide sulfurique...), plusieurs par disque, jusqu'a {@code capacity} mB. Il
 * existe meme sans Mekanism, pour un registre identique chez tous : il ne fait alors rien (infobulle « Demande Mekanism »), et il est cache de JEI
 * et du menu creatif. Les produits radioactifs n'y entrent jamais.
 */
public class ChemicalDiskItem extends Item {
    private final long capacity;

    public ChemicalDiskItem(long capacity, Properties properties) {
        super(properties.stacksTo(1).component(PikoDataComponents.DISK_SUMMARY.get(), DiskSummary.EMPTY));
        this.capacity = capacity;
    }

    /** Contenance en mB. */
    public long capacity() {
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
        return 0xB86BFF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DiskSummary summary = DiskStore.summary(stack);
        if (!MekanismCompat.isLoaded()) {
            tooltip.add(Component.translatable("tooltip.piko.chemical_disk.needs_mekanism").withStyle(ChatFormatting.RED));
            if (summary.total() <= 0) {
                return; // un disque rempli dit quand meme ce qu'il garde : rien n'est perdu
            }
        }
        tooltip.add(Component.translatable("tooltip.piko.chemical_disk", Grouping.grouped(summary.total()), Grouping.grouped(capacity), summary.types())
                .withStyle(ChatFormatting.GRAY));
    }
}
