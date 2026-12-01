package fr.pikofarm.machine.chamber;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.TransparentBlock;

/** La vitre de confinement : du verre au cadre magenta, au centre de cinq faces de la chambre de fusion. */
public class ContainmentGlassBlock extends TransparentBlock {
    public ContainmentGlassBlock(Properties properties) {
        super(properties);
    }

    /** Sur une chambre ou un fabricateur forme, le clic droit ouvre l'ecran de son controleur. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Optional<ShellMachineBlockEntity> chamber = ChamberStructure.controllerOf(level, pos);
        if (chamber.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            player.openMenu(chamber.get(), chamber.get().getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

}
