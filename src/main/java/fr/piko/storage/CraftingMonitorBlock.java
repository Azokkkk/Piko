package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.storage.craft.ClusterPart;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Ecran de fabrication : une piece de grappe dont la vitre regarde le joueur qui le pose. Il montre les taches du coeur de sa
 * grappe ; tant que la grappe n'est pas formee, sa vitre est eteinte.
 */
public class CraftingMonitorBlock extends PikoEntityBlock implements NetworkBlock, CraftingClusterPart {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;

    public CraftingMonitorBlock(Properties properties) {
        super(properties, PikoBlockEntities.CRAFTING_MONITOR);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CraftingClusters.FORMED, false));
    }

    @Override
    public ClusterPart clusterPart() {
        return ClusterPart.MONITOR;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CraftingClusters.FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    /**
     * La pose d'un joueur : le progres de la grappe se planifie ici, pour le tick suivant (une protection peut encore annuler la pose, voir
     * CraftingClusters.awardFormed).
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        CraftingClusters.awardFormed(level, pos, placer);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        CraftingClusters.placed(level, pos, state, oldState);
        PikoNetworks.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        CraftingClusters.removed(level, pos, state, newState);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
