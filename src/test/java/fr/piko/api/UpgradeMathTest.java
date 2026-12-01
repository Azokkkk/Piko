package fr.piko.api;

import fr.piko.api.machine.UpgradeMath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UpgradeMathTest {
    @Test
    void noUpgradeIsNeutral() {
        assertEquals(1.0, UpgradeMath.speedMultiplier(0));
        assertEquals(1.0, UpgradeMath.energyMultiplier(0, 0));
        assertEquals(200, UpgradeMath.ticks(200, 0));
        assertEquals(20, UpgradeMath.energyPerTick(20, 0, 0));
    }

    @Test
    void speedUpgradesShortenAndCostMore() {
        assertEquals(3.5, UpgradeMath.speedMultiplier(4));
        assertEquals(57, UpgradeMath.ticks(200, 4));
        assertEquals(70, UpgradeMath.energyPerTick(20, 4, 0));
    }

    @Test
    void speedCurveReachesTenWithEightUpgrades() {
        double[] expected = {1.0, 1.5, 2.0, 2.75, 3.5, 4.5, 5.75, 7.5, 10.0};
        for (int upgrades = 0; upgrades <= 8; upgrades++) {
            assertEquals(expected[upgrades], UpgradeMath.speedMultiplier(upgrades), 1e-9, upgrades + " ameliorations");
        }
        // le four electrique (100 ticks, 20 FE/t) : 10 ticks a 200 FE/t avec 8 ameliorations
        assertEquals(10, UpgradeMath.ticks(100, 8));
        assertEquals(200, UpgradeMath.energyPerTick(20, 8, 0));
    }

    @Test
    void speedCurveNeverLosesAgainstTheOldOne() {
        for (int upgrades = 0; upgrades <= 8; upgrades++) {
            assertTrue(UpgradeMath.speedMultiplier(upgrades) >= 1.0 + 0.5 * upgrades, upgrades + " ameliorations");
        }
    }

    @Test
    void energyPerOperationDoesNotGrowWithSpeed() {
        // ticks x FE/t reste celui de base, a l'arrondi des ticks pres (2 000 FE pour le four electrique, a 3 %)
        for (int upgrades = 0; upgrades <= 8; upgrades++) {
            long perOperation = (long) UpgradeMath.ticks(100, upgrades) * UpgradeMath.energyPerTick(20, upgrades, 0);
            assertTrue(Math.abs(perOperation - 2_000) <= 60, upgrades + " ameliorations : " + perOperation + " FE");
        }
    }

    @Test
    void efficiencyReducesEnergyAndIsCapped() {
        assertEquals(0.85, UpgradeMath.energyMultiplier(0, 1), 1e-9);
        assertEquals(Math.pow(0.85, 8), UpgradeMath.energyMultiplier(0, 100), 1e-9);
        assertEquals(1, UpgradeMath.energyPerTick(1, 0, 8));
    }

    @Test
    void countsAreClampedToEight() {
        assertEquals(UpgradeMath.speedMultiplier(8), UpgradeMath.speedMultiplier(64));
    }
}
