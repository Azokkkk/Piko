package fr.piko.storage;

import fr.piko.api.text.Grouping;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Disque d'energie : garde des FE, en {@code long}. L'acces d'energie y range ce qu'il recoit et en nourrit la machine de sa face de sortie ;
 * l'ordinateur central et les coeurs de fabrication s'y servent sans cable ({@link CounterDisks}).
 */
public class EnergyDiskItem extends CounterDiskItem {
    public EnergyDiskItem(long capacity, Properties properties) {
        super(capacity, properties);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFFD43B;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.energy_disk", Grouping.grouped(amount(stack)), Grouping.grouped(capacity()))
                .withStyle(ChatFormatting.YELLOW));
    }
}
