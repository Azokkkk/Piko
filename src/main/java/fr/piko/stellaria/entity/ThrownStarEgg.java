package fr.piko.stellaria.entity;

import fr.piko.registry.StellariaCreatures;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** L'oeuf d'etoile lance : comme l'oeuf (meme eclosion, memes particules), mais les poussins sont des poules astrales. */
public class ThrownStarEgg extends ThrowableItemProjectile {
    private static final EntityDimensions ZERO_SIZED_DIMENSIONS = EntityDimensions.fixed(0.0F, 0.0F);

    public ThrownStarEgg(EntityType<? extends ThrownStarEgg> type, Level level) {
        super(type, level);
    }

    public ThrownStarEgg(Level level, LivingEntity owner) {
        super(StellariaCreatures.STAR_EGG_ENTITY.get(), owner, level);
    }

    public ThrownStarEgg(Level level, double x, double y, double z) {
        super(StellariaCreatures.STAR_EGG_ENTITY.get(), x, y, z, level);
    }

    /** La regle de l'oeuf vanilla : rien, sauf 1 fois sur 8 un poussin, et 1 fois sur 32 de celles-la quatre. */
    public static int hatchCount(RandomSource random) {
        if (random.nextInt(8) != 0) {
            return 0;
        }
        return random.nextInt(32) == 0 ? 4 : 1;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            var particle = new ItemParticleOption(ParticleTypes.ITEM, getItem());
            for (int i = 0; i < 8; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), (random.nextFloat() - 0.5) * 0.08, (random.nextFloat() - 0.5) * 0.08,
                        (random.nextFloat() - 0.5) * 0.08);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        result.getEntity().hurt(damageSources().thrown(this, getOwner()), 0.0F);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            hatch(hatchCount(random));
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    /** Fait eclore ce nombre de poussins astraux a l'endroit de l'oeuf. */
    public void hatch(int count) {
        for (int i = 0; i < count; i++) {
            AstralChicken chick = StellariaCreatures.ASTRAL_CHICKEN.get().create(level());
            if (chick != null) {
                chick.setAge(-24000);
                chick.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
                if (!chick.fudgePositionAfterSizeChange(ZERO_SIZED_DIMENSIONS)) {
                    break;  // comme l'oeuf vanilla : pas de poussin coince dans un plafond
                }
                level().addFreshEntity(chick);
            }
        }
    }

    @Override
    protected Item getDefaultItem() {
        return StellariaCreatures.STAR_EGG.get();
    }
}
