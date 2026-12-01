package fr.piko.api.machine.module;

import java.util.Optional;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Un module de machine a la Oritech ({@code piko:machine_module}) : un bloc pose contre une machine, ou contre une rallonge deja reliee,
 * sur n'importe quelle face. L'effet est celui que la machine lui donne : elle lit ses modules relies ({@link ModuleHost#modules()}).
 *
 * @param maxPerHost le plus de modules de ce type qu'une machine relie (au moins 1)
 * @param extender   vrai pour une rallonge : elle ajoute une place et porte la liaison plus loin, sans prendre de place elle-meme
 * @param hosts      les blocs de machine qui l'acceptent (une etiquette), ou vide pour toutes
 */
public record MachineModule(int maxPerHost, boolean extender, Optional<TagKey<Block>> hosts) {
    public MachineModule {
        if (maxPerHost < 1) {
            throw new IllegalArgumentException("Un module doit pouvoir etre relie au moins une fois : " + maxPerHost);
        }
    }

    /** Vrai si la machine {@code host} accepte ce module. */
    public boolean accepts(BlockState host) {
        return hosts.map(host::is).orElse(true);
    }
}
