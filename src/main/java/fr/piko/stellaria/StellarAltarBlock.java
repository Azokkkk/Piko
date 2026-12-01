package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.entity.StellarGuardian;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Autel stellaire, au coeur des observatoires de Stellaria. Un cristal d'appel pose dessus fait venir
 * le Gardien stellaire (un seul a la fois autour de l'autel).
 */
public class StellarAltarBlock extends Block {
    public static final MapCodec<StellarAltarBlock> CODEC = simpleCodec(StellarAltarBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 4, 15), box(3, 4, 3, 13, 11, 13), box(2, 11, 2, 14, 14, 14));
    private static final int GUARDIAN_RANGE = 48;

    public StellarAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(PikoItems.SUMMONING_CRYSTAL.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel server)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!Stellaria.is(level)) {
            player.displayClientMessage(Component.translatable("message.piko.altar.wrong_dimension"), true);
            return ItemInteractionResult.FAIL;
        }
        if (!server.getEntitiesOfClass(StellarGuardian.class, new AABB(pos).inflate(GUARDIAN_RANGE)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.piko.altar.busy"), true);
            return ItemInteractionResult.FAIL;
        }
        StellarGuardian guardian = PikoEntities.STELLAR_GUARDIAN.get().create(server);
        if (guardian == null) {
            return ItemInteractionResult.FAIL;
        }
        guardian.moveTo(pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 0.5, player.getYRot() + 180, 0);
        guardian.setHome(pos);
        guardian.finalizeSpawn(server, server.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null);
        server.addFreshEntity(guardian);
        server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 80, 0.4, 1.5, 0.4, 0.15);
        server.playSound(null, pos, fr.piko.registry.PikoSounds.GUARDIAN_AWAKEN.get(), SoundSource.HOSTILE, 1.5f, 1f);
        stack.consume(1, player);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            double angle = random.nextDouble() * Math.PI * 2;
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + Math.cos(angle) * 0.35, pos.getY() + 0.95,
                    pos.getZ() + 0.5 + Math.sin(angle) * 0.35, 0, 0.03, 0);
        }
    }
}
