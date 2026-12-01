package fr.piko.stellaria.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;

/**
 * Golem de scorie : une masse voutee de blocs de scorie, lente et lourde, qui marche droit sur sa cible et la frappe de ses longs bras. Chaque coup
 * qui touche la projette aussi vers le haut, comme le golem de fer ; le feu, la lave et la cendre ardente ne lui font rien.
 */
public class ScoriaGolem extends Monster {
    /** La projection vers le haut d'un coup qui touche, avant la resistance au recul de la cible (comme le golem de fer). */
    public static final double LIFT = 0.4;
    /** Les sons du golem de fer, plus graves (hauteur multipliee par ce facteur). */
    public static final float PITCH = 0.75f;

    public ScoriaGolem(EntityType<? extends ScoriaGolem> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.FOLLOW_RANGE, 20);
    }

    /**
     * Monster.checkSpawnRules (PathfinderMob) refuse tout lieu ou getWalkTargetValue est negatif, donc en pleine lumiere : un second filtre de
     * lumiere, distinct de celui du placement. Stellaria est toujours a midi, le golem n'y apparaitrait jamais. La lumiere n'entre donc plus en
     * compte ; le sol, le Paisible, la plateforme et le plafond local restent regles par {@link StellariaMonsterRules}.
     */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Le coup vanilla des monstres (degats, recul d'attaque), puis la projection vers le haut du golem de fer, reduite par la resistance au recul. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            double resistance = target instanceof LivingEntity living ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0;
            target.setDeltaMovement(target.getDeltaMovement().add(0, LIFT * Math.max(0, 1 - resistance), 0));
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0f, getVoicePitch());
        }
        return hit;
    }

    // Les sons du golem de fer, plus graves ; il ne dit rien au repos

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * PITCH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 1.0f, PITCH);
    }
}
