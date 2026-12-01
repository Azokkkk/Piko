package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.storage.craft.ClusterPart;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Memoire de fabrication (1k a 64k) ou coprocesseur : un bloc de grappe sans entite. Il fait partie du reseau de stockage comme
 * tout bloc de grappe, et ce qu'il apporte a la grappe est dit par sa {@link ClusterPart}.
 */
public class CraftingClusterBlock extends Block implements NetworkBlock, CraftingClusterPart {
    private final ClusterPart part;

    public CraftingClusterBlock(Properties properties, ClusterPart part) {
        super(properties);
        this.part = part;
        // stateDefinition.any() rend vrai pour une propriete booleenne qu'on ne regle pas : une grappe n'est pas formee tant qu'on ne l'a pas vue
        registerDefaultState(defaultBlockState().setValue(CraftingClusters.FORMED, false));
    }

    @Override
    public ClusterPart clusterPart() {
        return part;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CraftingClusters.FORMED);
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
