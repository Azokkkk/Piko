package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloc du processeur de fabrication. Quand un joueur le casse, il rend d'abord au reseau ce qu'il garde ; ce qui n'entre
 * pas reste dans l'objet du bloc. Les autres casses (explosion, cle a molette, machine d'un autre mod, {@code destroyBlock})
 * calculent le butin avant de retirer le bloc : elles ne passent pas ici et l'objet garde toute la memoire ; si la regle
 * {@code doTileDrops} coupe le butin, c'est le bloc qui fait tomber l'objet (voir {@link CraftingProcessorBlockEntity#dropContents}).
 */
public class CraftingProcessorBlock extends NetworkMachineBlock {
    public CraftingProcessorBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CraftingProcessorBlockEntity processor) {
            processor.beforePlayerBreak(player, state);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
