package fr.piko.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Carte de fabrication : posee dans un exportateur, elle lui fait lancer la fabrication de l'objet (ou du liquide) de son filtre quand le reseau
 * n'en a plus, une pile a la fois (voir {@link fr.piko.storage.ExporterBlockEntity}). Idee reprise de la Crafting Card d'AE2, reecrite.
 */
public class CraftingCardItem extends Item {
    public CraftingCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.piko.crafting_card.desc").withStyle(ChatFormatting.GRAY));
    }
}
