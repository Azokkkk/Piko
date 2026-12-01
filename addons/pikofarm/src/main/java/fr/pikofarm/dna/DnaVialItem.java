package fr.pikofarm.dna;

import fr.pikofarm.logic.AnalysisMath;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** La fiole d'ADN : une signature, une fiole par case ; il n'y a pas de fiole vide. */
public final class DnaVialItem extends Item {
    public DnaVialItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack of(Dna dna) {
        ItemStack stack = new ItemStack(FarmItems.DNA_VIAL.get());
        stack.set(FarmComponents.DNA.get(), dna);
        return stack;
    }

    public static Optional<Dna> dna(ItemStack stack) {
        return stack.is(FarmItems.DNA_VIAL.get()) ? Optional.ofNullable(stack.get(FarmComponents.DNA.get())) : Optional.empty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        dna(stack).ifPresent(dna -> {
            lines.add(info(dna).withStyle(ChatFormatting.GRAY));
            // les drapeaux du sequenceur
            if (dna.stabilised()) {
                lines.add(Component.translatable("item.pikofarm.dna_vial.stabilised").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (dna.optimised()) {
                lines.add(Component.translatable("item.pikofarm.dna_vial.optimised").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            // l'ADN d'alliage de la chambre de fusion
            if (dna.fused()) {
                lines.add(Component.translatable("item.pikofarm.dna_vial.fused").withStyle(ChatFormatting.AQUA));
            }
            if (ResourceCatalog.get().definition(dna.resource()).isEmpty()) {
                lines.add(Component.translatable("item.pikofarm.dna_vial.unknown").withStyle(ChatFormatting.RED));
            }
        });
    }

    /** « Fer · qualite 62 % (basique) ». */
    public static net.minecraft.network.chat.MutableComponent info(Dna dna) {
        return Component.translatable("item.pikofarm.dna_vial.info", DnaKind.resourceName(dna.resource()), dna.quality(),
                Component.translatable("quality.pikofarm." + AnalysisMath.qualityClass(dna.quality())));
    }
}
