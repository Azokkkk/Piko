package fr.piko.test;

import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.EnergyCable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Le cable d'un addon qui ne derive pas du cable de Piko : un bloc simple qui implemente {@link EnergyCable}, avec les proprietes demandees,
 * et qui previent le reseau a sa pose et a sa casse.
 */
final class TestCableBlock extends Block implements EnergyCable {
    TestCableBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(BlockStateProperties.POWERED, false);
        for (var property : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
    }

    @Override
    public CableTier cableTier() {
        return PikoTestContent.SLOW_CABLE.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(builder::add);
        builder.add(BlockStateProperties.POWERED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            EnergyCable.networkChanged(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            EnergyCable.networkChanged(level);
        }
    }
}
