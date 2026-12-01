package fr.piko.client.screen;

import fr.piko.PikoClientConfig;

/**
 * La taille de la grille d'un terminal : les lignes et colonnes choisies par le joueur, ramenees a ce que l'ecran permet. Comme le
 * {@code TerminalStyle} d'AE2, la hauteur s'arrete a une marge du haut et du bas de l'ecran ; la largeur laisse de chaque cote la place de
 * JEI (sa liste a droite, ses marque-pages a gauche) et du panneau d'experience et d'energie. Jamais moins que la taille d'origine du
 * terminal : un petit ecran garde le terminal d'avant le reglage. La decision seule, sans ecran (le test JUnit la tient).
 *
 * @param rows    lignes affichees
 * @param columns colonnes affichees
 */
record TerminalLayout(int rows, int columns) {
    static final int CELL = 18;
    /** La largeur des colonnes de l'inventaire du joueur, que la grille ne descend jamais sous. */
    static final int MIN_COLUMNS = 9;
    /** Le minimum d'AE2 ({@code MEStorageScreen.MIN_ROWS}). */
    static final int MIN_ROWS = 2;
    /** La marge au-dessus et au-dessous du terminal agrandi. */
    static final int MARGIN = 8;
    /** La place gardee de chaque cote du terminal : six colonnes de la liste de JEI, ou la barre de reglages et le panneau d'experience. */
    static final int SIDE_RESERVE = 120;
    /** Tout ce qui n'est pas une colonne dans la largeur du terminal (bords, barre de defilement) : 188 px pour 9 colonnes. */
    static final int FRAME_WIDTH = 26;

    /**
     * @param wantedRows    les lignes choisies ({@link PikoClientConfig#FILL} : plein ecran)
     * @param wantedColumns les colonnes choisies ({@link PikoClientConfig#FILL} : toute la largeur)
     * @param baseRows      les lignes d'origine du terminal (6, ou 4 pour le terminal de fabrication)
     * @param baseHeight    la hauteur du terminal avec ses lignes d'origine
     */
    static TerminalLayout of(int wantedRows, int wantedColumns, int screenWidth, int screenHeight, int baseRows, int baseHeight) {
        int maxRows = maxRows(screenHeight, baseRows, baseHeight);
        int maxColumns = maxColumns(screenWidth);
        return new TerminalLayout(wantedRows == PikoClientConfig.FILL ? maxRows : clamp(wantedRows, Math.min(MIN_ROWS, baseRows), maxRows),
                wantedColumns == PikoClientConfig.FILL ? maxColumns : clamp(wantedColumns, MIN_COLUMNS, maxColumns));
    }

    /** Les lignes que l'ecran laisse, jamais moins que celles d'origine. */
    static int maxRows(int screenHeight, int baseRows, int baseHeight) {
        int frame = baseHeight - baseRows * CELL;
        return Math.max(baseRows, (screenHeight - 2 * MARGIN - frame) / CELL);
    }

    /** Les colonnes que l'ecran laisse, JEI et le panneau de gauche compris ; jamais moins de 9. */
    static int maxColumns(int screenWidth) {
        return Math.max(MIN_COLUMNS, (screenWidth - 2 * SIDE_RESERVE - FRAME_WIDTH) / CELL);
    }

    /** La largeur du terminal pour ce nombre de colonnes. */
    static int width(int columns) {
        return FRAME_WIDTH + columns * CELL;
    }

    /**
     * Le reglage suivant d'un bouton de taille ({@code backwards} : le precedent), en boucle de {@code min} a {@code max - 1}, puis
     * {@link PikoClientConfig#FILL}, qui donne {@code max} sur cet ecran : ainsi aucun clic ne laisse la grille telle quelle. Une valeur
     * choisie sur un plus grand ecran se lit comme la plus grande d'ici. {@code wrap} faux (la molette) : on s'arrete aux bouts.
     */
    static int step(int wanted, int min, int max, boolean backwards, boolean wrap) {
        int shown = wanted == PikoClientConfig.FILL ? max : Math.max(min, Math.min(wanted, max));
        if (max <= min) {
            return PikoClientConfig.FILL; // aucune autre taille possible ici
        }
        if (backwards) {
            if (shown <= min) {
                return wrap ? PikoClientConfig.FILL : min;
            }
            return shown - 1;
        }
        if (shown >= max) {
            return wrap ? min : PikoClientConfig.FILL;
        }
        return shown + 1 >= max ? PikoClientConfig.FILL : shown + 1;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
