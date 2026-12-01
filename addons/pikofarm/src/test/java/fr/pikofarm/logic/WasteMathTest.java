package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Le risque de dechet d'une operation de synthese (R35, cahier des charges 5.4). */
class WasteMathTest {
    private static final double EPS = 1e-9;

    @Test
    void ironWasteIsFivePercent() {
        assertEquals(0.05, WasteMath.risk(50, 95, 0), EPS);
    }

    @Test
    void diamondWasteIsThirtyPercent() {
        assertEquals(0.30, WasteMath.risk(50, 70, 0), EPS);
    }

    @Test
    void wasteCapsAtHalf() {
        assertEquals(0.5, WasteMath.risk(0, 1, 0), EPS);
    }

    @Test
    void perfectStableDnaNeverFails() {
        assertEquals(0, WasteMath.risk(100, 50, 0), EPS);
        assertEquals(0, WasteMath.risk(40, 100, 0), EPS);
    }

    @Test
    void twoStabilityModulesCutWaste() {
        assertEquals(0.30 * 0.6, WasteMath.risk(50, 70, 1), EPS);
        assertEquals(0.108, WasteMath.risk(50, 70, 2), EPS);
        // au-dela du plafond, le module de trop ne compte pas
        assertEquals(0.108, WasteMath.risk(50, 70, 5), EPS);
    }

    @Test
    void unstableBelowForty() {
        assertTrue(WasteMath.unstable(39));
        assertFalse(WasteMath.unstable(40));
    }
}
