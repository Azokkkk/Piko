package fr.piko.stellaria.entity;

import fr.piko.registry.PikoEntities;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tir d'etoile (Gardien, sentinelles, sceptre stellaire). Comme une boule de feu de Ghast, on peut le renvoyer
 * d'un coup d'epee.
 */
public class StarBolt extends Fireball {
    public static final float DAMAGE = 6;
    private float damage = DAMAGE;

    public StarBolt(EntityType<? extends StarBolt> type, Level level) {
        super(type, level);
    }

    public StarBolt(Level level, LivingEntity owner, Vec3 direction) {
        this(level, owner, direction, DAMAGE);
    }

    public StarBolt(Level level, LivingEntity owner, Vec3 direction, float damage) {
        super(PikoEntities.STAR_BOLT.get(), owner, direction, level);
        setItem(new ItemStack(Items.NETHER_STAR));
        this.damage = damage;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (!level().isClientSide && target != getOwner()) {
            target.hurt(damageSources().indirectMagic(this, getOwner()), damage);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 14, 0.2, 0.2, 0.2, 0.12);
            server.playSound(null, getX(), getY(), getZ(), fr.piko.registry.PikoSounds.STAR_BOLT_HIT.get(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 0.8f, 0.9f + random.nextFloat() * 0.2f);
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("damage", damage);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("damage")) {
            damage = tag.getFloat("damage");
        }
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.END_ROD;
    }
}
