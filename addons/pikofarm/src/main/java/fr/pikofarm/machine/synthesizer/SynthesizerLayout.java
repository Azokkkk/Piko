package fr.pikofarm.machine.synthesizer;

/**
 * La mise en page du synthetiseur, partagee par le menu (ses cases) et l'ecran. Le panneau grandit de {@link #INVENTORY_OFFSET} pour une
 * bande pleine largeur sous la machine : la fleche precedente, l'objet et le nom de la cible en taille normale, la fleche suivante. La
 * chambre prend la place des anciennes fleches. Positions relatives au panneau (176 de large, 166 + decalage de haut).
 */
public final class SynthesizerLayout {
    public static final int INVENTORY_OFFSET = 22;

    public static final int ENERGY_X = 8, ENERGY_Y = 17, ENERGY_W = 12, ENERGY_H = 52;
    public static final int VIAL_X = 26, VIAL_Y = 17, MATTER_X = 26, MATTER_Y = 53, CATALYST_X = 62, CATALYST_Y = 53;
    public static final int OUTPUT_X = 134, OUTPUT_Y = 35, WASTE_X = 134, WASTE_Y = 55;
    /** La reserve de matiere brute, en liquide. */
    public static final int GAUGE_X = 46, GAUGE_Y = 17, GAUGE_W = 10, GAUGE_H = 52;
    /** La chambre ou la ressource prend forme ; son trait de progression court juste dessous. */
    public static final int CHAMBER_X = 84, CHAMBER_Y = 15, CHAMBER_W = 44, CHAMBER_H = 54;

    /** La bande de la cible : deux fleches de part et d'autre du champ du nom. */
    public static final int BAND_Y = 74, BAND_H = 18, BUTTON_W = 14;
    public static final int PREV_X = 8, NAME_X = PREV_X + BUTTON_W + 2, NAME_W = 128, NEXT_X = NAME_X + NAME_W + 2;
    /** Dans le champ : l'objet de la cible (16 pixels), puis le nom. */
    public static final int NAME_TEXT_X = 21;
    public static final int NAME_ROOM = NAME_W - NAME_TEXT_X - 4;

    private SynthesizerLayout() {}
}
