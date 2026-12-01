package fr.pikofarm.research;

import fr.pikofarm.registry.FarmComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Le disque de recherche : ce que le reseau a appris, garde dans son composant, il suit le disque d'un ordinateur a l'autre. */
public final class ResearchDiskItem extends Item {
    public ResearchDiskItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ResearchState state(ItemStack stack) {
        ResearchState state = stack.get(FarmComponents.RESEARCH.get());
        return state == null ? ResearchState.NONE : state;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ResearchState state = state(stack);
        lines.add(Component.translatable("item.pikofarm.research_disk.nodes", state.nodes().size()).withStyle(ChatFormatting.GRAY));
        for (ResearchNode node : ResearchTree.nodes()) {
            if (state.nodes().contains(node.id())) {
                lines.add(Component.literal(" · ").append(Component.translatable(node.titleKey())).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        lines.add(Component.translatable("item.pikofarm.research_disk.discovered", state.discovered().size()).withStyle(ChatFormatting.GRAY));
    }
}
