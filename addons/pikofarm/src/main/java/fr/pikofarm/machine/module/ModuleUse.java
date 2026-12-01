package fr.pikofarm.machine.module;

import fr.pikofarm.registry.FarmBlocks;
import net.minecraft.world.level.block.state.BlockState;

/** Quels modules servent a quelle machine : l'ecran de la baie passe a l'orange ceux qui ne servent pas. */
public final class ModuleUse {
    private ModuleUse() {}

    /**
     * Vrai si le module {@code kind} ne sert pas a la machine {@code host}. La precision et le module quantique ne servent qu'au
     * spectrometre ; la pression au synthetiseur et a la chambre de fusion (mutations) ; la stabilite au synthetiseur, au sequenceur
     * et a la chambre (moins de rates) ; le rendement au synthetiseur.
     */
    public static boolean idle(ModuleKind kind, BlockState host) {
        return switch (kind) {
            case PRECISION, QUANTUM -> !host.is(FarmBlocks.SPECTROMETER.get());
            case PRESSURE -> !host.is(FarmBlocks.SYNTHESIZER.get()) && !host.is(FarmBlocks.FUSION_CHAMBER.get());
            case YIELD -> !host.is(FarmBlocks.SYNTHESIZER.get());
            case STABILITY -> !host.is(FarmBlocks.SYNTHESIZER.get()) && !host.is(FarmBlocks.SEQUENCER.get())
                    && !host.is(FarmBlocks.FUSION_CHAMBER.get());
            default -> false;
        };
    }
}
