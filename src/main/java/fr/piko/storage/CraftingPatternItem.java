package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Motif encode : se pose dans un processeur de fabrication ; l'infobulle montre le resultat et les ingredients. */
public class CraftingPatternItem extends Item {
    public CraftingPatternItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CraftingPattern pattern = stack.get(PikoDataComponents.CRAFTING_PATTERN.get());
        if (pattern == null) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.piko.pattern.result", pattern.result().getCount(), pattern.result().getHoverName())
                .withStyle(ChatFormatting.AQUA));
        pattern.ingredients().forEach((key, count) -> tooltip.add(Component.literal("  " + count + " × ")
                .append(key.stack().getHoverName()).withStyle(ChatFormatting.GRAY)));
        if (pattern.substitutes()) {
            tooltip.add(Component.translatable("tooltip.piko.pattern.substitutes").withStyle(ChatFormatting.YELLOW));
        }
        if (pattern.fluidCells() != 0) {
            tooltip.add(Component.translatable("tooltip.piko.pattern.fluids").withStyle(ChatFormatting.AQUA));
        }
    }
}
