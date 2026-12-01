package fr.piko.api.machine;

import java.util.Optional;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Un bloc de machine a paliers : le kit de palier de Piko le fait monter d'un palier, sans le casser. Le palier est la propriete d'etat
 * {@link MachineTier#PROPERTY}, que le bloc doit avoir ; le bloc-entite suit le changement d'etat (sa reserve, son nombre de traitements,
 * la qualite de ses modules).
 */
public interface Tierable {
    /** Vrai si cet etat prend le kit (une machine peut avoir la propriete sans changer de palier). */
    boolean tiered(BlockState state);

    /** Le palier d'un bloc {@link Tierable} qui a la propriete, ou vide (bloc vanilla, bloc sans la propriete). */
    static Optional<MachineTier> tierOf(BlockState state) {
        return state.getBlock() instanceof Tierable && state.hasProperty(MachineTier.PROPERTY)
                ? Optional.of(state.getValue(MachineTier.PROPERTY)) : Optional.empty();
    }

    /** Vrai si le kit du palier {@code kit} fait monter ce bloc : un bloc a paliers, au palier juste en dessous. */
    static boolean canUpgrade(BlockState state, MachineTier kit) {
        return state.getBlock() instanceof Tierable tierable && tierable.tiered(state)
                && tierOf(state).map(current -> current.next() == kit).orElse(false);
    }
}
