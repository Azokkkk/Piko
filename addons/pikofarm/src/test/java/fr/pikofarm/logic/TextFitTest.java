package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;

/** Un texte se plie a la place qu'on lui donne : il retrecit, puis s'arrete, mais ne deborde jamais. */
class TextFitTest {
    private static final int LINE = 9;

    /** Un texte de {@code length} unites de police, coupe en lignes de la largeur demandee. */
    private static IntUnaryOperator text(int length) {
        return width -> (length + width - 1) / width;
    }

    @Test
    void aShortTextKeepsItsFullSize() {
        TextFit.Fit fit = TextFit.fit(text(60), 66, 19, LINE);
        assertEquals(1f, fit.scale());
        assertEquals(1, fit.lines());
    }

    @Test
    void aLongTextShrinksUntilItFits() {
        // 250 unites : 4 lignes a la taille normale (36 px), 3 lignes a 0,75 (20,25 px), 3 lignes a 0,6 (16,2 px)
        TextFit.Fit fit = TextFit.fit(text(250), 66, 19, LINE);
        assertEquals(0.6f, fit.scale());
        assertEquals(3, fit.lines());
    }

    @Test
    void aTooLongTextIsCutInsteadOfOverflowing() {
        TextFit.Fit fit = TextFit.fit(text(1000), 66, 19, LINE);
        assertEquals(TextFit.SMALLEST, fit.scale());
        assertTrue(fit.lines() * LINE * fit.scale() <= 19, "le texte coupe tient dans sa hauteur");
        assertEquals(3, fit.lines());
    }

    @Test
    void neverZeroLines() {
        TextFit.Fit fit = TextFit.fit(text(1000), 66, 2, LINE);
        assertEquals(1, fit.lines());
    }

    /** Le nom de la cible du synthetiseur, sur une seule ligne : en taille normale s'il tient, puis a 0,75, puis coupe. */
    @Test
    void aLineKeepsItsFullSizeWhenItFits() {
        assertEquals(new TextFit.Line(1f, false), TextFit.line(100, 103));
        assertEquals(new TextFit.Line(1f, false), TextFit.line(103, 103));
    }

    @Test
    void aLongerLineShrinksToThreeQuarters() {
        // 130 unites : 97,5 pixels a 0,75
        assertEquals(new TextFit.Line(0.75f, false), TextFit.line(130, 103));
    }

    @Test
    void aTooLongLineIsCutAtThreeQuarters() {
        assertEquals(new TextFit.Line(0.75f, true), TextFit.line(150, 103));
    }
}
