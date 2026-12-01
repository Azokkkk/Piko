package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class AnalysisMathTest {
    @Test
    void qualityRollStaysInRange() {
        RandomSource rnd = RandomSource.create(42);
        int min = 100, max = 0, preciseMin = 100, preciseMax = 0;
        for (int i = 0; i < 10_000; i++) {
            int q = AnalysisMath.roll(rnd, 0, false);
            min = Math.min(min, q);
            max = Math.max(max, q);
            int p = AnalysisMath.roll(rnd, 1, false);
            preciseMin = Math.min(preciseMin, p);
            preciseMax = Math.max(preciseMax, p);
            assertTrue(AnalysisMath.roll(rnd, 1, true) <= 80, "un alliage analyse ne depasse pas 80");
        }
        assertEquals(40, min);
        assertEquals(65, max);
        assertEquals(45, preciseMin);
        assertEquals(70, preciseMax);
    }

    @Test
    void countFollowsRank() {
        assertEquals(8, AnalysisMath.count(1));
        assertEquals(4, AnalysisMath.count(2));
        assertEquals(1, AnalysisMath.count(3));
        assertEquals(0, AnalysisMath.count(4));
    }

    @Test
    void analysedAlloyLosesTwenty() {
        assertEquals(70, AnalysisMath.stability(90, true));
        assertEquals(90, AnalysisMath.stability(90, false));
        assertEquals(1, AnalysisMath.stability(15, true));
    }

    @Test
    void qualityClasses() {
        assertEquals("basic", AnalysisMath.qualityClass(69));
        assertEquals("advanced", AnalysisMath.qualityClass(70));
        assertEquals("advanced", AnalysisMath.qualityClass(94));
        assertEquals("perfect", AnalysisMath.qualityClass(95));
    }

    /** Les plages du spectrometre par palier (5.4) ; la precision ajoute 5, l'ultime avec precision ne depasse pas 95. */
    @Test
    void tierRangesFollowSpec() {
        RandomSource rnd = RandomSource.create(7);
        int[][] expected = {{40, 65}, {50, 75}, {60, 85}, {70, 90}};
        for (fr.piko.api.machine.MachineTier tier : fr.piko.api.machine.MachineTier.values()) {
            int[] range = AnalysisMath.range(tier);
            org.junit.jupiter.api.Assertions.assertArrayEquals(expected[tier.ordinal()], range, tier.getSerializedName());
            int min = 100, max = 0;
            for (int i = 0; i < 10_000; i++) {
                int q = AnalysisMath.roll(rnd, tier, 0, false, 0);
                min = Math.min(min, q);
                max = Math.max(max, q);
            }
            assertEquals(range[0], min, tier + " min");
            assertEquals(range[1], max, tier + " max");
        }
        int top = 0;
        for (int i = 0; i < 10_000; i++) {
            top = Math.max(top, AnalysisMath.roll(rnd, fr.piko.api.machine.MachineTier.ULTIMATE, 1, false, 0));
        }
        assertEquals(95, top);
    }

    /** Un rayon de Productive Bees donne +10, jamais plus de 100 ; un alliage reste plafonne a 80. */
    @Test
    void combBonusCapsAtHundred() {
        RandomSource rnd = RandomSource.create(9);
        for (int i = 0; i < 2_000; i++) {
            int q = AnalysisMath.roll(rnd, fr.piko.api.machine.MachineTier.ULTIMATE, 1, false, 10);
            assertTrue(q >= 85 && q <= 100, "rayon a l'ultime : " + q);
            assertTrue(AnalysisMath.roll(rnd, fr.piko.api.machine.MachineTier.ULTIMATE, 1, true, 10) <= 80);
        }
    }
}
