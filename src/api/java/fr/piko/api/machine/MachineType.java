package fr.piko.api.machine;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;

/**
 * Un type de machine de traitement, range dans le registre {@code piko:machine_type}.
 *
 * @param inputs     nombre d'entrees par traitement, de 1 a 3
 * @param recipeKind le genre de recette travaille ; vide pour la cuisson vanilla (four electrique)
 * @param baseEnergy energie par tick au palier de base, sans carte, au moins 1
 * @param baseTicks  duree d'une operation au palier de base, sans carte, au moins 1
 * @param tiers      ce que donnent les paliers
 * @param family     la famille de machines, qui donne les couleurs de l'ecran
 */
public record MachineType(int inputs, Optional<ResourceKey<MachineRecipeKind>> recipeKind, int baseEnergy, int baseTicks, TierMode tiers,
        ResourceKey<MachineFamily> family) {
    public MachineType {
        if (inputs < 1 || inputs > 3) {
            throw new IllegalArgumentException("une machine a de 1 a 3 entrees : " + inputs);
        }
        if (baseEnergy < 1 || baseTicks < 1) {
            throw new IllegalArgumentException("energie et duree d'au moins 1 : " + baseEnergy + ", " + baseTicks);
        }
        Objects.requireNonNull(recipeKind, "recipeKind");
        Objects.requireNonNull(tiers, "tiers");
        Objects.requireNonNull(family, "family");
    }
}
