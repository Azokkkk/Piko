package fr.piko.api.autocraft;

import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * Pose sur l'{@code Item} d'un objet motif d'addon : le fournisseur de motifs, le terminal d'acces et l'autocraft le lisent comme un motif
 * de traitement. L'addon garde le motif dans l'objet, par ses propres composants.
 */
public interface PatternItem {
    /** Le motif que porte cette pile, ou {@code null} si elle n'en porte pas (un motif vierge). Appele souvent, cote serveur et client. */
    @Nullable
    PikoPattern pattern(ItemStack stack);
}
