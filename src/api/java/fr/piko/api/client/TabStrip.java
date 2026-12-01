package fr.piko.api.client;

/**
 * La rangee d'onglets au-dessus du panneau d'un ecran, en coordonnees relatives au coin du panneau : {@code count} onglets de
 * {@value #TAB_W} x {@value #TAB_H} pixels, separes de {@value #GAP}, dont les {@value #OVERLAP} derniers pixels passent sous le panneau.
 *
 * @param count le nombre d'onglets (0 : pas de rangee)
 * @param width la largeur du panneau, que la rangee ne doit pas depasser
 */
public record TabStrip(int count, int width) {
    public static final int TAB_W = 26;
    public static final int TAB_H = 20;
    public static final int GAP = 2;
    public static final int OVERLAP = 3;
    /** Le retrait du premier onglet depuis le bord gauche du panneau (et le dernier ne s'approche pas plus du bord droit). */
    public static final int MARGIN = 4;
    /** L'onglet choisi est dessine plus haut que les autres de ce nombre de pixels. */
    public static final int RAISE = 2;

    public TabStrip {
        if (count < 0 || count > max(width)) {
            throw new IllegalArgumentException(count + " onglets ne tiennent pas sur " + width + " pixels (au plus " + max(width) + ")");
        }
    }

    /** Combien d'onglets tiennent sur un panneau de {@code width} pixels. */
    public static int max(int width) {
        return Math.max(0, (width - 2 * MARGIN + GAP) / (TAB_W + GAP));
    }

    /** Le bord gauche de l'onglet {@code i}. */
    public int tabX(int i) {
        return MARGIN + i * (TAB_W + GAP);
    }

    /** Le haut des onglets (negatif : au-dessus du panneau). */
    public int tabY() {
        return -TAB_H + OVERLAP;
    }

    /**
     * L'onglet sous ce point (relatif au panneau), ou -1 : seule la partie au-dessus du panneau se clique, rehaussee de {@value #RAISE}
     * pixels pour l'onglet choisi.
     */
    public int hit(double relX, double relY) {
        if (relY < tabY() - RAISE || relY >= 0) {
            return -1;
        }
        for (int i = 0; i < count; i++) {
            if (relX >= tabX(i) && relX < tabX(i) + TAB_W) {
                return i;
            }
        }
        return -1;
    }
}
