package fr.piko.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vitre renforcee du reacteur : laisse voir le plasma. */
public class ReactorGlassBlock extends TransparentBlock implements ReactorPart {
    public ReactorGlassBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        ReactorPart.changed(level, pos, oldState, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        ReactorPart.changed(level, pos, state, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
