package fr.piko.machine;

import fr.piko.api.machine.MachineTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Les paliers d'une machine : 1, 3, 5 puis 7 traitements, un kit fait monter d'un seul palier. */
class MachineTierTest {
    @Test
    void eachTierAddsTwoProcesses() {
        assertEquals(1, MachineTier.BASE.processes());
        assertEquals(3, MachineTier.ADVANCED.processes());
        assertEquals(5, MachineTier.ELITE.processes());
        assertEquals(7, MachineTier.ULTIMATE.processes());
        assertEquals(7, MachineTier.MAX_PROCESSES);
    }

    @Test
    void aKitGoesUpOneTierAtATime() {
        assertEquals(MachineTier.ADVANCED, MachineTier.BASE.next());
        assertEquals(MachineTier.ELITE, MachineTier.ADVANCED.next());
        assertEquals(MachineTier.ULTIMATE, MachineTier.ELITE.next());
        assertNull(MachineTier.ULTIMATE.next());
    }

    @Test
    void theBlockStateNamesAreStable() {
        // ecrits dans les sauvegardes (etat de bloc) et dans l'objet d'une machine cassee : ne jamais les renommer
        assertEquals("base", MachineTier.BASE.getSerializedName());
        assertEquals("advanced", MachineTier.ADVANCED.getSerializedName());
        assertEquals("elite", MachineTier.ELITE.getSerializedName());
        assertEquals("ultimate", MachineTier.ULTIMATE.getSerializedName());
        assertEquals("tier", MachineTier.PROPERTY.getName());
    }

    @Test
    void theEnergyReserveAndInputGrowWithTheProcesses() {
        // 20 000 FE et 1 000 FE/t par traitement : sept traitements a x10 (1 400 FE/t pour le four) ne manquent pas d'entree
        assertEquals(20_000, MachineTier.BASE.scale(20_000));
        assertEquals(140_000, MachineTier.ULTIMATE.scale(20_000));
        assertEquals(7_000, MachineTier.ULTIMATE.scale(1_000));
    }
}
