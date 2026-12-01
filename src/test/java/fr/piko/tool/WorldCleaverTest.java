package fr.piko.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Coupe-Monde : +25 % des degats de l'epee, en plus de Tranchant (decision du 23 novembre 2026). */
class WorldCleaverTest {
    @Test
    void addsAQuarterOfTheSwordDamage() {
        // epee en abyssium : 50 affiches, poing compris (suggestion n° 14)
        assertEquals(12.5f, InfusionEffects.worldCleaverBonus(50f), 1e-6);
        // epee en aurorium : 1 (poing) + 3 + 7 = 11
        assertEquals(2.75f, InfusionEffects.worldCleaverBonus(11f), 1e-6);
        // epee en stellarite : 1 + 3 + 2,5 = 6,5
        assertEquals(1.625f, InfusionEffects.worldCleaverBonus(6.5f), 1e-6);
        assertEquals(0f, InfusionEffects.worldCleaverBonus(-1f), 1e-6, "jamais negatif");
    }
}
