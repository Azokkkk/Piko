package fr.pikofarm.logic;

import java.util.function.IntUnaryOperator;

/**
 * Plie un texte a un cadre : la plus grande taille ou toutes ses lignes tiennent, et a la plus petite, seulement les lignes qui
 * tiennent. Le texte ne deborde jamais du cadre ; ce qui est coupe se lit dans l'infobulle.
 */
public final class TextFit {
    /** Les tailles essayees, de la plus lisible a la plus petite. */
    private static final float[] SCALES = {1f, 0.75f, 0.6f};
    public static final float SMALLEST = SCALES[SCALES.length - 1];

    private TextFit() {}

    /** La taille retenue et le nombre de lignes a dessiner. */
    public record Fit(float scale, int lines) {}

    /**
     * @param linesAtWidth le nombre de lignes du texte coupe a une largeur donnee (en unites de police)
     * @param width la largeur du cadre, en pixels
     * @param height la hauteur du cadre, en pixels
     * @param lineHeight la hauteur d'une ligne a la taille normale
     */
    public static Fit fit(IntUnaryOperator linesAtWidth, int width, int height, int lineHeight) {
        for (float scale : SCALES) {
            int lines = Math.max(1, linesAtWidth.applyAsInt(Math.max(1, (int) (width / scale))));
            if (lines * lineHeight * scale <= height) {
                return new Fit(scale, lines);
            }
        }
        int room = (int) (height / (lineHeight * SMALLEST));
        return new Fit(SMALLEST, Math.max(1, room));
    }

    /** Une ligne seule : sa taille, et si elle doit etre coupee (« … ») pour tenir. */
    public record Line(float scale, boolean cut) {}

    /**
     * Une ligne qui ne passe jamais a la ligne (le nom de la cible du synthetiseur) : en taille normale si elle tient, sinon a 0,75 ;
     * plus longue encore, a 0,75 et coupee. Plus petit, un nom ne se lit plus ; le nom entier est dans l'infobulle.
     *
     * @param textWidth la largeur du texte a la taille normale
     * @param room la place, en pixels
     */
    public static Line line(int textWidth, int room) {
        if (textWidth <= room) {
            return new Line(1f, false);
        }
        return new Line(0.75f, textWidth * 0.75f > room);
    }
}
