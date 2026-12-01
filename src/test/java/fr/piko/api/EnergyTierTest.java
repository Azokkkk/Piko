package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.piko.api.energy.BatteryTier;
import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.SolarTier;
import fr.piko.api.pipe.PipeTier;
import org.junit.jupiter.api.Test;

/** Les paliers d'energie et de tuyaux : des nombres strictement positifs et finis. */
class EnergyTierTest {
    @Test
    void cableRateIsPositive() {
        assertThrows(IllegalArgumentException.class, () -> new CableTier(0));
        assertThrows(IllegalArgumentException.class, () -> new CableTier(-1));
        assertEquals(1_000, new CableTier(1_000).rate());
    }

    @Test
    void batteryRateIsCapacityOver500() {
        assertEquals(8_000, BatteryTier.of(4_000_000).rate());
        assertEquals(512_000, BatteryTier.of(256_000_000).rate());
        assertThrows(IllegalArgumentException.class, () -> new BatteryTier(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new BatteryTier(10, 0));
        // une capacite sous 500 donnerait un debit nul : refusee
        assertThrows(IllegalArgumentException.class, () -> BatteryTier.of(499));
    }

    @Test
    void solarGenerationNeverGoesNegative() {
        assertEquals(0, new SolarTier(10, () -> -5).rate());
        assertEquals(7, new SolarTier(10, () -> 7).rate());
        assertThrows(IllegalArgumentException.class, () -> new SolarTier(0, () -> 1));
    }

    @Test
    void pipeNumbersArePositiveAndFinite() {
        PipeTier copper = new PipeTier(1, 2 / 20f, 250, 1_000);
        assertEquals(250, copper.fluidRate());
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(0, 0.1f, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(1, 0f, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(1, Float.NaN, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(1, Float.POSITIVE_INFINITY, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(1, 0.1f, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new PipeTier(1, 0.1f, 1, 0));
    }
}
