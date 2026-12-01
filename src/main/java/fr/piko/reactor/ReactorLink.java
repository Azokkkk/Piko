package fr.piko.reactor;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Le lien d'un port vers le controleur de son reacteur, donne par le controleur a chaque mesure reussie. Le port le garde tant que le
 * controleur existe, est forme et contient sa position ; sinon il le perd et attend la prochaine mesure. Le lien n'est pas sauvegarde.
 */
final class ReactorLink {
    @Nullable
    private BlockPos controller;

    void link(BlockPos controller) {
        this.controller = controller.immutable();
    }

    @Nullable
    ReactorControllerBlockEntity find(Level level, BlockPos port) {
        if (controller == null || !level.isLoaded(controller)) {
            return null;
        }
        if (level.getBlockEntity(controller) instanceof ReactorControllerBlockEntity found && found.isFormed() && found.contains(port)) {
            return found;
        }
        controller = null;
        return null;
    }
}
