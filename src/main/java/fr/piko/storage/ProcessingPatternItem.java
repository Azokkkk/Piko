package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.CraftingMemory;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Motif de traitement : se pose dans un fournisseur de motifs ; l'infobulle liste les entrees puis les sorties. */
public class ProcessingPatternItem extends Item {
    public ProcessingPatternItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ProcessingPattern pattern = stack.get(PikoDataComponents.PROCESSING_PATTERN.get());
        if (pattern == null) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.piko.pattern.inputs").withStyle(ChatFormatting.AQUA));
        addLines(tooltip, pattern.inputEntries());
        tooltip.add(Component.translatable("tooltip.piko.pattern.outputs").withStyle(ChatFormatting.AQUA));
        addLines(tooltip, pattern.outputEntries());
    }

    // une ligne par entree : quantite (nombre ou mB) puis nom
    private static void addLines(List<Component> tooltip, List<CraftingMemory.Contents.Entry> entries) {
        for (CraftingMemory.Contents.Entry entry : entries) {
            tooltip.add(Component.literal("  ").append(entry.key().amountText(entry.amount())).append(" × ")
                    .append(entry.key().name()).withStyle(ChatFormatting.GRAY));
        }
    }
}
