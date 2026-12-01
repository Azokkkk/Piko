package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Machine qui fait partie du reseau de stockage (ordinateur central, lecteur...). */
public class NetworkMachineBlock extends MachineBlock implements NetworkBlock {
    public NetworkMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PikoNetworks.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
