package fr.piko.stellaria.boss.chronarch;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Un echo du Chronarque ({@link EchoTrails}) : la copie fantome d'un joueur, qui rejoue son trajet des {@link EchoTrails#TRACK} derniers
 * ticks. Il apparait au premier point, avec le son {@link PikoSounds#CHRONARCH_ECHO}, et y attend {@link EchoTrails#DELAY} ticks sans
 * toucher personne ; puis, au tick {@code DELAY + n}, il est au n-ieme point (de 1 a 100), tourne vers ou il va. Il disparait au bout du
 * trajet.
 * <p>
 * Pendant qu'il rejoue, sa boite touche celle des joueurs vises par son Chronarque ({@link Chronarch#targets()}) : chacun une fois
 * seulement, {@link EchoTrails#DAMAGE} degats venus du Chronarque, Lenteur II pendant {@link EchoTrails#SLOW_TICKS} ticks si le coup porte,
 * et le joueur est en danger. Un createur ou un spectateur n'est jamais touche.
 * <p>
 * Le joueur dont il rejoue le trajet ({@link #source}) est envoye aux clients : le rendu prend son skin. Sans IA, sans gravite, il traverse
 * tout ; on ne le vise pas, on ne le pousse pas, rien ne le blesse sauf /kill. Il n'est jamais sauve, et disparait des que son Chronarque ne
 * le compte plus parmi ses aides ({@link Chronarch#owns}) ou n'est plus dans le niveau.
 */
public class ChronoEcho extends Mob {
    /** Le joueur dont il rejoue le trajet : le rendu prend son skin. */
    private static final EntityDataAccessor<Optional<UUID>> DATA_SOURCE = SynchedEntityData.defineId(ChronoEcho.class,
            EntityDataSerializers.OPTIONAL_UUID);

    /** Son Chronarque, par son UUID ; en memoire seulement (il n'est jamais sauve). */
    @Nullable
    private UUID chronarch;
    /** Le trajet qu'il rejoue, du plus ancien point au plus recent. */
    private List<Vec3> path = List.of();
    /** Les ticks passes depuis son apparition. */
    private int age;
    /** Les joueurs qu'il a deja touches : un contact par joueur. */
    private final Set<UUID> touched = new HashSet<>();

    public ChronoEcho(EntityType<? extends ChronoEcho> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SOURCE, Optional.empty());
    }

    /**
     * Un echo neuf de ce Chronarque, qui rejoue {@code path} (le trajet du joueur {@code source}) : au premier point, tourne vers le premier pas,
     * a lui avant d'entrer dans le niveau ; s'il n'y entre pas, il le rend. Le son et un peu de lumiere a son apparition. Null si le trajet est
     * vide ou s'il n'a pas pu entrer.
     */
    @Nullable
    public static ChronoEcho spawn(ServerLevel level, Chronarch chronarch, UUID source, List<Vec3> path) {
        if (path.isEmpty()) {
            return null;
        }
        ChronoEcho echo = PikoEntities.ECHO.get().create(level);
        if (echo == null) {
            return null;
        }
        Vec3 start = path.get(0);
        echo.path = List.copyOf(path);
        echo.chronarch = chronarch.getUUID();
        echo.entityData.set(DATA_SOURCE, Optional.of(source));
        echo.moveTo(start.x, start.y, start.z, 0, 0);
        for (Vec3 point : echo.path) {
            if (echo.face(start, point)) {
                break;
            }
        }
        chronarch.adopt(echo);
        if (!level.addFreshEntity(echo)) {
            chronarch.release(echo);
            return null;
        }
        level.playSound(null, start.x, start.y, start.z, PikoSounds.CHRONARCH_ECHO.get(), SoundSource.HOSTILE, 1.5f, 1f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, start.x, start.y + 0.9, start.z, 16, 0.3, 0.6, 0.3, 0.02);
        return echo;
    }

    /** Le joueur dont il rejoue le trajet ; null s'il n'est pas encore connu (un client avant la premiere synchronisation). */
    @Nullable
    public UUID source() {
        return entityData.get(DATA_SOURCE).orElse(null);
    }

    /** Le trajet qu'il rejoue, du plus ancien point au plus recent (serveur seulement : le client ne le recoit pas). */
    public List<Vec3> path() {
        return path;
    }

    /** Son Chronarque, s'il est dans le niveau et le compte encore parmi ses aides ; sinon rien. */
    @Nullable
    private Chronarch owner(ServerLevel server) {
        return chronarch != null && server.getEntity(chronarch) instanceof Chronarch owner && owner.owns(getUUID()) ? owner : null;
    }

    /**
     * Serveur : il disparait si son Chronarque n'est plus la ou ne le compte plus. Sinon il attend {@link EchoTrails#DELAY} ticks au premier
     * point, puis passe d'un point au suivant a chaque tick et touche les joueurs ; apres le dernier point, il disparait.
     */
    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || isRemoved() || !isAlive()) {
            return;
        }
        Chronarch owner = owner(server);
        if (owner == null || path.isEmpty()) {
            discard();
            return;
        }
        age++;
        // au tick DELAY + n, le n-ieme point (n de 1 a la longueur du trajet) ; avant, il attend au premier
        int step = age - EchoTrails.DELAY;
        if (step > path.size()) {
            owner.release(this);
            discard();
            return;
        }
        if (step >= 1) {
            Vec3 to = path.get(step - 1);
            face(position(), to);
            setPos(to.x, to.y, to.z);
            setDeltaMovement(Vec3.ZERO);
            touch(server, owner);
        }
    }

    /**
     * Les joueurs vises dont la boite touche la sienne, qu'il n'a pas encore touches : {@link EchoTrails#DAMAGE} degats du Chronarque, puis, si
     * le coup porte, Lenteur II et le danger. Un contact compte meme si le coup ne porte pas (un bouclier, le temps d'invulnerabilite).
     */
    private void touch(ServerLevel level, Chronarch owner) {
        AABB box = getBoundingBox();
        for (ServerPlayer player : owner.targets()) {
            if (!player.isAlive() || player.level() != level || player.isSpectator() || player.isCreative() || touched.contains(player.getUUID())
                    || !box.intersects(player.getBoundingBox())) {
                continue;
            }
            touched.add(player.getUUID());
            if (player.hurt(damageSources().mobAttack(owner), EchoTrails.DAMAGE)) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, EchoTrails.SLOW_TICKS, EchoTrails.SLOW_LEVEL), owner);
                owner.markEndangered(player);
            }
        }
    }

    /** Tourne vers {@code to} vu de {@code from}, s'ils ne sont pas au meme endroit a l'horizontale. Vrai s'il a tourne. */
    private boolean face(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        if (dx * dx + dz * dz < 1e-6) {
            return false;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        return true;
    }

    /** Son Chronarque l'oublie quand il quitte le niveau, quelle qu'en soit la raison (fin du trajet, /kill, chunk decharge). */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (level() instanceof ServerLevel server && chronarch != null && server.getEntity(chronarch) instanceof Chronarch owner) {
            owner.release(this);
        }
    }

    /** Rien ne le blesse, sauf ce qui passe l'invulnerabilite (/kill). */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && super.hurt(source, amount);
    }

    /** Jamais sauve : un Chronarque relu refait ses trajets, et ses echos ne servent que le temps d'un trajet. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** Un fantome : on ne le vise pas, on ne le frappe pas, les fleches le traversent. */
    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    /** Ni l'eau, ni un joueur, ni une explosion ne le deplacent, et il ne pousse personne. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    protected void pushEntities() {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    /** Les creatures ne le prennent pas pour un ennemi, les potions ne le touchent pas, il ne passe aucun portail et ne se tient pas en laisse. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** Il ne laisse rien (il n'a pas de table de butin). */
    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
