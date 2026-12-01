package fr.piko.storage;

import fr.piko.registry.PikoBlockEntities;
import fr.piko.storage.craft.ClusterPart;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Coeur de fabrication : le bloc qui fait travailler une grappe (un seul par grappe). Un bloc du reseau, comme toute piece de grappe.
 * {@link CraftingClusters#FORMED} dit s'il est le seul coeur d'une grappe de 512 blocs au plus.
 * <p>
 * Quand un joueur le casse, il rend d'abord au reseau la memoire de sa tache ; ce qui n'entre pas reste dans l'objet du bloc, comme pour
 * le processeur (voir {@link CraftingProcessorBlock}).
 */
public class CraftingCoreBlock extends NetworkMachineBlock implements CraftingClusterPart {
    public CraftingCoreBlock(Properties properties) {
        super(properties, PikoBlockEntities.CRAFTING_CORE);
        // MachineBlock pose son etat par defaut par stateDefinition.any(), vrai pour une propriete booleenne qu'il ne regle pas
        registerDefaultState(defaultBlockState().setValue(CraftingClusters.FORMED, false));
    }

    @Override
    public ClusterPart clusterPart() {
        return ClusterPart.CORE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CraftingClusters.FORMED);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CraftingCoreBlockEntity core) {
            core.beforePlayerBreak(player, state);
        }
        return super.playerWillDestroy(level, pos, state, player);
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
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        CraftingClusters.removed(level, pos, state, newState);
    }
}
