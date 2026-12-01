package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.client.screen.ReactorPanelLayout;
import java.util.List;
import org.junit.jupiter.api.Test;

/** La mise en page du panneau des extensions de l'ecran du reacteur : a droite de l'ecran, les extensions empilees. */
class ReactorScreenLayoutTest {
    private static final int LEFT = 100, TOP = 50, IMAGE_WIDTH = 176;
    private static final int X = LEFT + IMAGE_WIDTH + ReactorPanelLayout.GAP + ReactorPanelLayout.PAD;

    @Test
    void twoExtensionsAreStackedRightOfTheScreen() {
        List<int[]> placed = ReactorPanelLayout.place(List.of(new int[] {60, 40}, new int[] {60, 30}), LEFT, TOP, IMAGE_WIDTH);
        assertEquals(2, placed.size());
        assertArrayEquals(new int[] {X, TOP + ReactorPanelLayout.PAD}, placed.get(0));
        assertArrayEquals(new int[] {X, TOP + ReactorPanelLayout.PAD + 40 + ReactorPanelLayout.GAP}, placed.get(1));
    }

    @Test
    void panelWrapsTheWidestExtension() {
        int[] panel = ReactorPanelLayout.panel(List.of(new int[] {60, 40}, new int[] {80, 30}), LEFT, TOP, IMAGE_WIDTH);
        int pad = ReactorPanelLayout.PAD;
        assertArrayEquals(new int[] {LEFT + IMAGE_WIDTH + ReactorPanelLayout.GAP, TOP, 80 + 2 * pad, 40 + 30 + ReactorPanelLayout.GAP + 2 * pad},
                panel);
    }

    @Test
    void noVisibleExtensionDrawsNothing() {
        assertTrue(ReactorPanelLayout.place(List.of(), LEFT, TOP, IMAGE_WIDTH).isEmpty());
        assertNull(ReactorPanelLayout.panel(List.of(), LEFT, TOP, IMAGE_WIDTH));
    }
}
