package fr.piko.stellaria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.client.stellaria.boss.StarDevourerGeometry;
import fr.piko.stellaria.boss.devourer.DevourerLastPhase;
import fr.piko.stellaria.boss.devourer.DevourerMemories;
import fr.piko.stellaria.boss.devourer.DevourerMoves;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import org.junit.jupiter.api.Test;

/**
 * Le serveur et les animations du Devoreur d'etoiles tiennent le meme temps : chaque duree d'une phase du serveur (en ticks, 50 ms) est
 * celle de son animation (les durees {@code *_MS} de StarDevourer, cote commun, que le script du modele verifie contre les
 * JSON, et que StarDevourerGeometry relit), et il y a une couleur de lumiere par souvenir.
 */
class StarDevourerTimingTest {
    private static final long TICK_MS = 50;

    @Test
    void theAwakeningLastsTheEmergeAnimation() {
        assertEquals(StarDevourer.EMERGE_MS, StarDevourer.AWAKEN_TICKS * TICK_MS);
    }

    @Test
    void theDevourWarningLastsOneSecondWithinItsAnimation() {
        assertEquals(1000, DevourerMoves.DEVOUR_WARNING * TICK_MS);
        assertTrue(DevourerMoves.DEVOUR_WARNING * TICK_MS < StarDevourer.DEVOUR_MS);
    }

    @Test
    void theSingularityWarningAndCrushLastItsAnimation() {
        assertEquals(StarDevourer.SINGULARITY_MS,
                (DevourerLastPhase.SINGULARITY_WARNING + DevourerLastPhase.SINGULARITY_TICKS) * TICK_MS);
    }

    @Test
    void theExhaustionLastsItsAnimation() {
        assertEquals(StarDevourer.EXHAUST_MS, DevourerLastPhase.SINGULARITY_EXHAUST * TICK_MS);
    }

    @Test
    void theDeathLastsItsAnimation() {
        assertEquals(StarDevourerGeometry.DEATH_TICKS, StarDevourer.DEATH_TICKS);
    }

    @Test
    void eachMemoryHasItsLightColor() {
        assertEquals(4, StarDevourerGeometry.MEMORY_COLORS.length);
        assertEquals(DevourerMemories.Memory.values().length, StarDevourerGeometry.MEMORY_COLORS.length);
    }
}
