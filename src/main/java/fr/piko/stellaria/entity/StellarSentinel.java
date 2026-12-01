package fr.piko.stellaria.entity;

import java.util.EnumSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sentinelle stellaire : un cristal volant qui garde les sanctuaires et tire de petites etoiles. Liee a une Archonte (nee de sa
 * priere), elle ne laisse ni butin ni XP et ne disparait pas d'elle-meme : c'est l'Archonte qui la retire. Les objets ajoutes par
 * d'autres mods a sa mort sont retires par {@link fr.piko.stellaria.boss.BossEvents#onDrops}.
 */
public class StellarSentinel extends Monster {
    public static final float BOLT_DAMAGE = 4;
    @Nullable
    private BlockPos home;
    /** L'Archonte a qui elle est liee ; rien pour une sentinelle libre. */
    @Nullable
    private UUID boundTo;

    public StellarSentinel(EntityType<? extends StellarSentinel> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FLYING_SPEED, 0.4);
    }

    /** Apparait en pleine lumiere (generateurs et salles des sanctuaires), sauf en paisible. */
    public static boolean checkSpawnRules(EntityType<StellarSentinel> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                          RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    /**
     * Monster.checkSpawnRules (PathfinderMob) refuse la pleine lumiere par getWalkTargetValue, et les generateurs des sanctuaires, qui ne portent
     * aucune regle propre, passent par lui : sans cette surcharge, la sentinelle n'apparaitrait jamais dans les salles eclairees.
     */
    @Override
    public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level, MobSpawnType reason) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new ShootGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Tourne autour de sa cible a 5 blocs, un peu au-dessus ; sans cible, flotte la ou elle est nee. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) {
            home = blockPosition();
        }
        LivingEntity target = getTarget();
        double angle = tickCount * 0.05 + getId();
        Vec3 anchor = target != null && target.isAlive()
                ? target.position().add(Math.cos(angle) * 5, 2.5 + Math.sin(tickCount * 0.1) * 0.6, Math.sin(angle) * 5)
                : Vec3.atCenterOf(home).add(0, Math.sin(tickCount * 0.06) * 0.6, 0);
        Vec3 toward = anchor.subtract(position());
        if (toward.lengthSqr() > 0.2) {
            setDeltaMovement(getDeltaMovement().scale(0.85).add(toward.normalize().scale(0.04)));
        }
        if (target != null) {
            getLookControl().setLookAt(target, 30, 30);
            Vec3 look = target.position().subtract(position());
            setYRot((float) (Math.atan2(look.z, look.x) * 180 / Math.PI) - 90);
            yBodyRot = getYRot();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.END_ROD, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, -0.01, 0);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof StarBolt bolt && bolt.getOwner() instanceof StellarSentinel) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** La lie a l'Archonte {@code archon}. */
    public void bindTo(UUID archon) {
        boundTo = archon;
    }

    @Nullable
    public UUID boundTo() {
        return boundTo;
    }

    @Override
    protected boolean shouldDropLoot() {
        return boundTo == null && super.shouldDropLoot();
    }

    @Override
    public boolean shouldDropExperience() {
        return boundTo == null && super.shouldDropExperience();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return boundTo == null && super.removeWhenFarAway(distance);
    }

    /** Comme l'Archonte, elle reste en Paisible (le monde de demonstration l'est). */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return boundTo == null && super.shouldDespawnInPeaceful();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (boundTo != null) {
            tag.putUUID("bound_to", boundTo);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        boundTo = tag.hasUUID("bound_to") ? tag.getUUID("bound_to") : null;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    protected SoundEvent getAmbientSound() {
        return fr.piko.registry.PikoSounds.SENTINEL_HUM.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return fr.piko.registry.PikoSounds.SENTINEL_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return fr.piko.registry.PikoSounds.SENTINEL_DEATH.get();
    }

    /** Une petite etoile toutes les 2,5 secondes quand la cible est en vue. */
    static final class ShootGoal extends Goal {
        private final StellarSentinel sentinel;
        private int cooldown = 30;

        ShootGoal(StellarSentinel sentinel) {
            this.sentinel = sentinel;
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = sentinel.getTarget();
            return target != null && target.isAlive() && sentinel.canAttack(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = sentinel.getTarget();
            if (target == null || --cooldown > 0 || !sentinel.hasLineOfSight(target)) {
                return;
            }
            cooldown = 50;
            Vec3 eye = sentinel.getEyePosition();
            Vec3 aim = target.getEyePosition().subtract(eye).normalize();
            StarBolt bolt = new StarBolt(sentinel.level(), sentinel, aim, BOLT_DAMAGE);
            bolt.setPos(eye.x + aim.x * 0.8, eye.y + aim.y * 0.8 - 0.2, eye.z + aim.z * 0.8);
            sentinel.level().addFreshEntity(bolt);
            sentinel.playSound(fr.piko.registry.PikoSounds.SENTINEL_SHOOT.get(), 1f, 1f);
        }
    }
}
