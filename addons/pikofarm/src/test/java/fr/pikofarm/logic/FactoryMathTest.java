package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FactoryMathTest {
    @Test
    void rateIsTwelvePerOrderPerMinute() {
        assertEquals(100, FactoryMath.intervalTicks(true), "x4 : un objet toutes les 5 secondes par consigne");
        assertEquals(400, FactoryMath.intervalTicks(false), "sans le x4 : toutes les 20 secondes");
        assertEquals(12, FactoryMath.itemsPerMinute(1, true), "12 par minute et par consigne");
        assertEquals(192, FactoryMath.itemsPerMinute(16, true), "16 consignes : 192 par minute (R73, spec 6.2)");
        assertEquals(0, FactoryMath.itemsPerMinute(0, true), "aucune consigne active");
    }

    @Test
    void energyGrowsWithOrders() {
        assertEquals(0, FactoryMath.energyPerTick(0), "a l'arret, rien");
        assertEquals(105_000, FactoryMath.energyPerTick(1), "100 000 + 5 000 par consigne active");
        assertEquals(180_000, FactoryMath.energyPerTick(16), "les 16 consignes");
        assertEquals(2_000_000, FactoryMath.CAPACITY, "la reserve");
    }

    @Test
    void targetsStayBetweenZeroAndAMillion() {
        assertEquals(64, FactoryMath.adjust(0, 64), "+64");
        assertEquals(0, FactoryMath.adjust(10, -1000), "jamais sous 0");
        assertEquals(1_000_000, FactoryMath.adjust(999_990, 1000), "jamais au-dela d'un million");
        assertEquals(1, FactoryMath.step(false, false), "clic : 1");
        assertEquals(64, FactoryMath.step(true, false), "maj : 64");
        assertEquals(1000, FactoryMath.step(false, true), "ctrl : 1 000");
        assertEquals(1000, FactoryMath.step(true, true), "ctrl l'emporte");
    }
}
