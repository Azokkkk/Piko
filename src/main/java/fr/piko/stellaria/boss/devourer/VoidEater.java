package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.boss.HelperOwner;
import fr.piko.stellaria.boss.StellariaBoss;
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
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Un mangeur du vide : une petite bouche noire de 30 PV que le Devoreur d'etoiles lache en derniere phase ({@link DevourerLastPhase}). Il sort
 * de la gueule avec une proie, un joueur vise, et vole droit vers elle a {@link #SPEED} bloc par tick, sans gravite et a travers tout, comme
 * les autres aides. Quand sa boite, gonflee de {@link #LATCH_REACH}, touche celle de sa proie, il s'accroche : la morsure
 * ({@link #DATA_LATCHED}, envoyee aux clients, et son), puis a chaque tick il se pose au dos de sa proie, et tant qu'il tient, l'attraction
 * de celle-ci double ({@link DevourerPull#EATER_FACTOR}). Pendant ses {@link #WAKE_TICKS} premiers ticks (son eveil), il ne s'accroche pas :
 * on le voit venir avant qu'il touche.
 * <p>
 * Sa proie morte, partie, sortie de l'arene (teleportee loin) ou qui ne se bat plus (revue a chaque tick) : il se decroche et chasse la
 * cible la plus proche dans l'arene, a egalite la premiere dans l'ordre des UUID ; sans personne, il revient flotter pres de la gueule. Il
 * ne prend de degats que d'un joueur que son Devoreur vise, d'un coup, d'un projectile, de Nova ou de Contretemps
 * ({@link StellariaBoss#creditedPlayer}), et de ce qui passe l'invulnerabilite (/kill). Il n'est jamais sauve, ne donne pas d'experience,
 * et disparait des que son Devoreur ne le compte plus parmi ses aides ({@link HelperOwner}) : relache, Devoreur retire ou relu.
 */
public class VoidEater extends Monster {
    public static final int HEALTH = 30;
    /** Il vole a 0,3 bloc par tick. */
    public static final double SPEED = 0.3;
    /** Ses 10 premiers ticks sont son eveil : il ne s'accroche pas. */
    public static final int WAKE_TICKS = 10;
    /** Il s'accroche quand sa boite, gonflee de 0,3 bloc, touche celle de sa proie. */
    public static final double LATCH_REACH = 0.3;
    /** Accroche, il se pose a 0,4 bloc derriere sa proie (le long de son regard), un bloc au-dessus de ses pieds. */
    public static final double BACK = 0.4;
    public static final double RIDE = 1.0;
    /** Sans proie, il flotte a 4 blocs de la gueule (a l'horizontale), a sa hauteur : a moins de 6 blocs du Devoreur. */
    public static final double HOVER = 4.0;
    private static final float BITE_VOLUME = 1.5f;
    /**
     * La duree de sa morsure (son animation JSON), en millisecondes : ici, cote
     * commun ; StarDevourerGeometry la relit d'ici.
     */
    public static final long BITE_MS = 500;
    /** Accroche (la morsure) : envoye aux clients. */
    private static final EntityDataAccessor<Boolean> DATA_LATCHED = SynchedEntityData.defineId(VoidEater.class, EntityDataSerializers.BOOLEAN);

    /** Son Devoreur et sa proie, par leur UUID ; en memoire seulement (il n'est jamais sauve). */
    @Nullable
    private UUID devourer;
    @Nullable
    private UUID prey;
    /** Ses ticks de vie : l'eveil se compte la-dessus. */
    private int age;
    // Animations, cote client (VoidEaterModel) : le vol en boucle, la morsure quand il s'accroche
    public final AnimationState flyAnimation = new AnimationState();
    public final AnimationState biteAnimation = new AnimationState();
    /** Client : il etait accroche au tick d'avant. */
    private boolean wasLatched;

    public VoidEater(EntityType<? extends VoidEater> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    /** 30 PV ; il vole (il ne marche jamais), a 0,3 bloc par tick, et voit a 48 blocs. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, SPEED).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LATCHED, false);
    }

    /**
     * Un mangeur sort de la gueule de {@code devourer}, {@code prey} pour proie : adopte avant d'entrer dans le niveau, puis suivi par la
     * derniere phase. Null s'il n'a pas pu entrer (il n'est alors pas a lui).
     */
    @Nullable
    public static VoidEater spawn(ServerLevel level, StarDevourer devourer, ServerPlayer prey) {
        VoidEater eater = PikoEntities.VOID_EATER.get().create(level);
        if (eater == null) {
            return null;
        }
        Vec3 maw = devourer.maw();
        eater.devourer = devourer.getUUID();
        eater.prey = prey.getUUID();
        eater.moveTo(maw.x, maw.y - eater.getBbHeight() / 2, maw.z, devourer.getYRot(), 0);
        devourer.adopt(eater);
        if (!level.addFreshEntity(eater)) {
            devourer.release(eater);
            return null;
        }
        devourer.lastPhase().track(eater);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, maw.x, maw.y, maw.z, 12, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(ParticleTypes.SQUID_INK, maw.x, maw.y, maw.z, 6, 0.2, 0.2, 0.2, 0.02);
        return eater;
    }

    /** L'UUID de sa proie, ou null s'il n'en a pas (il flotte pres de la gueule). */
    @Nullable
    public UUID prey() {
        return prey;
    }

    /** Il est accroche a sa proie (la morsure). */
    public boolean latched() {
        return entityData.get(DATA_LATCHED);
    }

    /** Son Devoreur, s'il est dans le niveau et le compte encore parmi ses aides ; sinon rien. */
    @Nullable
    private StarDevourer owner(ServerLevel server) {
        return devourer != null && server.getEntity(devourer) instanceof StarDevourer owner && owner.owns(getUUID()) ? owner : null;
    }

    /**
     * Serveur : il disparait des que son Devoreur ne le compte plus, avant tout autre pas. Client : le vol joue en boucle, et la morsure
     * des qu'il s'accroche ({@link #DATA_LATCHED} passe a vrai), jusqu'a la fin de son animation ({@link #BITE_MS}).
     */
    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && !isRemoved() && owner(server) == null) {
            discard();
            return;
        }
        super.tick();
        if (level().isClientSide) {
            flyAnimation.startIfStopped(tickCount);
            boolean latched = latched();
            if (latched && !wasLatched) {
                biteAnimation.start(tickCount);
            }
            wasLatched = latched;
            if (biteAnimation.isStarted() && biteAnimation.getAccumulatedTime() >= BITE_MS) {
                biteAnimation.stop();
            }
        }
    }

    /**
     * Un pas d'IA : sa proie revue (elle doit etre une cible de son Devoreur, et se battre) ou une autre, la plus proche ; puis, sans proie, le
     * retour pres de la gueule ; accroche, le dos de sa proie ; apres son eveil et au contact, l'accroche ; sinon la chasse.
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        StarDevourer owner = owner(server);
        if (owner == null) {
            return;
        }
        age++;
        ServerPlayer target = preyIn(owner);
        if (target == null) {
            setLatched(false);
            target = owner.nearestTarget(this);
            prey = target == null ? null : target.getUUID();
        }
        if (target == null) {
            fly(hoverSpot(owner));
            return;
        }
        if (latched()) {
            ride(target);
            return;
        }
        if (age > WAKE_TICKS && getBoundingBox().inflate(LATCH_REACH).intersects(target.getBoundingBox())) {
            setLatched(true);
            ride(target);
            server.playSound(null, getX(), getY(), getZ(), PikoSounds.STAR_DEVOURER_EATER.get(), SoundSource.HOSTILE, BITE_VOLUME, 1f);
            return;
        }
        // il vise le milieu de sa proie : leurs centres se rejoignent
        fly(target.position().add(0, (target.getBbHeight() - getBbHeight()) / 2, 0));
    }

    /**
     * Sa proie, si elle est encore une cible de son Devoreur et se bat a cet instant ({@link StarDevourer#fights}, qui regarde l'arene : une
     * proie teleportee loin est lachee au tick suivant, comme une proie partie) ; sinon null.
     */
    @Nullable
    private ServerPlayer preyIn(StarDevourer owner) {
        if (prey == null) {
            return null;
        }
        for (ServerPlayer player : owner.targets()) {
            if (player.getUUID().equals(prey)) {
                return owner.fights(player) ? player : null;
            }
        }
        return null;
    }

    private void setLatched(boolean latched) {
        if (latched != latched()) {
            entityData.set(DATA_LATCHED, latched);
        }
    }

    /** Accroche : au dos de {@code target}, tourne comme lui, sans elan. */
    private void ride(ServerPlayer target) {
        Vec3 back = target.position().subtract(target.getLookAngle().scale(BACK)).add(0, RIDE, 0);
        setPos(back.x, back.y, back.z);
        setDeltaMovement(Vec3.ZERO);
        setYRot(target.getYRot());
        setYHeadRot(target.getYRot());
        yBodyRot = target.getYRot();
    }

    /** Ou il flotte sans proie : a {@link #HOVER} blocs de la gueule, du cote ou il est, a la hauteur de la gueule. */
    private Vec3 hoverSpot(StarDevourer owner) {
        Vec3 maw = owner.maw();
        double dx = getX() - maw.x;
        double dz = getZ() - maw.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 1e-3) {
            dx = 1;
            dz = 0;
            flat = 1;
        }
        return new Vec3(maw.x + dx / flat * HOVER, maw.y - getBbHeight() / 2, maw.z + dz / flat * HOVER);
    }

    /** Un pas vers {@code to}, a sa vitesse (il s'y pose s'il en est plus pres), tourne vers ou il va. */
    private void fly(Vec3 to) {
        Vec3 offset = to.subtract(position());
        double distance = offset.length();
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED);
        setDeltaMovement(distance <= speed ? offset : offset.scale(speed / distance));
        if (offset.x * offset.x + offset.z * offset.z > 1e-6) {
            float yaw = (float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90f;
            setYRot(yaw);
            setYHeadRot(yaw);
            yBodyRot = yaw;
        }
    }

    /** Il vole sans frottement ni gravite : il avance exactement de la vitesse que lui donne son pas d'IA. */
    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            move(MoverType.SELF, getDeltaMovement());
        }
    }

    /** Seuls le blessent un joueur que son Devoreur vise et qui se bat, et ce qui passe l'invulnerabilite (/kill). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !byFighter(server, source)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Le vrai joueur a qui revient ce degat (mesure depuis son Devoreur) est une de ses cibles, et se bat a cet instant. */
    private boolean byFighter(ServerLevel server, DamageSource source) {
        StarDevourer owner = owner(server);
        UUID credited = owner == null ? null : StellariaBoss.creditedPlayer(server, source, owner.position());
        if (credited == null) {
            return false;
        }
        for (ServerPlayer player : owner.targets()) {
            if (player.getUUID().equals(credited)) {
                return owner.fights(player);
            }
        }
        return false;
    }

    /** Mort, il lache sa proie tout de suite (son attraction redevient normale). */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        setLatched(false);
    }

    /** Son Devoreur l'oublie quand il quitte le niveau, quelle qu'en soit la raison (mort, /kill, chunk decharge, repos). */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (level() instanceof ServerLevel server && devourer != null && server.getEntity(devourer) instanceof StarDevourer owner) {
            owner.release(this);
        }
    }

    /** Jamais sauve : son Devoreur relu repart sans mangeur. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** Comme son Devoreur, il reste en paisible. */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    /** Ni l'eau, ni un joueur, ni un coup ne le deplacent ; lui ne pousse personne (accroche, il ne repousse pas sa proie). */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public void push(Entity entity) {}

    @Override
    protected void pushEntities() {}

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }
}
