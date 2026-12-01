package fr.piko.api.reactor;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ce qu'une piece de coque d'addon ({@link ReactorModifier}) dit a Piko quand elle est posee ou retiree : le reacteur qui la contient se
 * reverifie dans la seconde, au lieu d'attendre sa verification de routine (toutes les 5 secondes).
 * <pre>{@code
 * @Override
 * protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
 *     super.onPlace(state, level, pos, oldState, moved);
 *     PikoReactors.hullChanged(level, pos, oldState, state);
 * }
 *
 * @Override
 * protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
 *     super.onRemove(state, level, pos, newState, moved);
 *     PikoReactors.hullChanged(level, pos, state, newState);
 * }
 * }</pre>
 */
public final class PikoReactors {
    /** Ce que Piko installe : les reacteurs formes dont le cube contient {@code pos} se reverifient bientot. */
    @FunctionalInterface
    public interface Hooks {
        void hullChanged(Level level, BlockPos pos);
    }

    @Nullable
    private static volatile Hooks hooks;

    private PikoReactors() {}

    /** Reserve a Piko, qui l'appelle une fois a sa construction. Un second appel est refuse. */
    public static synchronized void install(Hooks installed) {
        if (hooks != null) {
            throw new IllegalStateException("Les crochets du reacteur de Piko sont deja installes");
        }
        hooks = installed;
    }

    /** Vrai une fois Piko construit. */
    public static boolean isInstalled() {
        return hooks != null;
    }

    /** A appeler depuis {@code onPlace} et {@code onRemove} : agit seulement quand le bloc change, pas quand seul son etat change. */
    public static void hullChanged(Level level, BlockPos pos, BlockState before, BlockState after) {
        if (!before.is(after.getBlock())) {
            Hooks installed = hooks;
            if (installed == null) {
                throw new IllegalStateException("Piko n'a pas installe les crochets du reacteur");
            }
            installed.hullChanged(level, pos);
        }
    }
}
