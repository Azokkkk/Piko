package fr.piko.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** La valeur lissee d'un ecran : elle rattrape sa cible a chaque tick et s'interpole entre deux ticks. */
class SmoothValueTest {
    @Test
    void approachesTheTargetByItsRate() {
        SmoothValue value = new SmoothValue(0.5f, false);
        value.jump(0);
        value.tick(10);
        value.tick(10);
        assertEquals(7.5f, value.get(1), 1e-6);
        assertEquals(5f, value.get(0), 1e-6);
    }

    @Test
    void interpolatesBetweenTicks() {
        SmoothValue value = new SmoothValue(0.5f, false);
        value.jump(0);
        value.tick(10);
        assertEquals(2.5f, value.get(0.5f), 1e-6);
        assertEquals(5f, value.get(3), 1e-6);
    }

    @Test
    void aDropSnapsWhenAsked() {
        SmoothValue snapping = new SmoothValue(0.5f, true);
        snapping.jump(10);
        snapping.tick(0);
        assertEquals(0f, snapping.get(1), 1e-6);
        assertEquals(0f, snapping.get(0), 1e-6);
        SmoothValue gliding = new SmoothValue(0.5f, false);
        gliding.jump(10);
        gliding.tick(0);
        assertEquals(5f, gliding.get(1), 1e-6);
    }

    @Test
    void closeEnoughSnaps() {
        SmoothValue value = new SmoothValue(0.5f, false);
        value.jump(1);
        value.tick(1.0005f);
        assertEquals(1.0005f, value.get(1), 0);
    }

    @Test
    void aBadRateIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new SmoothValue(0, false));
        assertThrows(IllegalArgumentException.class, () -> new SmoothValue(1.5f, false));
    }

    @Test
    void theFirstTickJumps() {
        SmoothValue value = new SmoothValue(0.5f, false);
        value.tick(10);
        assertEquals(10f, value.get(0), 1e-6);
        assertEquals(10f, value.get(1), 1e-6);
        value.tick(20);
        assertEquals(15f, value.get(1), 1e-6);
    }
}
