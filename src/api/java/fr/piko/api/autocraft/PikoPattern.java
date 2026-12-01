package fr.piko.api.autocraft;

import java.util.List;

/**
 * Un motif d'addon, porte par un objet {@link PatternItem} : ce qu'une machine recoit et ce qu'elle rend. Piko le lit comme un motif de
 * traitement : le fournisseur de motifs pousse les entrees dans la machine qu'il sert et attend les sorties, la premiere etant la sortie
 * principale. Il garde les limites d'un motif de traitement : 1 a 9 entrees, 1 a 3 sorties, 64 piles d'un objet, 64 000 mB d'un
 * liquide ou d'un produit chimique. Un motif hors de ces limites n'est pas lu.
 */
public interface PikoPattern {
    /** Son type, enregistre dans {@code piko:pattern_type} : un motif d'un type absent du registre n'est pas lu. */
    PatternType type();

    List<PatternStack> inputs();

    List<PatternStack> outputs();
}
