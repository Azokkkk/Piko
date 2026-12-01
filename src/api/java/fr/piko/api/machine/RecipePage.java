package fr.piko.api.machine;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.level.ItemLike;

/**
 * Ce que la page JEI d'un genre de recette montre quand aucune machine de traitement ne le travaille (une machine d'addon ecrite sur les
 * classes de base, par exemple) : son icone et la duree d'une recette sans {@code time}. Son titre est le texte
 * {@code recipe_kind.<espace>.<nom>}, que l'addon donne dans ses langues. Le plugin JEI de Piko dessine la page comme les siennes, sans que
 * l'addon depende de JEI.
 *
 * @param icon         l'objet de l'onglet de la page (la machine de l'addon, le plus souvent)
 * @param defaultTicks la duree d'une recette qui n'en donne pas, au moins 1
 */
public record RecipePage(Supplier<? extends ItemLike> icon, int defaultTicks) {
    public RecipePage {
        Objects.requireNonNull(icon, "icon");
        if (defaultTicks < 1) {
            throw new IllegalArgumentException("une recette dure au moins un tick : " + defaultTicks);
        }
    }
}
