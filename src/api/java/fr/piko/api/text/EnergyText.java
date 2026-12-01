package fr.piko.api.text;

/** L'ecriture d'une quantite d'energie, la meme dans tous les ecrans de Piko et des addons : « 950 FE », « 12.3 kFE », « 2.5 MFE ». */
public final class EnergyText {
    private EnergyText() {}

    /** Les FE jusqu'a 9 999, puis les milliers (kFE) et les millions (MFE) avec une decimale. */
    public static String format(long fe) {
        if (fe >= 1_000_000) {
            return String.format("%.1f MFE", fe / 1_000_000.0);
        }
        if (fe >= 10_000) {
            return String.format("%.1f kFE", fe / 1_000.0);
        }
        return fe + " FE";
    }
}
