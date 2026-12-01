package fr.piko.stellaria.entity;

import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

/**
 * Rodeur du neant : un felin d'ombre qui chasse les joueurs dans le taillis du vide. Il bondit sur sa cible, la frappe, et rode au hasard
 * sinon. Son corps est presque invisible de loin (voir {@link #bodyAlpha}) : on ne le voit venir que par ses yeux.
 */
public class VoidProwler extends Monster {
    /** L'opacite du corps au loin (8 blocs ou plus) : un fantome. */
    public static final float FAR_ALPHA = 0.12f;
    /** A cette distance (en blocs) ou moins, le corps est entierement visible ; a {@link #FAR_DISTANCE} ou plus, il ne l'est presque plus. */
    public static final double NEAR_DISTANCE = 4;
    public static final double FAR_DISTANCE = 8;

    public VoidProwler(EntityType<? extends VoidProwler> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.FOLLOW_RANGE, 24);
    }

    /** L'opacite du corps a cette distance de l'observateur : 1 a 4 blocs ou moins, 0,12 a 8 blocs ou plus, lineaire entre les deux. */
    public static float bodyAlpha(double distance) {
        if (distance <= NEAR_DISTANCE) {
            return 1;
        }
        if (distance >= FAR_DISTANCE) {
            return FAR_ALPHA;
        }
        return (float) (1 - (distance - NEAR_DISTANCE) / (FAR_DISTANCE - NEAR_DISTANCE) * (1 - FAR_ALPHA));
    }

    /**
     * Monster.checkSpawnRules (PathfinderMob) refuse tout lieu ou getWalkTargetValue est negatif, donc en pleine lumiere : un second filtre de
     * lumiere, distinct de celui du placement. Stellaria est toujours a midi, le rodeur n'y apparaitrait jamais. La lumiere n'entre donc plus en
     * compte ; le sol, le Paisible, la plateforme et le plafond local restent regles par {@link StellariaMonsterRules}.
     */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.4f));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.CAT_HISS, SoundSource.HOSTILE, 1.0f, getVoicePitch());
        }
        return hit;
    }

    // Des sons de chat, plus graves ; il se tait la plupart du temps (le miaulement est rare et discret), et feule en attaquant.

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.7f;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 480;
    }

    @Override
    public void playAmbientSound() {
        playSound(SoundEvents.CAT_AMBIENT, 0.35f, getVoicePitch());
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CAT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CAT_DEATH;
    }
}
