package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ModuleEffectsTest {
    private static final double EPS = 1e-9;

    @Test
    void noModuleChangesNothing() {
        ModuleEffects none = ModuleEffects.NONE;
        assertEquals(1, none.speedFactor(), EPS);
        assertEquals(1, none.energyFactor(), EPS);
        assertEquals(1, none.capacityFactor(), EPS);
        assertEquals(0, none.precision());
    }

    @Test
    void speedCostsEnergy() {
        ModuleEffects two = new ModuleEffects(2, 0, 0, 0, true);
        assertEquals(2.25, two.speedFactor(), EPS);
        assertEquals(2.56, two.energyFactor(), EPS);
    }

    @Test
    void halfEfficiencyIsHalfTheGain() {
        assertEquals(0.85 * 0.85, new ModuleEffects(0, 2, 0, 0, true).energyFactor(), EPS);
        assertEquals(0.925 * 0.925, new ModuleEffects(0, 2, 0, 0, false).energyFactor(), EPS);
    }

    @Test
    void condenserHalfIsTwoAndAHalf() {
        assertEquals(4, new ModuleEffects(0, 0, 1, 0, true).capacityFactor(), EPS);
        assertEquals(2.5, new ModuleEffects(0, 0, 1, 0, false).capacityFactor(), EPS);
    }

    @Test
    void modulesAreCapped() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleEffects(4, 0, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> new ModuleEffects(0, 4, 0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> new ModuleEffects(0, 0, 2, 0, true));
        assertThrows(IllegalArgumentException.class, () -> new ModuleEffects(0, 0, 0, 2, true));
        assertThrows(IllegalArgumentException.class, () -> new ModuleEffects(-1, 0, 0, 0, true));
    }

    @Test
    void capKeepsTheFirstModules() {
        assertEquals(new ModuleEffects(3, 3, 1, 1, false), ModuleEffects.capped(5, 9, 2, 3, false));
    }

    /** Les modules ont leurs plafonds : pression 2, stabilite 2, redstone 1. */
    @Test
    void newModulesAreCapped() {
        assertEquals(2, ModuleEffects.MAX_PRESSURE);
        assertEquals(2, ModuleEffects.MAX_STABILITY);
        assertEquals(1, ModuleEffects.MAX_REDSTONE);
    }

    @Test
    void lotThreeModulesAreCapped() {
        assertEquals(1, ModuleEffects.MAX_QUANTUM);
        assertEquals(1, ModuleEffects.MAX_YIELD);
    }
}
