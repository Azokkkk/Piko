package fr.pikofarm.logic;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * La recherche du Serveur ADN, celle du terminal de Piko : le texte cherche dans le nom de la matiere ou dans l'identifiant de son objet
 * et de sa matiere ; « @mod » cherche le mod (son identifiant ou son nom). Les majuscules et les accents ne comptent pas : « emeraude »
 * trouve l'Emeraude.
 */
public final class DnaSearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    /** Ce qu'une ligne offre a la recherche ; les textes sont pris tels quels et replies a chaque comparaison. */
    public record Entry(String name, String itemId, String resourceId, String modId, String modName) {}

    private DnaSearch() {}

    /** Le texte replie : en minuscules, sans accents, sans espaces aux bords. */
    public static String fold(String text) {
        return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT).trim();
    }

    public static boolean matches(String query, Entry entry) {
        return matchesFolded(fold(query), entry);
    }

    /** Pour une liste : la requete deja repliee par {@link #fold}, une seule fois. */
    public static boolean matchesFolded(String query, Entry entry) {
        if (query.isEmpty()) {
            return true;
        }
        if (query.startsWith("@")) {
            String mod = query.substring(1).trim();
            return fold(entry.modId()).contains(mod) || fold(entry.modName()).contains(mod);
        }
        return fold(entry.name()).contains(query) || entry.itemId().contains(query) || entry.resourceId().contains(query);
    }
}
