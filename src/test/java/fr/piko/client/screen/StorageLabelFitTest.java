package fr.piko.client.screen;

import static fr.piko.client.screen.StorageLabelFit.BESIDE_INVENTORY;
import static fr.piko.client.screen.StorageLabelFit.NUMBERS_ONLY;
import static fr.piko.client.screen.StorageLabelFit.WHOLE_LINE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** La ligne du stockage du terminal : jamais d'echelle non entiere, elle perd d'abord « Inventaire », puis son prefixe. */
class StorageLabelFitTest {
    // la ligne du terminal fait 172 px (de 8 a 180), « Inventaire » 50 px, avec 4 px d'espace entre les deux
    private static final int LINE = 172;
    private static final int INVENTORY = 50;
    private static final int GAP = 4;

    @Test
    void aShortLabelStaysBesideTheInventoryLabel() {
        assertEquals(BESIDE_INVENTORY, StorageLabelFit.of(100, LINE, INVENTORY, GAP));
    }

    @Test
    void theLabelThatFillsExactlyTheRoomBesideTheInventoryStillFits() {
        assertEquals(BESIDE_INVENTORY, StorageLabelFit.of(LINE - INVENTORY - GAP, LINE, INVENTORY, GAP));
        assertEquals(WHOLE_LINE, StorageLabelFit.of(LINE - INVENTORY - GAP + 1, LINE, INVENTORY, GAP));
    }

    @Test
    void aLabelTooLongBesideTheInventoryTakesTheWholeLineAtScaleOne() {
        assertEquals(WHOLE_LINE, StorageLabelFit.of(140, LINE, INVENTORY, GAP));
        assertEquals(WHOLE_LINE, StorageLabelFit.of(LINE, LINE, INVENTORY, GAP));
    }

    @Test
    void aLabelTooLongForTheWholeLineLosesItsPrefix() {
        assertEquals(NUMBERS_ONLY, StorageLabelFit.of(LINE + 1, LINE, INVENTORY, GAP));
    }
}
