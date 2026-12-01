package fr.pikofarm.machine.chamber;

import fr.piko.api.machine.MachineTier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Block;

/**
 * Un coeur de machine : un bloc plein qui porte un palier, avec la bande de sa couleur. Vingt coeurs font les coins et les aretes
 * de la chambre de fusion ; le plus faible donne son palier a la chambre.
 */
public class MachineCoreBlock extends Block {
    private final MachineTier tier;

    public MachineCoreBlock(Properties properties, MachineTier tier) {
        super(properties);
        this.tier = tier;
    }

    public MachineTier tier() {
        return tier;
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
