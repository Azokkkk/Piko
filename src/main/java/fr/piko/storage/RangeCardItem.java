package fr.piko.storage;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Carte de portee d'un terminal sans fil : {@link WirelessReach#CARD_DIMENSION} (toute la dimension de l'ordinateur central) ou
 * {@link WirelessReach#CARD_ALL} (toutes les dimensions). Elle se pose a l'etabli, avec le terminal ({@link fr.piko.recipe.WirelessCardRecipe}).
 */
public class RangeCardItem extends Item {
    private final int card;

    public RangeCardItem(int card, Properties properties) {
        super(properties);
        this.card = card;
    }

    /** Le palier de la carte, tel que le garde le terminal ({@link fr.piko.registry.PikoDataComponents#WIRELESS_RANGE_CARD}). */
    public int card() {
        return card;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int cost = card == WirelessReach.CARD_ALL ? WirelessReach.COST_OTHER_DIMENSION : WirelessReach.COST_CARD;
        tooltip.add(Component.translatable("tooltip.piko.range_card." + card, cost).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.piko.range_card.install").withStyle(ChatFormatting.DARK_GRAY));
    }
}
