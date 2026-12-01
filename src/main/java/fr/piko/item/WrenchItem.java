package fr.piko.item;

import fr.piko.Piko;
import fr.piko.api.machine.PikoEntityBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Clic droit : tourne un bloc Piko, ou regle la face par laquelle il pousse ({@link fr.piko.block.WrenchTarget}). Accroupi + clic droit : le
 * demonte (en gardant son energie).
 */
public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    /** Les blocs que la cle tourne et demonte : ceux de Piko, et ceux des addons construits sur le bloc de l'API. */
    public static boolean handles(ResourceLocation id, Block block) {
        return id.getNamespace().equals(Piko.MOD_ID) || block instanceof PikoEntityBlock;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!handles(state.getBlock().builtInRegistryHolder().key().location(), state.getBlock())) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof fr.piko.pipe.PipeBlock pipe && (player == null || !player.isShiftKeyDown())) {
            // Tuyau : regle le cote vise (normal -> extraction -> coupe)
            pipe.cycleSide(level, pos, pipe.targetSide(pos, context.getClickLocation(), context.getClickedFace()), player);
            return InteractionResult.CONSUME;
        }
        if (state.getBlock() instanceof fr.piko.pipe.ItemPipeBlock pipe && player != null && player.isShiftKeyDown()
                && level.getBlockEntity(pos) instanceof fr.piko.pipe.ItemPipeBlockEntity entity) {
            Direction side = pipe.targetSide(pos, context.getClickLocation(), context.getClickedFace());
            fr.piko.filter.PikoFilter filter = entity.filter(side);
            if (filter != null) {
                entity.setFilter(side, null);
                player.getInventory().placeItemBackInInventory(fr.piko.filter.PikoFilterItem.stackOf(filter));
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.piko.filter.removed"), true);
                return InteractionResult.CONSUME;
            }
        }
        if (player != null && player.isShiftKeyDown()) {
            // On lache l'objet avant de casser : la table de butin copie l'energie depuis l'entite du bloc.
            Block.dropResources(state, level, pos, level.getBlockEntity(pos), player, context.getItemInHand());
            level.destroyBlock(pos, false, player);
            return InteractionResult.CONSUME;
        }
        // Fournisseur de motifs, drain de forge : la cle choisit la face par laquelle ils poussent (toutes par defaut)
        if (state.getBlock() instanceof fr.piko.block.WrenchTarget target) {
            target.wrench(level, pos, context.getClickedFace(), player);
            return InteractionResult.CONSUME;
        }
        // Les blocs Create (dynamo, moteur) se tournent avec la cle de Create, qui met a jour le reseau cinetique.
        if (!(state.getBlock() instanceof PikoEntityBlock)) {
            return InteractionResult.PASS;
        }
        BlockState rotated = rotate(state, context.getClickedFace());
        if (rotated != state) {
            level.setBlock(pos, rotated, Block.UPDATE_ALL);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static BlockState rotate(BlockState state, Direction clickedFace) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise());
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction current = state.getValue(BlockStateProperties.FACING);
            return state.setValue(BlockStateProperties.FACING, current == clickedFace ? clickedFace.getOpposite() : clickedFace);
        }
        return state;
    }
}
