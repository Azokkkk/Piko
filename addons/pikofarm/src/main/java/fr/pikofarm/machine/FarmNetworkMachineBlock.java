package fr.pikofarm.machine;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.api.storage.NetworkBlock;
import fr.piko.api.storage.PikoNetworks;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Une machine de PikoFarm qui fait partie du reseau de Piko (ordinateur de recherche, Serveur ADN). */
public class FarmNetworkMachineBlock extends FarmMachineBlock implements NetworkBlock {
    public FarmNetworkMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        PikoNetworks.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
