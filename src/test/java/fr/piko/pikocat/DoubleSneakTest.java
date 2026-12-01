package fr.piko.pikocat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Le double accroupissement qui fait descendre le chat de l'epaule. */
class DoubleSneakTest {
    /** Un appui : accroupi au tick donne, releve au tick suivant. Renvoie ce que dit le detecteur au moment de l'appui. */
    private static boolean press(DoubleSneak sneak, long tick) {
        boolean fired = sneak.update(true, tick);
        sneak.update(false, tick + 1);
        return fired;
    }

    @Test
    void twoPressesFiveTicksApartFire() {
        DoubleSneak sneak = new DoubleSneak();
        assertFalse(press(sneak, 100));
        assertTrue(press(sneak, 105));
    }

    @Test
    void twoPressesFifteenTicksApartDoNot() {
        DoubleSneak sneak = new DoubleSneak();
        assertFalse(press(sneak, 100));
        assertFalse(press(sneak, 115));
    }

    @Test
    void stayingCrouchedIsNotAPress() {
        DoubleSneak sneak = new DoubleSneak();
        for (long tick = 100; tick < 130; tick++) {
            assertFalse(sneak.update(true, tick), "tick " + tick);
        }
    }

    @Test
    void threeQuickPressesFireOnce() {
        DoubleSneak sneak = new DoubleSneak();
        assertFalse(press(sneak, 100));
        assertTrue(press(sneak, 103));
        assertFalse(press(sneak, 106));
    }
}
