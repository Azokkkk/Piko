package fr.piko.api.stellaria;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Le point que l'astrolabe montre, d'apres la position que la recherche de structure donne pour sa case (souvent un coin de la case).
 * Appele cote serveur seulement, apres une recherche reussie.
 */
@FunctionalInterface
public interface AstrolabeAim {
    /** La position trouvee, telle quelle. */
    AstrolabeAim NONE = (level, located) -> located;

    BlockPos aim(ServerLevel level, BlockPos located);
}
