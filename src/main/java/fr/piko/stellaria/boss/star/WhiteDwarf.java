package fr.piko.stellaria.boss.star;

import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Une naine blanche : une petite etoile (40 PV) que l'Etoile mourante lance en seconde phase. Elle orbite autour du centre de la Couronne
 * ({@link #ORBIT_RADIUS} blocs, a hauteur d'epee, sans gravite) et ne sort jamais de l'arene. Un joueur peut la tuer : elle rafraichit
 * alors ceux qui sont autour. Sinon, au bout de {@link #LIFETIME} ticks, elle retombe dans l'Etoile : elle la soigne de {@link #HEAL} de
 * ses PV max et declenche une eruption. Elle garde l'identifiant de son Etoile (sauve) ; sans Etoile vivante pendant
 * {@link #ORPHAN_TICKS} ticks de suite, elle disparait. Elle ne casse aucun bloc.
 */
public class WhiteDwarf extends Monster {
    public static final int HEALTH = 40;
    /** Son orbite : 12 blocs de l'axe de la Couronne, 2 blocs plus haut que la tete d'un joueur au sol (a portee d'epee). */
    public static final int ORBIT_RADIUS = 12;
    public static final int ORBIT_HEIGHT = 2;
    /** Elle retombe dans l'Etoile apres 400 ticks et la soigne de 5 % de ses PV max. */
    public static final int LIFETIME = 400;
    public static final float HEAL = 0.05f;
    /** Tuee par un joueur, elle retire 40 de chaleur a chaque joueur a 8 blocs ou moins. */
    public static final float COOL = 40f;
    public static final double COOL_RANGE = 8;
    /** Sans Etoile vivante pendant 200 ticks de suite, elle disparait. */
    public static final int ORPHAN_TICKS = 200;
    /** Un tour en 200 ticks. */
    public static final float ORBIT_STEP = (float) (Math.PI * 2 / 200);

    /** L'Etoile qui l'a lancee, par son identifiant (jamais par reference : l'Etoile peut ne pas etre chargee). */
    @Nullable
    private UUID starId;
    /** Ou elle est sur son orbite, en radians, et ses ticks de vie. */
    private float angle;
    private int age;
    /** Ticks de suite sans Etoile vivante. */
    private int orphanTicks;

    public WhiteDwarf(EntityType<? extends WhiteDwarf> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
        setPersistenceRequired();
    }

    /** 40 PV, rien d'autre : elle ne se bat pas, elle tourne. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH);
    }

    /** Le point de son orbite a l'angle donne : a {@link #ORBIT_RADIUS} blocs de l'axe de la Couronne, a hauteur d'epee. */
    static Vec3 orbitPoint(DyingStar star, float angle) {
        Vec3 axis = Vec3.atBottomCenterOf(star.center());
        return new Vec3(axis.x + Math.cos(angle) * ORBIT_RADIUS, star.arenaFloorY() + 1 + ORBIT_HEIGHT, axis.z + Math.sin(angle) * ORBIT_RADIUS);
    }

    /** Fait naitre une naine en {@code pos}, liee a l'Etoile {@code star} (ou a aucune). */
    public static WhiteDwarf spawn(ServerLevel level, @Nullable UUID star, Vec3 pos, float angle) {
        WhiteDwarf dwarf = PikoEntities.WHITE_DWARF.get().create(level);
        dwarf.starId = star;
        dwarf.angle = angle;
        dwarf.moveTo(pos.x, pos.y, pos.z);
        level.addFreshEntity(dwarf);
        return dwarf;
    }

    @Nullable
    public UUID starId() {
        return starId;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) {
            serverTick(server);
        }
    }

    /** Un pas : l'Etoile cherchee par son identifiant (une table de hachage), l'orbite, puis la retombee. */
    private void serverTick(ServerLevel level) {
        DyingStar star = starId != null && level.getEntity(starId) instanceof DyingStar found && found.isAlive() ? found : null;
        if (star == null) {
            if (++orphanTicks >= ORPHAN_TICKS) {
                discard();
            }
            return;
        }
        orphanTicks = 0;
        age++;
        if (age >= LIFETIME) {
            fall(level, star);
            return;
        }
        angle += ORBIT_STEP;
        Vec3 point = orbitPoint(star, angle);
        setDeltaMovement(point.subtract(position()));
        setPos(point);
        if (age % 4 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 1, 0.2, 0.2, 0.2, 0.01);
        }
    }

    /** Elle retombe dans l'Etoile : soin, eruption, et elle disparait. */
    private void fall(ServerLevel level, DyingStar star) {
        star.heal(HEAL * star.getMaxHealth());
        star.moves().eruption();
        level.sendParticles(ParticleTypes.FLAME, getX(), getY(0.5), getZ(), 20, 0.3, 0.3, 0.3, 0.1);
        discard();
    }

    /**
     * Seuls blessent la naine un vrai joueur (de pres ou par un projectile ou un eclat a son nom : {@link StellariaBoss#creditedPlayer}) et
     * {@code /kill} ; le reste (joueur factice, projectile sans proprietaire, feu, chute, autres monstres) est ignore.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && StellariaBoss.creditedPlayer(server, source, position()) == null) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Tuee par un joueur, elle rafraichit ceux qui sont a {@link #COOL_RANGE} blocs ou moins, par la chaleur de son Etoile. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel server) || starId == null || !(server.getEntity(starId) instanceof DyingStar star)
                || StellariaBoss.creditedPlayer(server, source, position()) == null) {
            return;
        }
        for (ServerPlayer player : server.players()) {
            if (player.isAlive() && !player.isFakePlayer() && player.distanceToSqr(this) <= COOL_RANGE * COOL_RANGE) {
                star.heat().cool(player, COOL);
                server.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY(0.5), player.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
            }
        }
    }

    /** Ni l'eau, ni un joueur, ni un coup ne la deplacent. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (starId != null) {
            tag.putUUID("star", starId);
        }
        tag.putFloat("angle", angle);
        tag.putInt("age", age);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        starId = tag.hasUUID("star") ? tag.getUUID("star") : null;
        angle = tag.getFloat("angle");
        age = tag.getInt("age");
    }
}
