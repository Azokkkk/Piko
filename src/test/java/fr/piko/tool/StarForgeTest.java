package fr.piko.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Forge d'etoiles : une fois et demie ce que rend l'Autofonte (et non plus le double, qui battait les machines). */
class StarForgeTest {
    @Test
    void evenCountGivesOneAndAHalf() {
        assertEquals(3, InfusionEffects.starForge(2, false));
        assertEquals(6, InfusionEffects.starForge(4, true));
    }

    @Test
    void oddCountKeepsTheHalfIngotOnlyWhenRoundedUp() {
        assertEquals(1, InfusionEffects.starForge(1, false));
        assertEquals(2, InfusionEffects.starForge(1, true));
        assertEquals(4, InfusionEffects.starForge(3, false));
        assertEquals(5, InfusionEffects.starForge(3, true));
    }
}
