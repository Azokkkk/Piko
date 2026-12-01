package fr.piko.machine;

import fr.piko.api.machine.ProcessingLogic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProcessingLogicTest {
    @Test
    void noEnergyNoProgress() {
        ProcessingLogic logic = new ProcessingLogic();
        ProcessingLogic.TickResult result = logic.tick(10, 20, 100, true);
        assertEquals(0, result.energyUsed());
        assertFalse(result.completed());
        assertEquals(0, logic.getProgress());
    }

    @Test
    void completesOnLastTick() {
        ProcessingLogic logic = new ProcessingLogic();
        for (int i = 1; i < 100; i++) {
            ProcessingLogic.TickResult r = logic.tick(1000, 20, 100, true);
            assertEquals(20, r.energyUsed());
            assertFalse(r.completed(), "tick " + i);
        }
        assertTrue(logic.tick(1000, 20, 100, true).completed());
        assertEquals(0, logic.getProgress());
    }

    @Test
    void cannotProcessResetsProgress() {
        ProcessingLogic logic = new ProcessingLogic();
        logic.tick(1000, 20, 100, true);
        logic.tick(1000, 20, 100, true);
        assertEquals(2, logic.getProgress());
        logic.tick(1000, 20, 100, false);
        assertEquals(0, logic.getProgress());
    }
}
