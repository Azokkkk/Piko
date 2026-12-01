package fr.piko.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Blocs qui peuvent former la coque du Reacteur Stellaire (carcasse, vitre, ports, controleur). */
public interface ReactorPart {
    /** Un bloc de coque pose ou retire (pas un simple changement d'etat) : le reacteur qui le contient se reverifie bientot. */
    static void changed(Level level, BlockPos pos, BlockState before, BlockState after) {
        if (!before.is(after.getBlock())) {
            ReactorRegistry.changed(level, pos);
        }
    }
}
