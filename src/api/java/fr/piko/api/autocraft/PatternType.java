package fr.piko.api.autocraft;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Un type de motif d'addon, entree du registre {@code piko:pattern_type} : le motif de synthese de PikoFarmAddon, par exemple. Les motifs
 * d'etabli et de traitement de Piko n'y sont pas. Un motif d'addon se joue comme un motif de traitement ({@link PikoPattern}).
 */
public class PatternType {
    /** Le nom du type : la cle {@code pattern_type.<espace>.<chemin>}, a fournir en francais et en anglais. */
    public static Component name(ResourceLocation id) {
        return Component.translatable("pattern_type." + id.getNamespace() + "." + id.getPath());
    }
}
