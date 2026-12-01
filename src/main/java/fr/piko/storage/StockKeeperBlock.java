package fr.piko.storage;

import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Mainteneur de stock : un bloc du reseau (une machine sculptee a facade orientee) qui garde un stock en relancant des fabrications.
 * Son ecran s'ouvre par un clic droit ({@link StockKeeperMenu}) ; voir {@link StockKeeperBlockEntity} pour ce qu'il fait. {@code LIT} :
 * une ligne est en cours ; {@code POWERED} : le reseau est en ligne.
 */
public class StockKeeperBlock extends NetworkMachineBlock {
    public StockKeeperBlock(Properties properties) {
        super(properties, PikoBlockEntities.STOCK_KEEPER);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StockKeeperBlockEntity) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new StockKeeperMenu(id, inventory, pos), getName()), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
