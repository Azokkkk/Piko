package fr.pikofarm.machine.server;

/**
 * La mise en page du Serveur ADN, partagee par le menu (ses cases) et l'ecran : le panneau grandit de {@link #INVENTORY_OFFSET} pour une
 * barre de recherche et une liste a icones ; la jauge d'energie passe sous les cases de fiole pour laisser la largeur a la liste.
 * Les positions sont relatives au panneau (176 de large, 166 + decalage de haut).
 */
public final class DnaServerLayout {
    public static final int INVENTORY_OFFSET = 54;

    /** Les quatre baies a disque, en colonne a gauche, et leur voyant juste a droite. */
    public static final int BAY_X = 8, BAY_Y = 8, BAY_STEP = 18;

    /** La fiole a ranger (en haut) et celle qui ressort (dessous), a droite. */
    public static final int IMPORT_X = 152, IMPORT_Y = 17, OUTPUT_X = 152, OUTPUT_Y = 53;

    public static final int SEARCH_X = 34, SEARCH_Y = 17, SEARCH_H = 12;

    /** La liste : des lignes de {@link #ROW} pixels (une icone de 16, le nom, la qualite), puis la ligne du partage au reseau. */
    public static final int LIST_X = 34, LIST_Y = 31, LIST_W = 114, ROW = 18, ROWS = 5, STATUS_H = 9;
    public static final int LIST_H = 2 + ROWS * ROW + STATUS_H + 1;

    public static final int ENERGY_X = 153, ENERGY_Y = 75, ENERGY_W = 14, ENERGY_H = LIST_Y + LIST_H - 75;

    private DnaServerLayout() {}

    public static int bayY(int bay) {
        return BAY_Y + BAY_STEP * bay;
    }
}
