package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Le module redstone : marche, arret ou impulsion. */
class RedstoneModeTest {
    @Test
    void redstoneModesBehave() {
        assertTrue(RedstoneMode.RUN.allows(true, false));
        assertFalse(RedstoneMode.RUN.allows(false, false));
        assertFalse(RedstoneMode.STOP.allows(true, false));
        assertTrue(RedstoneMode.STOP.allows(false, false));
        assertTrue(RedstoneMode.PULSE.allows(false, true));
        assertFalse(RedstoneMode.PULSE.allows(true, false));
    }

    @Test
    void modesCycleAndHaveNames() {
        assertEquals(RedstoneMode.STOP, RedstoneMode.RUN.next());
        assertEquals(RedstoneMode.PULSE, RedstoneMode.STOP.next());
        assertEquals(RedstoneMode.RUN, RedstoneMode.PULSE.next());
        assertEquals("pulse", RedstoneMode.PULSE.getSerializedName());
    }
}
