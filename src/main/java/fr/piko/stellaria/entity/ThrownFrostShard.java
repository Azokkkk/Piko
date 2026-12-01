package fr.piko.stellaria.entity;

import fr.piko.registry.StellariaMonsters;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * L'eclat de givre du spectre : 3 degats de projectile puis Lenteur II pendant 3 s a ce qu'il touche, rien d'autre. Un spectre de givre touche
 * ne prend ni degats ni effet. A tout impact il disparait dans un nuage de givre : il ne casse aucun bloc et ne laisse rien a ramasser.
 */
public class ThrownFrostShard extends ThrowableItemProjectile {
    /** Les degats de l'impact sur une entite vivante. */
    public static final float DAMAGE = 3;
    /** La Lenteur II (amplificateur 1) dure 3 s. */
    public static final int SLOWNESS_TICKS = 60;
    /** L'identifiant de l'evenement d'entite qui fait lever le givre a l'impact (celui des boules de neige). */
    private static final byte HIT_EVENT = 3;

    public ThrownFrostShard(EntityType<? extends ThrownFrostShard> type, Level level) {
        super(type, level);
    }

    public ThrownFrostShard(Level level, LivingEntity owner) {
        super(StellariaMonsters.FROST_SHARD_ENTITY.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return StellariaMonsters.FROST_SHARD.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && getDeltaMovement().lengthSqr() > 0.01) {  // une trainee de flocons derriere l'eclat en vol
            level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (target instanceof FrostSpectre || !(target instanceof LivingEntity living)) {
            return;
        }
        LivingEntity owner = getOwner() instanceof LivingEntity shooter ? shooter : null;
        DamageSource source = damageSources().mobProjectile(this, owner);
        if (living.hurt(source, DAMAGE)) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWNESS_TICKS, 1), this);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            level().broadcastEntityEvent(this, HIT_EVENT);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == HIT_EVENT) {
            for (int i = 0; i < 8; i++) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), (random.nextFloat() - 0.5) * 0.12, random.nextFloat() * 0.1,
                        (random.nextFloat() - 0.5) * 0.12);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }
}
