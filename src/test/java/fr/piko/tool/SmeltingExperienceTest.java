package fr.piko.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** L'XP de l'Autofonte s'arrondit comme au four : la partie entiere, plus 1 avec la probabilite de la partie decimale. */
class SmeltingExperienceTest {
    @Test
    void wholeExperienceIsGivenAsIs() {
        assertEquals(1, InfusionEffects.smeltingExperience(1.0f, 0.99f));
        assertEquals(0, InfusionEffects.smeltingExperience(0f, 0f));
    }

    @Test
    void fractionIsRolled() {
        // 9 fers bruts : 6,3 points, donc 6, ou 7 trois fois sur dix
        assertEquals(7, InfusionEffects.smeltingExperience(9 * 0.7f, 0.29f));
        assertEquals(6, InfusionEffects.smeltingExperience(9 * 0.7f, 0.31f));
        // un sable : 0,1 point, rien neuf fois sur dix
        assertEquals(1, InfusionEffects.smeltingExperience(0.1f, 0.05f));
        assertEquals(0, InfusionEffects.smeltingExperience(0.1f, 0.5f));
    }

    @Test
    void sevenTimesOutOfTenNineIronGiveSix() {
        int seven = 0;
        for (int i = 0; i < 1000; i++) {
            seven += InfusionEffects.smeltingExperience(9 * 0.7f, (i + 0.5f) / 1000f) == 7 ? 1 : 0;
        }
        assertEquals(300, seven, 1);
    }
}
