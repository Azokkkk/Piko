package fr.piko.storage;

import fr.piko.api.text.Grouping;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Disque d'experience : garde des points d'XP, rendus et repris depuis le terminal. Il recoit l'XP des fours que le reseau vide (importeur,
 * fournisseur de motifs : {@link FurnaceExperience}) et les liquides d'experience, a {@value ExperienceMath#MB_PER_POINT} mB le point.
 */
public class ExperienceDiskItem extends CounterDiskItem {
    public ExperienceDiskItem(long capacity, Properties properties) {
        super(capacity, properties);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x7FFF3B;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        long points = amount(stack);
        tooltip.add(Component.translatable("tooltip.piko.experience_disk", Grouping.grouped(points), Grouping.grouped(capacity()))
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.piko.experience_disk.level", ExperienceMath.levelFor(points)).withStyle(ChatFormatting.GRAY));
    }
}
