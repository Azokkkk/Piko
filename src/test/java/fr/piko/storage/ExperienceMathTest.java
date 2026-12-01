package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ExperienceMathTest {
    @Test
    void levelsCostWhatMinecraftAsks() {
        assertEquals(7, ExperienceMath.neededForNext(0));
        assertEquals(37, ExperienceMath.neededForNext(15));
        assertEquals(112, ExperienceMath.neededForNext(30));
        assertEquals(121, ExperienceMath.neededForNext(31));
    }

    @Test
    void totalsFollowTheThreeFormulas() {
        assertEquals(0, ExperienceMath.pointsForLevel(0));
        assertEquals(7, ExperienceMath.pointsForLevel(1));
        assertEquals(315, ExperienceMath.pointsForLevel(15));
        assertEquals(352, ExperienceMath.pointsForLevel(16));
        assertEquals(1_395, ExperienceMath.pointsForLevel(30));
        assertEquals(1_507, ExperienceMath.pointsForLevel(31));
        // chaque niveau coute exactement ce que demande le suivant
        for (int level = 0; level < 200; level++) {
            assertEquals(ExperienceMath.pointsForLevel(level) + ExperienceMath.neededForNext(level), ExperienceMath.pointsForLevel(level + 1),
                    "niveau " + level);
        }
    }

    @Test
    void levelForIsTheInverse() {
        assertEquals(0, ExperienceMath.levelFor(0));
        assertEquals(0, ExperienceMath.levelFor(6));
        assertEquals(1, ExperienceMath.levelFor(7));
        assertEquals(30, ExperienceMath.levelFor(1_506));
        assertEquals(31, ExperienceMath.levelFor(1_507));
        assertEquals(21_863, ExperienceMath.levelFor(Long.MAX_VALUE));
        for (int level = 0; level < 300; level++) {
            assertEquals(level, ExperienceMath.levelFor(ExperienceMath.pointsForLevel(level)));
        }
    }

    @Test
    void playerPointsCountTheProgress() {
        assertEquals(10, ExperienceMath.points(1, 1f / 3));
        assertEquals(352, ExperienceMath.points(16, 0f));
    }
}
