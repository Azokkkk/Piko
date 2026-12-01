package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoItems;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Porte de la chambre forte d'un sanctuaire : indestructible, elle s'ouvre (tous ses blocs d'un coup) avec la cle
 * du sanctuaire, qui est consommee.
 */
public class SanctuaryDoorBlock extends Block {
    public static final MapCodec<SanctuaryDoorBlock> CODEC = simpleCodec(SanctuaryDoorBlock::new);
    private static final int MAX_DOOR_BLOCKS = 32;

    public SanctuaryDoorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(PikoItems.SANCTUARY_KEY.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            open(server, pos);
            stack.consume(1, player);
            if (player instanceof ServerPlayer serverPlayer) {
                StellariaAdvancements.award(serverPlayer, "vault");
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.piko.sanctuary.locked"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Efface tous les blocs de porte relies a celui-ci. Rend leur nombre. */
    public static int open(ServerLevel level, BlockPos start) {
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> door = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty() && door.size() < MAX_DOOR_BLOCKS) {
            BlockPos pos = queue.poll();
            if (!visited.add(pos) || !(level.getBlockState(pos).getBlock() instanceof SanctuaryDoorBlock)) {
                continue;
            }
            door.add(pos);
            for (Direction direction : Direction.values()) {
                queue.add(pos.relative(direction));
            }
        }
        for (BlockPos pos : door) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
        }
        level.playSound(null, start, fr.piko.registry.PikoSounds.SANCTUARY_UNLOCK.get(), SoundSource.BLOCKS, 1.5f, 1f);
        return door.size();
    }
}
