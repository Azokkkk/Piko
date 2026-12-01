package fr.piko.stellaria.entity;

import fr.piko.registry.PikoEntities;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gardien stellaire, le boss de Stellaria. Il tourne autour de sa cible en lancant des tirs d'etoiles (qu'on peut
 * renvoyer). Sous la moitie de sa vie il s'enrage : tirs en eventail, plus rapide, et il appelle des meteorites.
 */
public class StellarGuardian extends Monster {
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(StellarGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final int MAX_METEORITES = 6;
    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.translatable("entity.piko.stellar_guardian"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable
    private BlockPos home;
    private int summonCooldown = 100;
    private int contactCooldown;

    public StellarGuardian(EntityType<? extends StellarGuardian> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 200;
    }

    /** 500 PV, comme le Warden : on arrive dans Stellaria apres le Wither (300 PV), mieux equipe que lui. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENRAGED, false);
    }

    public boolean isEnraged() {
        return entityData.get(ENRAGED);
    }

    public void setHome(BlockPos pos) {
        home = pos.immutable();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new StarBoltGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data) {
        if (home == null) {
            home = blockPosition().below(4);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** Vol : tourne autour de la cible a 7 blocs, 4 blocs au-dessus ; sans cible, plane au-dessus de l'autel. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        double angle = tickCount * (isEnraged() ? 0.045 : 0.03);
        Vec3 anchor;
        if (target != null && target.isAlive()) {
            anchor = target.position().add(Math.cos(angle) * 7, 4.5 + Math.sin(tickCount * 0.05) * 1.5, Math.sin(angle) * 7);
            getLookControl().setLookAt(target, 30, 30);
        } else {
            BlockPos center = home != null ? home : blockPosition();
            anchor = Vec3.atCenterOf(center).add(Math.cos(angle) * 3, 5 + Math.sin(tickCount * 0.05), Math.sin(angle) * 3);
        }
        if (home != null && anchor.distanceToSqr(Vec3.atCenterOf(home)) > 40 * 40) {
            anchor = Vec3.atCenterOf(home).add(0, 6, 0);
        }
        Vec3 toward = anchor.subtract(position());
        if (toward.lengthSqr() > 0.25) {
            setDeltaMovement(getDeltaMovement().scale(0.85).add(toward.normalize().scale(isEnraged() ? 0.075 : 0.05)));
        }
        if (target != null) {
            Vec3 look = target.position().subtract(position());
            setYRot((float) (Math.atan2(look.z, look.x) * 180 / Math.PI) - 90);
            yBodyRot = getYRot();
        }

        if (!isEnraged() && getHealth() < getMaxHealth() / 2) {
            entityData.set(ENRAGED, true);
            level().playSound(null, blockPosition(), fr.piko.registry.PikoSounds.GUARDIAN_AWAKEN.get(), SoundSource.HOSTILE, 1.2f, 1.2f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.2, getZ(), 120, 1, 1, 1, 0.3);
        }
        if (isEnraged() && target != null && --summonCooldown <= 0) {
            summonCooldown = 200;
            summonMeteorites();
        }
        if (target != null && --contactCooldown <= 0 && distanceToSqr(target) < 6) {
            contactCooldown = 20;
            doHurtTarget(target);
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    private void summonMeteorites() {
        ServerLevel server = (ServerLevel) level();
        if (server.getEntitiesOfClass(Meteorite.class, new AABB(blockPosition()).inflate(24)).size() >= MAX_METEORITES) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            Meteorite meteorite = PikoEntities.METEORITE.get().create(server);
            if (meteorite == null) {
                continue;
            }
            meteorite.setSize(2, true);
            meteorite.moveTo(getX() + (random.nextDouble() - 0.5) * 4, getY() - 1, getZ() + (random.nextDouble() - 0.5) * 4,
                    random.nextFloat() * 360, 0);
            meteorite.setTarget(getTarget());
            server.addFreshEntity(meteorite);
            server.sendParticles(ParticleTypes.FLASH, meteorite.getX(), meteorite.getY(), meteorite.getZ(), 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2f, 0.6f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            for (int i = 0; i < (isEnraged() ? 3 : 1); i++) {
                level().addParticle(isEnraged() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD, getRandomX(1.2), getRandomY(),
                        getRandomZ(1.2), 0, 0, 0);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof StarBolt bolt && bolt.getOwner() == this) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AMETHYST_BLOCK_RESONATE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return fr.piko.registry.PikoSounds.GUARDIAN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return fr.piko.registry.PikoSounds.GUARDIAN_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.6f + random.nextFloat() * 0.2f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.putLong("home", home.asLong());
        }
        tag.putBoolean("enraged", isEnraged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("home")) {
            home = BlockPos.of(tag.getLong("home"));
        }
        entityData.set(ENRAGED, tag.getBoolean("enraged"));
        if (hasCustomName()) {
            bossEvent.setName(getDisplayName());
        }
    }

    /** Tir d'etoiles : un toutes les 2 s, trois en eventail toutes les 1,25 s une fois enrage. */
    static final class StarBoltGoal extends Goal {
        private final StellarGuardian guardian;
        private int cooldown = 40;

        StarBoltGoal(StellarGuardian guardian) {
            this.guardian = guardian;
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = guardian.getTarget();
            return target != null && target.isAlive() && guardian.canAttack(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = guardian.getTarget();
            if (target == null || --cooldown > 0 || !guardian.hasLineOfSight(target)) {
                return;
            }
            boolean enraged = guardian.isEnraged();
            cooldown = enraged ? 25 : 40;
            Vec3 eye = guardian.getEyePosition();
            Vec3 aim = target.getEyePosition().subtract(eye).normalize();
            int shots = enraged ? 3 : 1;
            for (int i = 0; i < shots; i++) {
                double spread = (i - (shots - 1) / 2.0) * 0.25;
                Vec3 direction = aim.yRot((float) spread);
                StarBolt bolt = new StarBolt(guardian.level(), guardian, direction);
                bolt.setPos(eye.x + direction.x, eye.y + direction.y - 0.3, eye.z + direction.z);
                guardian.level().addFreshEntity(bolt);
            }
            guardian.playSound(fr.piko.registry.PikoSounds.GUARDIAN_SHOOT.get(), 2f, 1f);
        }
    }
}
