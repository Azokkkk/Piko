package fr.piko.tool;

import fr.piko.Piko;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Marteau et excavatrice : quand on casse un bloc, le carre 3x3 perpendiculaire a la face visee tombe aussi.
 * Seuls les blocs que l'outil mine correctement et pas beaucoup plus durs que le bloc central sont casses
 * (jamais la bedrock). Accroupi : un seul bloc.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class AreaMining {
    /** Vrai pendant une casse de groupe : partage avec {@link ChainMining}, pour qu'aucune casse n'en relance une autre. */
    static boolean busy;

    private AreaMining() {}

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown()
                || !(event.getLevel() instanceof Level level)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof PikoToolItem tool) || tool.kind().area() < 3 || !stack.isCorrectToolForDrops(event.getState())) {
            return;
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 1f, false);
        Direction face = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                ? block.getDirection() : Direction.orderedByNearest(player)[0].getOpposite();
        BlockPos center = event.getPos();
        float hardness = event.getState().getDestroySpeed(level, center);
        busy = true;
        try {
            for (BlockPos other : plane(center, face)) {
                if (other.equals(center)) {
                    continue;
                }
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty() || !(held.getItem() instanceof PikoToolItem)) {
                    break;
                }
                BlockState state = level.getBlockState(other);
                float otherHardness = state.getDestroySpeed(level, other);
                if (state.isAir() || otherHardness < 0 || otherHardness > hardness * 1.5f + 0.5f || !held.isCorrectToolForDrops(state)) {
                    continue;
                }
                player.gameMode.destroyBlock(other);
            }
        } finally {
            busy = false;
        }
    }

    /** Les 9 positions du carre 3x3 perpendiculaire a la face. */
    public static Iterable<BlockPos> plane(BlockPos center, Direction face) {
        return switch (face.getAxis()) {
            case X -> BlockPos.betweenClosed(center.offset(0, -1, -1), center.offset(0, 1, 1));
            case Y -> BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1));
            case Z -> BlockPos.betweenClosed(center.offset(-1, -1, 0), center.offset(1, 1, 0));
        };
    }
}
