package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AddonDiskMathTest {
    @Test
    void insertStopsAtCapacity() {
        assertEquals(10, AddonDiskMath.accepted(90, 100, 30));
        assertEquals(30, AddonDiskMath.accepted(0, 100, 30));
        assertEquals(0, AddonDiskMath.accepted(100, 100, 1));
        assertEquals(0, AddonDiskMath.accepted(120, 100, 1));
    }

    @Test
    void zeroOrNegativeCapacityAcceptsNothing() {
        assertEquals(0, AddonDiskMath.accepted(0, 0, 5));
        assertEquals(0, AddonDiskMath.accepted(0, -10, 5));
        assertEquals(0, AddonDiskMath.accepted(0, 100, 0));
        assertEquals(0, AddonDiskMath.accepted(0, 100, -5));
    }

    @Test
    void nearLongMaxDoesNotOverflow() {
        assertEquals(1, AddonDiskMath.accepted(Long.MAX_VALUE - 1, Long.MAX_VALUE, Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, AddonDiskMath.accepted(0, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test
    void takenIsBoundedByStock() {
        assertEquals(5, AddonDiskMath.taken(5, 10));
        assertEquals(3, AddonDiskMath.taken(5, 3));
        assertEquals(0, AddonDiskMath.taken(0, 3));
        assertEquals(0, AddonDiskMath.taken(5, -1));
    }
}
