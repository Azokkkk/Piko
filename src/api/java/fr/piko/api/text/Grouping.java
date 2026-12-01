package fr.piko.api.text;

/**
 * Groupage des milliers, sans dependance au client : l'ecran le fait selon la langue du jeu ({@code PikoGui#grouped}), un message ecrit
 * par le serveur selon la regle neutre {@link #NEUTRAL_SEPARATOR} (le serveur ne connait pas la langue du joueur).
 */
public final class Grouping {
    /** Le separateur de milliers du francais : un espace insecable fin (U+202F), qui ne coupe jamais une ligne entre deux groupes. */
    public static final char NARROW_NO_BREAK_SPACE = '\u202f';
    /**
     * Le separateur des messages du serveur : l'espace fin de la norme ISO 80000 (« 16 000 »), lisible quelle que soit la langue et
     * identique a celui des ecrans en francais.
     */
    public static final char NEUTRAL_SEPARATOR = NARROW_NO_BREAK_SPACE;

    private Grouping() {}

    /** Ce nombre, ses milliers separes par {@code separator} : « 20,480 » avec une virgule, « -1 000 » avec une espace. */
    public static String grouped(long count, char separator) {
        String digits = Long.toString(count);
        boolean negative = digits.startsWith("-");
        if (negative) {
            digits = digits.substring(1);
        }
        StringBuilder grouped = new StringBuilder(negative ? "-" : "");
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                grouped.append(separator);
            }
            grouped.append(digits.charAt(i));
        }
        return grouped.toString();
    }

    /** Ce nombre selon la regle neutre des messages du serveur. */
    public static String grouped(long count) {
        return grouped(count, NEUTRAL_SEPARATOR);
    }
}
