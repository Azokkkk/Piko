package fr.piko.storage;

import fr.piko.storage.craft.ClusterPart;

/** Un bloc qui fait partie d'une grappe de calcul : le coeur, les memoires, les coprocesseurs et l'ecran de fabrication. */
public interface CraftingClusterPart {
    ClusterPart clusterPart();
}
