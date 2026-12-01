package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.piko.api.reactor.ReactorFuel;
import fr.piko.reactor.ReactorMath;
import org.junit.jupiter.api.Test;

class ReactorFuelTest {
    private static final ReactorFuel CELL = new ReactorFuel(() -> null, 1, 1, 1);
    private static final ReactorFuel DEUTERIUM = new ReactorFuel(() -> null, 1.5, 1.5, 2);

    @Test
    void refusesZeroOrNegativeMultiplier() {
        assertThrows(IllegalArgumentException.class, () -> new ReactorFuel(() -> null, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ReactorFuel(() -> null, 1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ReactorFuel(() -> null, 1, 1, Double.NaN));
    }

    @Test
    void productionMatchesTheOldFormula() {
        int base = 100_000;
        for (int n = 1; n <= 7; n++) {
            long old = (long) base * n * n;
            assertEquals(old, ReactorMath.production(base, n, CELL), "chambre " + n);
            assertEquals(old * 3 / 2, ReactorMath.production(base, n, DEUTERIUM), "chambre " + n + " au deuterium");
            int ticks = Math.round(600 * 4f / (n + 3));
            assertEquals(ticks, ReactorMath.cellTicks(n, CELL), "duree, chambre " + n);
            assertEquals(ticks * 2, ReactorMath.cellTicks(n, DEUTERIUM), "duree au deuterium, chambre " + n);
            assertEquals(ThermalSteam.old(n, false), ReactorMath.steam(40 * n * n, CELL));
            assertEquals(ThermalSteam.old(n, true), ReactorMath.steam(40 * n * n, DEUTERIUM));
        }
        // une base impaire : l'ancien x3/2 arrondissait vers le bas
        assertEquals(7L * 3 / 2, ReactorMath.production(7, 1, DEUTERIUM));
    }

    /** L'ancienne vapeur : 40 x n² mB/t, x3/2 au deuterium. */
    private static final class ThermalSteam {
        static int old(int n, boolean deuterium) {
            int perTick = 40 * n * n;
            return deuterium ? perTick * 3 / 2 : perTick;
        }
    }
}
