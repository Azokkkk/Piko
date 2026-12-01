package fr.piko.stellaria.boss.devourer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** L'ancre d'eternite : la parade contre le Devoreur d'etoiles (l'attraction est deux fois moins forte), qui marche depuis l'inventaire (voir ParryItems). */
public class EternityAnchorItem extends Item {
    public EternityAnchorItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.eternity_anchor").withStyle(ChatFormatting.GRAY));
    }
}
