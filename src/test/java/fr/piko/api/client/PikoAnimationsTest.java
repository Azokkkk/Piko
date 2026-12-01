package fr.piko.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Les calculs des animations d'ecran : pulsation, adoucissement, melange de couleurs, remplissage au bord doux. */
class PikoAnimationsTest {
    @Test
    void pulseStartsDarkAndPeaksHalfway() {
        assertEquals(0f, PikoAnimations.pulse(0, 0, 20), 1e-6);
        assertEquals(1f, PikoAnimations.pulse(10, 0, 20), 1e-6);
        assertEquals(0f, PikoAnimations.pulse(20, 0, 20), 1e-6);
        assertEquals(PikoAnimations.pulse(5, 0.5f, 20), PikoAnimations.pulse(25, 0.5f, 20), 1e-6);
    }

    @Test
    void easeIsClampedAndSmooth() {
        assertEquals(0f, PikoAnimations.ease(-1), 1e-6);
        assertEquals(0.5f, PikoAnimations.ease(0.5f), 1e-6);
        assertEquals(1f, PikoAnimations.ease(2), 1e-6);
    }

    @Test
    void lerpColorMixesEveryChannel() {
        assertEquals(0xFF808080, PikoAnimations.lerpColor(0xFF000000, 0xFFFFFFFF, 0.5f));
        assertEquals(0x00123456, PikoAnimations.lerpColor(0x00123456, 0xFFFFFFFF, 0));
        assertEquals(0xFFFFFFFF, PikoAnimations.lerpColor(0x00123456, 0xFFFFFFFF, 1));
    }

    @Test
    void fillSplitsWholeAndEdge() {
        assertEquals(new PikoAnimations.Fill(26, 0), PikoAnimations.fill(0.5f, 52));
        PikoAnimations.Fill partial = PikoAnimations.fill(0.51f, 52);
        assertEquals(26, partial.whole());
        assertEquals(0.52f, partial.edge(), 1e-4);
        assertEquals(new PikoAnimations.Fill(52, 0), PikoAnimations.fill(2, 52));
        assertEquals(new PikoAnimations.Fill(0, 0), PikoAnimations.fill(-1, 52));
    }
}
