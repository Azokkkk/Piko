package fr.piko.pipe;

import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Reservoir de liquide : clic droit avec un seau (ou tout objet a liquide) pour le remplir ou le vider. */
public class TankBlock extends PikoEntityBlock {
    private final boolean gas;

    public TankBlock(Properties properties) {
        this(properties, false);
    }

    /** {@code gas} : bonbonne a gaz (64 000 mB, gaz seulement) ; sinon reservoir de liquide (32 000 mB). */
    public TankBlock(Properties properties, boolean gas) {
        super(properties, PikoBlockEntities.TANK);
        this.gas = gas;
    }

    public boolean gas() {
        return gas;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(PikoTags.Items.WRENCHES)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
