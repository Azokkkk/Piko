package fr.piko.stellaria.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Baleine celeste : immense et paisible, elle nage lentement dans le ciel au-dessus des iles (Y 140 a 215) en
 * chantant. Elle n'attaque pas et ne laisse rien : elle est la pour l'ambiance.
 */
public class SkyWhale extends Mob {
    public static final int MIN_Y = 140, MAX_Y = 215;
    private static final double SPEED = 0.012;
    @Nullable
    private Vec3 destination;
    private int retarget;

    public SkyWhale(EntityType<? extends SkyWhale> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noCulling = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.MOVEMENT_SPEED, 0.1);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (destination == null || --retarget <= 0 || horizontalCollision || verticalCollision || position().distanceToSqr(destination) < 16) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 24 + random.nextDouble() * 40;
            double y = Mth.clamp(getY() + (random.nextDouble() - 0.5) * 24, MIN_Y, MAX_Y);
            destination = new Vec3(getX() + Math.cos(angle) * distance, y, getZ() + Math.sin(angle) * distance);
            retarget = 600;
        }
        Vec3 toward = destination.subtract(position()).normalize();
        setDeltaMovement(getDeltaMovement().scale(0.94).add(toward.scale(SPEED)));
        Vec3 motion = getDeltaMovement();
        if (motion.horizontalDistanceSqr() > 1e-4) {
            float yaw = (float) (Mth.atan2(motion.z, motion.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 1.2f));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(4) == 0) {
            level().addParticle(ParticleTypes.END_ROD, getRandomX(1.5), getY() + random.nextDouble() * 2, getRandomZ(1.5), 0, -0.02, 0);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 160 * 160;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return fr.piko.registry.PikoSounds.WHALE_SONG.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected float getSoundVolume() {
        return 4f;
    }

    @Override
    public float getVoicePitch() {
        return 0.4f + random.nextFloat() * 0.15f;
    }
}
