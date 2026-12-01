package fr.piko.api.stellaria;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Une cible de l'astrolabe ({@code piko:astrolabe_target}) : la structure {@code structure}, cherchee dans un rayon de
 * {@code searchRadius} cases de placement de sa structure, dans la dimension {@code dimension} (partout si null). {@code aim} donne le
 * point montre a partir de la case trouvee. Le joueur fait tourner les cibles, accroupi, dans l'ordre du registre. Son nom est la cle
 * {@link #translationKey(ResourceLocation)}.
 */
public record AstrolabeTarget(ResourceKey<Structure> structure, int searchRadius, @Nullable ResourceKey<Level> dimension, AstrolabeAim aim) {
    public AstrolabeTarget {
        Objects.requireNonNull(structure, "structure");
        Objects.requireNonNull(aim, "aim");
        if (searchRadius < 1) {
            throw new IllegalArgumentException("rayon de recherche au moins 1 : " + searchRadius);
        }
    }

    /** Une cible sans point particulier : la position trouvee par la recherche. */
    public AstrolabeTarget(ResourceKey<Structure> structure, int searchRadius, @Nullable ResourceKey<Level> dimension) {
        this(structure, searchRadius, dimension, AstrolabeAim.NONE);
    }

    /** La cible se lit-elle dans cette dimension ? */
    public boolean readsIn(ResourceKey<Level> level) {
        return dimension == null || dimension.equals(level);
    }

    /** La cle de texte du nom : {@code astrolabe.<espace>.target.<chemin>} (« le sanctuaire » : {@code astrolabe.piko.target.sanctuary}). */
    public static String translationKey(ResourceLocation id) {
        return "astrolabe." + id.getNamespace() + ".target." + id.getPath();
    }
}
