package fr.piko.stellaria;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Les regles de Stellaria : gravite reduite de moitie (sauts flottants, chutes douces) et pas de mort dans le vide,
 * les etoiles rattrapent le joueur et le reposent a son point d'arrivee.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class StellariaEvents {
    private static final ResourceLocation LOW_GRAVITY = Piko.id("stellaria_low_gravity");
    /** Gravite : -45 % (0,08 devient 0,044). */
    public static final double GRAVITY_FACTOR = -0.45;
    /** Distance de chute sans degats : 3 + 7 blocs. */
    public static final double SAFE_FALL_BONUS = 7;
    /** Hauteur sous le bas du monde a laquelle les etoiles rattrapent le joueur. */
    private static final int RESCUE_DEPTH = 24;

    private StellariaEvents() {}

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living) {
            applyGravity(living, Stellaria.is(event.getLevel()));
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        applyGravity(event.getEntity(), event.getTo() == Stellaria.LEVEL);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        applyGravity(event.getEntity(), Stellaria.is(event.getEntity().level()));
    }

    public static void applyGravity(LivingEntity living, boolean low) {
        AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
        AttributeInstance fall = living.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        if (gravity == null) {
            return;
        }
        if (low) {
            gravity.addOrUpdateTransientModifier(new AttributeModifier(LOW_GRAVITY, GRAVITY_FACTOR, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            if (fall != null) {
                fall.addOrUpdateTransientModifier(new AttributeModifier(LOW_GRAVITY, SAFE_FALL_BONUS, AttributeModifier.Operation.ADD_VALUE));
            }
        } else {
            gravity.removeModifier(LOW_GRAVITY);
            if (fall != null) {
                fall.removeModifier(LOW_GRAVITY);
            }
        }
    }

    public static boolean hasLowGravity(LivingEntity living) {
        AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
        return gravity != null && gravity.hasModifier(LOW_GRAVITY);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Stellaria.is(player.level()) || player.isSpectator()) {
            return;
        }
        if (player.getY() < player.level().getMinBuildHeight() - RESCUE_DEPTH) {
            rescue(player);
        }
        if (player.tickCount % WHALE_CHECK == 0) {
            spawnWhale(player);
        }
    }

    private static final int WHALE_CHECK = 400;
    private static final int MAX_WHALES = 2;

    /**
     * Les baleines celestes nagent toujours quelque part au-dessus du joueur : jusqu'a deux dans un rayon de 160 blocs,
     * nees assez loin (70 a 110 blocs) pour qu'on les voie arriver.
     */
    public static void spawnWhale(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var area = new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(160, 128, 160);
        if (level.getEntitiesOfClass(fr.piko.stellaria.entity.SkyWhale.class, area).size() >= MAX_WHALES || level.random.nextInt(2) == 0) {
            return;
        }
        double angle = level.random.nextDouble() * Math.PI * 2;
        double distance = 70 + level.random.nextDouble() * 40;
        int y = net.minecraft.util.Mth.clamp((int) player.getY() + 30 + level.random.nextInt(30), fr.piko.stellaria.entity.SkyWhale.MIN_Y,
                fr.piko.stellaria.entity.SkyWhale.MAX_Y);
        BlockPos pos = BlockPos.containing(player.getX() + Math.cos(angle) * distance, y, player.getZ() + Math.sin(angle) * distance);
        if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above(2)).isAir()) {
            return;
        }
        var whale = fr.piko.registry.PikoEntities.SKY_WHALE.get().create(level);
        if (whale != null) {
            whale.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            level.addFreshEntity(whale);
        }
    }

    /** Ramene le joueur a son point d'arrivee (ou au-dessus de lui sur une petite plateforme), en chute ralentie. */
    public static void rescue(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos target = rescuePoint(player);
        player.teleportTo(level, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
        player.displayClientMessage(Component.translatable("message.piko.stellaria.rescued"), true);
        level.playSound(null, target, fr.piko.registry.PikoSounds.STARS_RESCUE.get(), SoundSource.PLAYERS, 1f, 1f);
    }

    /** Le point d'arrivee du joueur, avec un sol de 3 x 3 pose dessous s'il n'y en a plus. */
    public static BlockPos rescuePoint(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        CompoundTag data = player.getPersistentData();
        BlockPos target = data.contains(StellarPortalControllerBlockEntity.ARRIVAL_TAG)
                ? BlockPos.of(data.getLong(StellarPortalControllerBlockEntity.ARRIVAL_TAG))
                : new BlockPos(player.getBlockX(), Stellaria.ARRIVAL_Y + 1, player.getBlockZ());
        level.getChunk(target.getX() >> 4, target.getZ() >> 4);
        if (!level.getBlockState(target.below()).isSolid()) {
            // Plus de sol ici (plateforme cassee) : on en pose une de 3 x 3
            for (BlockPos pos : BlockPos.betweenClosed(target.offset(-1, -1, -1), target.offset(1, -1, 1))) {
                if (level.getBlockState(pos).isAir()) {
                    level.setBlockAndUpdate(pos, PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState());
                }
            }
        }
        return target;
    }
}
