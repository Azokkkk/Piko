package fr.piko.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** La rangee d'onglets au-dessus du panneau d'un ecran : leur place et le clic qui les touche. */
class TabStripTest {
    @Test
    void tabsSitAboveThePanel() {
        TabStrip strip = new TabStrip(3, 176);
        assertEquals(-17, strip.tabY());
        assertEquals(4, strip.tabX(0));
        assertEquals(60, strip.tabX(2));
    }

    @Test
    void aClickFindsItsTab() {
        TabStrip strip = new TabStrip(3, 176);
        assertEquals(0, strip.hit(5, -10));
        assertEquals(1, strip.hit(33, -10));
        assertEquals(-1, strip.hit(31, -10));
        assertEquals(-1, strip.hit(5, 10));
        assertEquals(0, strip.hit(5, -19));
        assertEquals(-1, strip.hit(5, -20));
        assertEquals(-1, strip.hit(100, -10));
    }

    @Test
    void noTabNoHit() {
        assertEquals(-1, new TabStrip(0, 176).hit(5, -10));
    }

    @Test
    void tooManyTabsAreRefused() {
        new TabStrip(6, 176);
        assertThrows(IllegalArgumentException.class, () -> new TabStrip(7, 176));
        assertThrows(IllegalArgumentException.class, () -> new TabStrip(-1, 176));
    }
}
