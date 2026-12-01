package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Interface d'inventaire : la forme de l'importeur, collee a l'inventaire qu'elle relie. LIT : reliee a un reseau en marche (facade animee).
 * ERROR : sa cible fait partie du reseau, elle est refusee (voyant rouge).
 */
public class InventoryInterfaceBlock extends TransferBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty ERROR = BooleanProperty.create("error");

    public InventoryInterfaceBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type, Head.FUNNEL);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(ERROR, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT, ERROR);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof InventoryInterfaceBlockEntity entity)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new InventoryInterfaceMenu(id, inventory, entity), getName()), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
