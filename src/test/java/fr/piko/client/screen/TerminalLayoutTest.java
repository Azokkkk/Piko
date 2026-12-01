package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.PikoClientConfig;
import org.junit.jupiter.api.Test;

/** La taille de la grille d'un terminal : le choix du joueur, borne par l'ecran, sans jamais couvrir JEI. */
class TerminalLayoutTest {
    // le terminal ordinaire : 6 lignes, 222 px de haut ; le terminal de fabrication : 4 lignes, 242 px
    private static final int ROWS = 6;
    private static final int HEIGHT = 222;
    private static final int CRAFTING_ROWS = 4;
    private static final int CRAFTING_HEIGHT = 242;

    @Test
    void theDefaultSizeIsTheOldTerminal() {
        assertEquals(new TerminalLayout(6, 9), TerminalLayout.of(6, 9, 640, 360, ROWS, HEIGHT));
        assertEquals(188, TerminalLayout.width(9));
    }

    @Test
    void aSmallScreenKeepsTheOldTerminal() {
        // 1280 x 720 a l'echelle 3 : 426 x 240 ; le terminal de fabrication (242 px) n'y tenait deja pas, il ne perd pas de ligne
        assertEquals(new TerminalLayout(4, 9), TerminalLayout.of(PikoClientConfig.FILL, PikoClientConfig.FILL, 426, 240, CRAFTING_ROWS, CRAFTING_HEIGHT));
        assertEquals(new TerminalLayout(6, 9), TerminalLayout.of(12, 15, 426, 240, ROWS, HEIGHT));
    }

    @Test
    void fullScreenFillsTheHeightBetweenMargins() {
        // 1920 x 1080 a l'echelle 2 : 960 x 540 ; 540 - 2 x 8 de marge - 114 px hors grille = 410 px, soit 22 lignes
        assertEquals(22, TerminalLayout.of(PikoClientConfig.FILL, 9, 960, 540, ROWS, HEIGHT).rows());
        assertEquals(22, TerminalLayout.of(40, 9, 960, 540, ROWS, HEIGHT).rows());
        assertEquals(2, TerminalLayout.of(1, 9, 960, 540, ROWS, HEIGHT).rows());
    }

    @Test
    void theJobRowCostsTheGridARowOnATightScreen() {
        // la ligne des taches du terminal de fabrication : 20 px de plus (262 px), comptes dans le cadre
        int withRow = CRAFTING_HEIGHT + 20;
        // 960 x 540 : 540 - 16 - 170 = 354 px, 19 lignes ; avec la ligne, 334 px, 18 lignes
        assertEquals(19, TerminalLayout.maxRows(540, CRAFTING_ROWS, CRAFTING_HEIGHT));
        assertEquals(18, TerminalLayout.maxRows(540, CRAFTING_ROWS, withRow));
        // plein ecran, le terminal garde sa marge : 190 px de cadre + 18 lignes = 514 px, sous les 540 - 2 x 8
        int rows = TerminalLayout.of(PikoClientConfig.FILL, 9, 960, 540, CRAFTING_ROWS, withRow).rows();
        assertEquals(true, withRow - CRAFTING_ROWS * TerminalLayout.CELL + rows * TerminalLayout.CELL <= 540 - 2 * TerminalLayout.MARGIN);
        // jamais sous la taille d'origine : un petit ecran garde ses 4 lignes
        assertEquals(new TerminalLayout(4, 9), TerminalLayout.of(PikoClientConfig.FILL, PikoClientConfig.FILL, 426, 240, CRAFTING_ROWS, withRow));
        assertEquals(4, TerminalLayout.of(4, 9, 960, 540, CRAFTING_ROWS, withRow).rows());
    }

    @Test
    void columnsLeaveRoomForJeiOnBothSides() {
        // 960 px : 120 px gardes de chaque cote, 26 px de cadre, il reste 694 px, soit 38 colonnes
        assertEquals(38, TerminalLayout.maxColumns(960));
        assertEquals(20, TerminalLayout.maxColumns(640));
        int columns = TerminalLayout.of(9, PikoClientConfig.FILL, 640, 360, ROWS, HEIGHT).columns();
        int left = (640 - TerminalLayout.width(columns)) / 2;
        assertEquals(true, left >= TerminalLayout.SIDE_RESERVE);
        assertEquals(9, TerminalLayout.of(9, 4, 640, 360, ROWS, HEIGHT).columns());
    }

    @Test
    void buttonsCycleThroughEverySizeThenFullScreen() {
        // de 2 a 11 lignes, puis plein ecran (12 ici), puis retour a 2 ; jamais un clic sans effet
        assertEquals(7, TerminalLayout.step(6, 2, 12, false, true));
        assertEquals(PikoClientConfig.FILL, TerminalLayout.step(11, 2, 12, false, true));
        assertEquals(2, TerminalLayout.step(PikoClientConfig.FILL, 2, 12, false, true));
        assertEquals(11, TerminalLayout.step(PikoClientConfig.FILL, 2, 12, true, true));
        assertEquals(PikoClientConfig.FILL, TerminalLayout.step(2, 2, 12, true, true));
        // une valeur choisie sur un plus grand ecran vaut le maximum d'ici
        assertEquals(2, TerminalLayout.step(30, 2, 12, false, true));
    }

    @Test
    void theWheelStopsAtBothEnds() {
        assertEquals(PikoClientConfig.FILL, TerminalLayout.step(PikoClientConfig.FILL, 2, 12, false, false));
        assertEquals(2, TerminalLayout.step(2, 2, 12, true, false));
        // sans place pour grandir, la seule taille est le maximum
        assertEquals(PikoClientConfig.FILL, TerminalLayout.step(9, 9, 9, false, true));
    }
}
