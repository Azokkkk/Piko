package fr.piko.client.screen;

/**
 * L'etiquette d'une case liquide du terminal : la quantite en seaux, abregee a trois signes au plus pour tenir dans la case a l'echelle 1
 * (jamais de texte reduit a une echelle non entiere, qui serait irregulier a certaines echelles d'interface), comme AE2 abrege ses
 * quantites. Sous un seau, la fraction sans zero devant (« .75 ») ; avec un chiffre de seaux, une decimale (« 1.5 ») ; puis le nombre
 * entier (« 12 », « 999 »), puis un suffixe du systeme international (« 1K », « 99K », « .1M »). Le point decimal ne depend pas de la langue. Pas d'unite : ce
 * sont toujours des seaux, et l'infobulle de la case dit la quantite exacte en mB. La decision seule, sans ecran : {@link TerminalScreen}
 * l'ecrit (le test JUnit la tient).
 */
final class FluidLabel {
    private static final String SUFFIXES = "KMGTPE";

    private FluidLabel() {}

    /** L'etiquette de {@code millibuckets} mB ; vide pour une quantite nulle ou negative (la case n'a rien a dire). */
    static String of(long millibuckets) {
        if (millibuckets <= 0) {
            return "";
        }
        if (millibuckets < 10) {
            return "~0"; // moins d'un centieme de seau : presque rien, et pas zero
        }
        if (millibuckets < 1_000) {
            long hundredths = millibuckets / 10;
            String digits = hundredths < 10 ? "0" + hundredths : Long.toString(hundredths);
            return "." + (digits.endsWith("0") ? digits.substring(0, 1) : digits);
        }
        long buckets = millibuckets / 1_000;
        if (buckets < 10) {
            long tenths = millibuckets / 100 % 10;
            return tenths == 0 ? Long.toString(buckets) : buckets + "." + tenths;
        }
        return compact(buckets);
    }

    /**
     * Un nombre entier a trois signes au plus : tel quel sous 1 000 (« 999 »), puis avec un suffixe du systeme international (« 1K »,
     * « 99K », « .1M »), arrondi vers le bas. Les seaux d'une case liquide, et le nombre d'une case d'objets quand le texte ne peut pas etre
     * reduit ({@link PikoGui#cellCount}). Un nombre negatif vaut 0.
     */
    static String compact(long count) {
        if (count < 1_000) {
            return Long.toString(Math.max(0, count));
        }
        // avec un suffixe, deux chiffres au plus : « 99K » ; a 100K le suffixe suivant prend la fraction (« .1M »)
        long whole = count;
        long last;
        int suffix = -1;
        do {
            last = whole;
            whole /= 1_000;
            suffix++;
        } while (whole >= 100);
        char unit = SUFFIXES.charAt(suffix);
        return whole > 0 ? whole + String.valueOf(unit) : "." + last / 100 + unit;
    }
}
