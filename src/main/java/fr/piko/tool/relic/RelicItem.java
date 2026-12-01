package fr.piko.tool.relic;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** L'objet d'une relique. Il ne sert qu'a l'autel d'impregnation : la relique passe alors dans le composant de l'epee. */
public class RelicItem extends Item {
    private final Relic relic;

    public RelicItem(Relic relic, Properties properties) {
        super(properties);
        this.relic = relic;
    }

    public Relic relic() {
        return relic;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.relic_item").withStyle(ChatFormatting.GRAY));
    }
}
