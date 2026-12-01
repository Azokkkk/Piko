package fr.piko.api.energy;

import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * Un palier de panneau solaire, dans le registre {@code piko:solar_tier} : sa reserve en FE et sa production par tick en plein soleil (la
 * moitie sous la pluie, rien la nuit ni sans ciel). La production est relue a chaque tick : elle peut venir d'une configuration. Les paliers de
 * Piko sont sous les cles de {@link PikoEnergyTiers}.
 *
 * @param capacity   la reserve en FE, strictement positive
 * @param generation la production en FE par tick en plein soleil ; une valeur negative compte pour 0
 */
public record SolarTier(int capacity, IntSupplier generation) {
    public SolarTier {
        if (capacity <= 0) {
            throw new IllegalArgumentException("la reserve d'un panneau solaire est strictement positive : " + capacity);
        }
        Objects.requireNonNull(generation, "generation");
    }

    /** La production en plein soleil, en FE par tick (0 au moins). */
    public int rate() {
        return Math.max(0, generation.getAsInt());
    }
}
