package fr.piko.api.codex;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/**
 * Un chapitre du Codex en jeu, enregistre dans {@code piko:codex_chapter} sous son identifiant. Son titre et son texte sont dans les
 * fichiers de langue ({@link #titleKey}, {@link #textKey}) ; son icone ouvre aussi le tuto 3D de l'objet.
 *
 * @param act   l'acte du Codex, de 1 a {@link #ACTS} : 1 debuts, 2 usine, 3 forge des etoiles, 4 fin de jeu, 5 annexe
 * @param order le rang dans l'acte ; Piko prend les dizaines (0, 10, 20...) pour qu'un addon puisse s'intercaler
 * @param icon  l'objet affiche a cote du titre
 */
public record CodexChapter(int act, int order, Supplier<? extends ItemLike> icon) {
    /** Nombre d'actes du Codex. */
    // pas une constante de compilation : un addon doit lire le nombre d'actes de la version installee de Piko
    public static final int ACTS = Integer.valueOf(5);

    public CodexChapter {
        if (act < 1 || act > ACTS) {
            throw new IllegalArgumentException("acte " + act + " hors de 1.." + ACTS);
        }
    }

    /** Cle de langue du titre : {@code codex.<espace>.<chemin>.title}. */
    public static String titleKey(ResourceLocation id) {
        return "codex." + id.getNamespace() + "." + id.getPath() + ".title";
    }

    /** Cle de langue du texte : {@code codex.<espace>.<chemin>.text}. */
    public static String textKey(ResourceLocation id) {
        return "codex." + id.getNamespace() + "." + id.getPath() + ".text";
    }
}
