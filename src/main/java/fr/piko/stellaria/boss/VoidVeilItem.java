package fr.piko.stellaria.boss;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Le voile du neant : la parade contre l'Etoile mourante, qui marche depuis l'inventaire (voir {@link ParryItems}). */
public class VoidVeilItem extends Item {
    public VoidVeilItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.void_veil").withStyle(ChatFormatting.GRAY));
    }
}
