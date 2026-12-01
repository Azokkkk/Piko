package fr.piko.api.storage;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ce qu'un bloc du reseau de stockage ({@link NetworkBlock}) d'addon dit a Piko quand il est pose ou retire : le reseau se recalcule et
 * {@link NetworkNodeEvent} part. Les blocs de Piko passent par le meme chemin.
 * <pre>{@code
 * @Override
 * protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
 *     super.onPlace(state, level, pos, oldState, moved);
 *     PikoNetworks.onPlace(state, level, pos, oldState);
 * }
 *
 * @Override
 * protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
 *     super.onRemove(state, level, pos, newState, moved);
 *     PikoNetworks.onRemove(state, level, pos, newState);
 * }
 * }</pre>
 */
public final class PikoNetworks {
    /** Ce que Piko installe : recalculer le reseau autour de {@code pos} et poster l'evenement. */
    @FunctionalInterface
    public interface Hooks {
        void nodeChanged(Level level, BlockPos pos, BlockState state, boolean joined);
    }

    @Nullable
    private static volatile Hooks hooks;

    private PikoNetworks() {}

    /** Reserve a Piko, qui l'appelle une fois a sa construction. Un second appel est refuse. */
    public static synchronized void install(Hooks installed) {
        if (hooks != null) {
            throw new IllegalStateException("Les crochets du reseau de Piko sont deja installes");
        }
        hooks = installed;
    }

    /** Vrai une fois Piko construit. */
    public static boolean isInstalled() {
        return hooks != null;
    }

    /** A appeler depuis {@code onPlace} : agit seulement quand le bloc change, pas quand seul son etat change. */
    public static void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState) {
        if (!oldState.is(state.getBlock())) {
            installed().nodeChanged(level, pos, state, true);
        }
    }

    /** A appeler depuis {@code onRemove}, apres {@code super.onRemove} : agit seulement quand le bloc disparait. */
    public static void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (!state.is(newState.getBlock())) {
            installed().nodeChanged(level, pos, state, false);
        }
    }

    private static Hooks installed() {
        Hooks current = hooks;
        if (current == null) {
            throw new IllegalStateException("Piko n'est pas charge : le reseau de stockage n'existe pas");
        }
        return current;
    }
}
