package fr.pikofarm.reactor;

import fr.piko.api.reactor.PikoReactors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le stabilisateur de reacteur : une piece de coque du Reacteur Stellaire de Piko (piko:reactor_modifier), qui remplace un boitier
 * n'importe ou sur la coque et ajoute 4 a la cible de stabilite d'un reacteur au Pikoium. Pose ou retire, il le dit a Piko : le reacteur
 * qui le contient se reverifie dans la seconde.
 */
public class ReactorStabilizerBlock extends Block {
    public ReactorStabilizerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        hullChanged(level, pos, oldState, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        hullChanged(level, pos, state, newState);
    }

    /** Sans Piko construit (ce qui n'arrive pas en jeu), rien : un rappel de l'addon ne leve jamais. */
    private static void hullChanged(Level level, BlockPos pos, BlockState before, BlockState after) {
        if (!level.isClientSide && PikoReactors.isInstalled()) {
            PikoReactors.hullChanged(level, pos, before, after);
        }
    }
}
