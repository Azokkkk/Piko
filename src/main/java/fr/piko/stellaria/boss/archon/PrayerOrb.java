package fr.piko.stellaria.boss.archon;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * L'orbe de priere de l'Archonte : lente, elle suit sa cible pendant 6 secondes au plus, puis s'eteint. Elle fait 6 degats
 * magiques au joueur qu'elle touche.
 * <p>
 * Un coup de joueur la renvoie, comme une boule de feu de Ghast : son type est dans {@code minecraft:redirectable_projectile},
 * et le renvoi vanilla en fait l'orbe de ce joueur, lancee la ou il regarde. Elle file alors tout droit ; si elle touche
 * l'Archonte, elle lui enleve 4 % de ses PV max, credites a ce joueur. Ni explosion, ni feu, et elle ne touche a aucun bloc.
 */
public class PrayerOrb extends AbstractHurtingProjectile implements ItemSupplier {
    /** Vitesse de l'orbe de l'Archonte, en blocs par tick : moins qu'un joueur qui court (0,28). */
    public static final double SPEED = 0.25;
    /** Ticks de vol au plus, avant un renvoi puis de nouveau apres. */
    public static final int LIFETIME = 120;

    private final ItemStack item = new ItemStack(PikoItems.PRAYER_ORB.get());
    /** Ce qu'elle suit tant qu'aucun joueur ne l'a renvoyee ; rien : elle va tout droit. */
    @Nullable
    private UUID targetId;
    @Nullable
    private Entity cachedTarget;
    private int life;

    public PrayerOrb(EntityType<? extends PrayerOrb> type, Level level) {
        super(type, level);
        // la vitesse est tenue a la main tant qu'elle suit sa cible ; le renvoi d'un joueur la relance (onDeflection)
        accelerationPower = 0;
    }

    /** Une orbe de {@code owner}, qui suit {@code target} (rien : tout droit). La position et l'elan sont a donner ensuite. */
    public PrayerOrb(Level level, LivingEntity owner, @Nullable Entity target) {
        this(PikoEntities.PRAYER_ORB.get(), level);
        setOwner(owner);
        if (target != null) {
            targetId = target.getUUID();
            cachedTarget = target;
        }
    }

    /** Renvoyee par un joueur, elle est a lui : elle ne suit plus rien et ne touche plus que les autres. */
    private boolean deflected() {
        return getOwner() instanceof Player;
    }

    @Nullable
    private Entity target() {
        if (cachedTarget != null && !cachedTarget.isRemoved()) {
            return cachedTarget;
        }
        cachedTarget = targetId != null && level() instanceof ServerLevel server ? server.getEntity(targetId) : null;
        return cachedTarget;
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server) {
            // sans proprietaire (l'Archonte ou le joueur partis du niveau), elle s'eteint
            if (++life > LIFETIME || getOwner() == null) {
                fade(server);
                return;
            }
            if (!deflected()) {
                steer();
            }
        }
        super.tick();
    }

    /** Vers le centre de sa cible, a vitesse constante ; sans cible, tout droit. */
    private void steer() {
        Entity target = target();
        Vec3 heading = target != null && target.isAlive() && target.level() == level()
                ? target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter())
                : getDeltaMovement();
        if (heading.lengthSqr() > 1.0E-6) {
            setDeltaMovement(heading.normalize().scale(SPEED));
        }
    }

    /** Celle de l'Archonte ne touche que les joueurs (ni elle ni ses sentinelles) ; renvoyee, tout sauf qui l'a renvoyee. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && (deflected() ? target != getOwner() : target instanceof Player);
    }

    @Override
    protected void onDeflection(@Nullable Entity entity, boolean deflectedByPlayer) {
        super.onDeflection(entity, deflectedByPlayer);
        // renvoyee : un nouveau vol entier
        life = 0;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide) {
            return;
        }
        Entity hit = result.getEntity();
        Entity owner = getOwner();
        if (hit instanceof Archon archon) {
            if (owner instanceof ServerPlayer deflector) {
                archon.hurtByOrb(deflector, this);
            }
        } else {
            hit.hurt(damageSources().indirectMagic(this, owner), Archon.ORB_DAMAGE);
        }
    }

    /** Aucun bloc : ni cible, ni cloche, ni pot casse ; elle s'eteint contre lui. */
    @Override
    protected void onHitBlock(BlockHitResult result) {}

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            fade(server);
        }
    }

    private void fade(ServerLevel server) {
        Vec3 center = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 12, 0.2, 0.2, 0.2, 0.06);
        discard();
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.END_ROD;
    }

    @Override
    public ItemStack getItem() {
        return item;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("life", life);
        if (targetId != null) {
            tag.putUUID("target", targetId);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life = tag.getInt("life");
        targetId = tag.hasUUID("target") ? tag.getUUID("target") : null;
        cachedTarget = null;
    }
}
