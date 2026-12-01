package fr.piko.storage;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Amplificateur de portee : clic droit sur un point d'acces sans fil pour l'y mettre ({@link WirelessAccessPointBlock}). */
public class RangeAmplifierItem extends Item {
    public RangeAmplifierItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.range_amplifier", WirelessAccessPointBlockEntity.AMPLIFIER_RANGE,
                WirelessAccessPointBlockEntity.MAX_AMPLIFIERS, WirelessAccessPointBlockEntity.AMPLIFIER_ENERGY_PER_TICK).withStyle(ChatFormatting.GRAY));
    }
}
