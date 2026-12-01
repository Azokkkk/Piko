package fr.piko.armor;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class ModificationStationBlock extends MachineBlock {
    public ModificationStationBlock(Properties properties) {
        super(properties, PikoBlockEntities.MODIFICATION_STATION);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ModificationStationBlockEntity station)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ModificationStationMenu(id, inventory, station), getName()), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
