package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SynthesisMathTest {
    @Test
    void ironBaseCycle() {
        assertEquals(632, SynthesisMath.ticks(95, 1.0));
        assertEquals(66, SynthesisMath.energyPerTick(95, 50, 1.0));
    }

    @Test
    void ironBaseRateMatchesTarget() {
        double perMinute = 20.0 * 60 / SynthesisMath.ticks(95, 1.0);
        assertTrue(perMinute >= 1.5 && perMinute <= 2.5, "fer par minute : " + perMinute);
    }

    @Test
    void ultimateRateMatchesTarget() {
        // le synthetiseur ultime 7 traitements, 3 modules de vitesse
        double perMinute = 20.0 * 60 * 7 / SynthesisMath.ticks(95, Math.pow(1.5, 3));
        assertTrue(perMinute >= 30 && perMinute <= 50, "fer par minute : " + perMinute);
    }

    @Test
    void energyFloorsAtOne() {
        assertEquals(1, SynthesisMath.energyPerTick(100, 100, 0.0001));
        assertEquals(1, SynthesisMath.ticks(100, 100000));
    }

    @Test
    void stabilityDrivesTimeAndEnergy() {
        assertEquals(600, SynthesisMath.ticks(100, 1.0));
        assertEquals(40, SynthesisMath.energyPerTick(100, 100, 1.0));
        assertEquals(80, SynthesisMath.energyPerTick(100, 0, 1.0));
        assertEquals(160, SynthesisMath.energyPerTick(50, 100, 1.0));
    }

    @Test
    void perfectGivesBonusEveryFourCycles() {
        assertEquals(4, SynthesisMath.bonusEvery(95));
        assertEquals(4, SynthesisMath.bonusEvery(100));
        assertEquals(0, SynthesisMath.bonusEvery(94));
    }

    @Test
    void bonusesAdd() {
        // un ADN parfait (tous les 4) et un module de rendement (tous les 8) : 2 + 1 sur 8 cycles
        assertEquals(3, SynthesisMath.bonus(0, 8, 4, SynthesisMath.YIELD_BONUS_EVERY));
    }

    @Test
    void bonusCountsAcrossCalls() {
        assertEquals(1, SynthesisMath.bonus(3, 2, 4));
        assertEquals(0, SynthesisMath.bonus(4, 2, 4));
    }

    @Test
    void zeroPeriodGivesNothing() {
        assertEquals(0, SynthesisMath.bonus(0, 100, 0));
        assertEquals(0, SynthesisMath.bonus(0, 100));
        assertEquals(2, SynthesisMath.YIELD_ENERGY_FACTOR);
    }
}
