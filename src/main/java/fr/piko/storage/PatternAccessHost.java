package fr.piko.storage;

import net.neoforged.neoforge.items.IItemHandler;

/**
 * Un porteur de motifs que le terminal d'acces aux motifs voit a distance : le processeur de fabrication et le fournisseur de motifs. Le
 * terminal ne touche ses cases que par {@link #accessSlots()} : le filtre de chaque case et sa limite d'un motif s'appliquent donc a
 * distance comme dans l'ecran du porteur.
 */
public interface PatternAccessHost {
    /** Les cases de motifs du porteur. */
    IItemHandler accessSlots();

    /** Vrai si le terminal d'acces montre ce porteur par defaut (filtre « Visibles ») ; vrai pour un bloc d'avant ce reglage. */
    boolean accessVisible();

    void setAccessVisible(boolean visible);

    /** Le groupe sous lequel le terminal d'acces range ce porteur. */
    PatternAccessGroup accessGroup();
}
