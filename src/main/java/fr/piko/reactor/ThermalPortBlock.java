package fr.piko.reactor;

import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Port thermique : piece de la coque du reacteur qui change l'eau en vapeur quand il tourne. */
public class ThermalPortBlock extends PikoEntityBlock implements ReactorPart {
    public ThermalPortBlock(Properties properties) {
        super(properties, PikoBlockEntities.THERMAL_PORT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.PASS;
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
