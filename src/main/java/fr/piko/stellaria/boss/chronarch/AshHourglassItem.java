package fr.piko.stellaria.boss.chronarch;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Le sablier de cendre : la parade contre le Chronarque (la stase ne dure qu'une seconde), qui marche depuis l'inventaire (voir ParryItems). */
public class AshHourglassItem extends Item {
    public AshHourglassItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.ash_hourglass").withStyle(ChatFormatting.GRAY));
    }
}
