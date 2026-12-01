package fr.piko.tool;

import fr.piko.api.PikoRegistries;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** Les lignes d'impregnation de l'infobulle d'un outil ou d'une piece d'armure stellaire, par les registres. */
public final class InfusionTooltips {
    private InfusionTooltips() {}

    /**
     * Une ligne par impregnation (une inconnue en gris, avec son espace de noms), puis une par combinaison active. Devore
     * ({@link Devouring}), l'objet le dit d'abord, et toutes ces lignes passent en gris fonce barre : elles ne jouent plus.
     */
    public static void append(Infusions infusions, List<Component> tooltip, boolean devoured) {
        if (devoured && infusions.size() > 0) {
            tooltip.add(Component.translatable("tooltip.piko.devoured").withStyle(ChatFormatting.DARK_PURPLE));
        }
        for (ResourceLocation id : infusions.ids()) {
            InfusionType type = PikoRegistries.INFUSIONS.get(id);
            if (type == null) {
                tooltip.add(styled(Component.literal(" • ").append(Component.translatable("tooltip.piko.infusion.unknown", id.getNamespace()))
                        .withStyle(ChatFormatting.GRAY), devoured));
            } else {
                tooltip.add(styled(Component.literal(" • ").append(Component.translatable(InfusionType.translationKey(id)))
                        .withStyle(style -> style.withColor(type.color())), devoured));
            }
        }
        for (Holder<InfusionCombo> combo : infusions.activeCombos()) {
            tooltip.add(styled(Component.literal(" ★ ").append(Component.translatable(InfusionCombo.translationKey(combo.unwrapKey().orElseThrow().location())))
                    .withStyle(ChatFormatting.GOLD), devoured));
        }
    }

    /** Une ligne devoree : gris fonce barre, a la place de sa couleur. */
    private static MutableComponent styled(MutableComponent line, boolean devoured) {
        return devoured ? line.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH) : line;
    }
}
