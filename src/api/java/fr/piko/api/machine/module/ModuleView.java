package fr.piko.api.machine.module;

import fr.piko.api.PikoRegistries;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Ce que la liaison des modules voit du monde : une machine, un module, ou rien, a chaque position. */
@FunctionalInterface
public interface ModuleView {
    @Nullable
    Node at(BlockPos pos);

    /** Une position qui compte pour la liaison. */
    sealed interface Node permits Host, Module {}

    /** Une machine qui accepte des modules, sa qualite et son etat de bloc (pour {@link MachineModule#accepts}). */
    record Host(int quality, BlockState state) implements Node {}

    /**
     * Un bloc de module, sa definition, et la face par laquelle il tient a son support ({@code support} va du module vers le bloc qui le
     * porte ; null si le module ne dit pas a quoi il est fixe). Voir {@link ModuleLinks#claimants}.
     */
    record Module(ResourceKey<MachineModule> key, MachineModule module, @Nullable Direction support) implements Node {
        /** Un module qui ne dit pas a quoi il est fixe : la regle des disputes s'applique a lui. */
        public Module(ResourceKey<MachineModule> key, MachineModule module) {
            this(key, module, null);
        }
    }

    /** La vue d'un monde : les blocs {@link MachineModuleBlock} enregistres et les blocs-entites {@link ModuleHost} charges. */
    static ModuleView of(Level level) {
        ModuleView blocks = of((BlockGetter) level);
        return pos -> level.isLoaded(pos) ? blocks.at(pos) : null;
    }

    /** La meme vue pour un acces aux blocs sans notion de chargement (la region de rendu d'un troncon, cote client). */
    static ModuleView of(BlockGetter level) {
        return pos -> {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof MachineModuleBlock block) {
                MachineModule module = PikoRegistries.MACHINE_MODULES.get(block.module());
                return module == null ? null : new Module(block.module(), module, block.support(state));
            }
            if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof ModuleHost host) {
                return new Host(host.moduleQuality(), state);
            }
            return null;
        };
    }
}
