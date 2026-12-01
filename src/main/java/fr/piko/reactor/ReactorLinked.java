package fr.piko.reactor;

import net.minecraft.core.BlockPos;

/** Port de la coque (energie, plasma, vapeur) : le controleur lui donne son adresse a chaque mesure reussie. */
public interface ReactorLinked {
    void linkReactor(BlockPos controller);
}
