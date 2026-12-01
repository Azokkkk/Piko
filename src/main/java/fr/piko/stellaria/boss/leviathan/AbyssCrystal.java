package fr.piko.stellaria.boss.leviathan;

import fr.piko.stellaria.boss.StellariaBoss;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Un cristal de l'abime : il nait sur un socle quand le Leviathan passe sous la moitie de ses PV, et le soigne par un rayon visible
 * ({@link LeviathanCrystals}). Il a {@link VoidLeviathan#CRYSTAL_HEALTH} PV et ne craint que les vrais joueurs : un coup compte quand
 * {@link StellariaBoss#creditedPlayer} y trouve un joueur, comme pour le Leviathan lui-meme ; une machine, un monstre ou un projectile
 * sans tireur ne lui font rien. Il n'a pas de delai entre deux coups. Il se brise sans explosion ni casse de bloc.
 * <p>
 * Lie a un Leviathan par son UUID (comme les sentinelles de l'Archonte), il ne disparait jamais de lui-meme tant que celui-ci le tient
 * pour sien. Toutes les {@link #FOLLOW_STEP} ticks, il cherche son Leviathan a {@link #FOLLOW_RANGE} blocs ou moins : introuvable, mort
 * ou qui ne le compte plus (une sauvegarde, un repos pendant que son chunk etait decharge), il compte, et s'efface apres
 * {@link #FADE_AFTER} ticks. Il est sauve avec son chunk et n'en charge aucun.
 */
public class AbyssCrystal extends Entity {
    /** Il cherche son Leviathan toutes les 20 ticks, et s'efface au bout de 200 ticks sans lui. */
    public static final int FOLLOW_STEP = 20;
    public static final int FADE_AFTER = 200;
    public static final double FOLLOW_RANGE = 64;
    /** Le numero d'entite du Leviathan a qui va le rayon (pour le client) ; -1 : pas de rayon. */
    private static final EntityDataAccessor<Integer> DATA_BEAM = SynchedEntityData.defineId(AbyssCrystal.class, EntityDataSerializers.INT);
    private static final DustParticleOptions SHARDS = new DustParticleOptions(new Vector3f(0.55f, 0.25f, 1f), 1.4f);

    /** Pour la rotation et le va-et-vient du rendu, comme {@code EndCrystal} : chacun part d'un temps different. */
    public int time;
    /** Le Leviathan a qui il est lie ; rien pour un cristal libre. */
    @Nullable
    private UUID boundTo;
    private float health = VoidLeviathan.CRYSTAL_HEALTH;
    /** Ticks passes sans trouver son Leviathan (un multiple de {@link #FOLLOW_STEP}). */
    private int lost;

    public AbyssCrystal(EntityType<? extends AbyssCrystal> type, Level level) {
        super(type, level);
        setNoGravity(true);
        time = random.nextInt(100000);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BEAM, -1);
    }

    /** Le lie au Leviathan {@code leviathan}. */
    public void bindTo(UUID leviathan) {
        boundTo = leviathan;
    }

    @Nullable
    public UUID boundTo() {
        return boundTo;
    }

    public float getHealth() {
        return health;
    }

    /** Le numero d'entite du Leviathan vers qui va son rayon, ou -1 sans rayon. */
    public int beamTarget() {
        return entityData.get(DATA_BEAM);
    }

    void setBeamTarget(int leviathanId) {
        entityData.set(DATA_BEAM, leviathanId);
    }

    @Override
    public void tick() {
        super.tick();
        time++;
        if (level() instanceof ServerLevel server && tickCount % FOLLOW_STEP == 0) {
            follow(server);
        }
    }

    /**
     * Cherche son Leviathan : trouve vivant a 64 blocs ou moins, et qui le compte parmi ses cristaux, son rayon va a lui ; sinon il
     * compte, et s'efface a la fin du delai.
     */
    private void follow(ServerLevel server) {
        VoidLeviathan leviathan = boundTo != null && server.getEntity(boundTo) instanceof VoidLeviathan found ? found : null;
        if (leviathan != null && leviathan.isAlive() && leviathan.distanceToSqr(this) <= FOLLOW_RANGE * FOLLOW_RANGE
                && leviathan.crystals().contains(getUUID())) {
            lost = 0;
            setBeamTarget(leviathan.getId());
            return;
        }
        setBeamTarget(-1);
        lost += FOLLOW_STEP;
        if (lost >= FADE_AFTER) {
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 20, 0.4, 0.6, 0.4, 0.1);
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    /**
     * Un coup credite a un vrai joueur (un faux joueur, un monstre, un projectile sans tireur, un degat sans source : rien) lui enleve
     * {@code amount} PV, sans delai entre deux coups ; a zero, il se brise.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || amount <= 0 || isInvulnerableTo(source)
                || StellariaBoss.creditedPlayer(server, source, position()) == null) {
            return false;
        }
        health -= amount;
        if (health > 0) {
            server.sendParticles(SHARDS, getX(), getY() + 1, getZ(), 8, 0.5, 0.6, 0.5, 0);
            server.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.2f, 0.8f);
        } else {
            shatter(server);
        }
        return true;
    }

    /** Des eclats violets et un son de verre qui casse ; ni explosion ni degat aux blocs, et rien ne tombe. */
    private void shatter(ServerLevel server) {
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 40, 0.6, 0.8, 0.6, 0.2);
        server.sendParticles(SHARDS, getX(), getY() + 1, getZ(), 30, 0.7, 0.9, 0.7, 0);
        server.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5f, 0.7f);
        kill();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (boundTo != null) {
            tag.putUUID("bound_to", boundTo);
        }
        tag.putFloat("health", health);
    }

    /** Un cristal sans PV gardes en a le plein. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        boundTo = tag.hasUUID("bound_to") ? tag.getUUID("bound_to") : null;
        health = tag.contains("health") ? tag.getFloat("health") : VoidLeviathan.CRYSTAL_HEALTH;
    }
}
