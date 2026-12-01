package fr.piko.stellaria.boss.leviathan;

import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.AbyssLayout;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Le Leviathan du neant, boss de l'Abime : un serpent volant fait d'une tete et de dix anneaux, plus une queue. Les anneaux et la
 * queue sont des {@link LeviathanPart} qui suivent le chemin de la tete ({@link LeviathanBody}), des deux cotes : le client
 * rebatit son corps de la position que lui donnent les paquets. Il tourne au-dessus de l'autel ; son vol et ses attaques
 * (plongee, morsure, souffle, tourbillon) sont dans {@link LeviathanMoves}. Deux phases :
 * <ul>
 * <li>{@link Phase#CALM} : plongee, morsure et souffle ;</li>
 * <li>{@link Phase#DEEP}, sous 50 % de ses PV : quatre cristaux de l'abime naissent sur les socles et le soignent chacun de
 * {@link #CRYSTAL_HEAL} de ses PV max par seconde ({@link LeviathanCrystals}) ; en plus, un tourbillon toutes les
 * {@link #WHIRLPOOL_EVERY} ticks. Au repos ou a sa mort, les cristaux disparaissent.</li>
 * </ul>
 */
public class VoidLeviathan extends StellariaBoss {
    /** Son point d'attache est a 8 blocs au-dessus de l'autel du neant. */
    public static final int HOME_HEIGHT = 8;
    /** Rayon de l'arene autour du point d'attache ; avec la marge du socle, il ne s'eloigne jamais de plus de 40 blocs. */
    public static final int ARENA_RADIUS = 32;
    public static final int REWARD_XP = 400;
    /** Au repos, il tourne a 14 blocs de l'axe de l'autel, 6 blocs au-dessus de lui. */
    public static final int CIRCLE_RADIUS = 14;
    public static final int CIRCLE_HEIGHT = 6;
    /** Blocs par tick en vol. */
    public static final double FLY_SPEED = 0.6;
    /** Evenements d'entite envoyes aux clients : le geste a jouer (rugissement, plongee, morsure, souffle, coup recu). */
    public static final byte EVENT_ROAR = 70, EVENT_DIVE = 71, EVENT_BITE = 72, EVENT_BREATH = 73, EVENT_HURT = 74;
    /** Chaque cristal lie et charge le soigne de cette part de ses PV max par seconde. */
    public static final float CRYSTAL_HEAL = 0.005f;
    /** PV d'un cristal de l'abime. */
    public static final int CRYSTAL_HEALTH = 20;
    /** Un tourbillon toutes les 400 ticks, annonce 30 ticks avant ; il tire pendant 80 ticks, de 0,06 de vitesse a chaque tick. */
    public static final int WHIRLPOOL_EVERY = 400;
    public static final int WHIRLPOOL_WARNING = 30;
    public static final int WHIRLPOOL_TICKS = 80;
    public static final double WHIRLPOOL_PULL = 0.06;
    /** Mort : au tick 15 de deathTime, son corps eteint se brise en etoiles noires et n'est plus dessine. */
    public static final int SHATTER_TICK = 15;
    /** Durees des animations d'un geste (ses animations JSON), en millisecondes. */
    private static final long BITE_MS = 700, BREATH_MS = 1400, ROAR_MS = 1500, DIVE_MS = 1200, HURT_MS = 450;
    /** Les yeux flambent pendant l'annonce d'une plongee, et encore 10 ticks au depart ; ils s'allument en 3 ticks, s'eteignent en 6. */
    private static final int DIVE_FLARE = 10, FLARE_RISE = 3, FLARE_FADE = 6;
    /** Ses etoiles noires : un violet presque noir, quelques-unes d'abyssium. */
    private static final ParticleOptions BLACK_STAR = new DustParticleOptions(new Vector3f(0.06f, 0.03f, 0.14f), 1.6f);
    private static final ParticleOptions VIOLET_STAR = new DustParticleOptions(new Vector3f(0.45f, 0.3f, 0.95f), 1.0f);
    /** La phase est envoyee aux clients : en seconde phase, la ligne de son dos pulse. */
    private static final EntityDataAccessor<Boolean> DATA_DEEP =
            SynchedEntityData.defineId(VoidLeviathan.class, EntityDataSerializers.BOOLEAN);

    public enum Phase { CALM, DEEP }

    /** Le chemin de la tete (un par cote : le serveur et le client batissent le leur). */
    private final LeviathanBody body = new LeviathanBody();
    /** Les dix anneaux, puis la queue. */
    private final LeviathanPart[] parts = new LeviathanPart[LeviathanBody.RINGS + 1];
    private final LeviathanMoves moves = new LeviathanMoves(this);
    private final LeviathanCrystals crystals = new LeviathanCrystals(this);
    // Animations, cote client (LeviathanModel) : la nage tourne tant qu'il vit, les gestes a leur evenement ; la mort suit deathTime
    public final AnimationState swimAnimation = new AnimationState();
    public final AnimationState biteAnimation = new AnimationState();
    public final AnimationState breathAnimation = new AnimationState();
    public final AnimationState roarAnimation = new AnimationState();
    public final AnimationState diveAnimation = new AnimationState();
    public final AnimationState hurtAnimation = new AnimationState();
    /** Client : les yeux flambent entre ces deux ticks (l'annonce d'une plongee). */
    private int flareStart, flareEnd;

    public VoidLeviathan(EntityType<? extends VoidLeviathan> type, Level level) {
        super(type, level);
        noPhysics = true;
        // long de 17 blocs : il est dessine meme quand sa boite (celle de la tete) est hors de vue
        noCulling = true;
        for (int i = 0; i < parts.length; i++) {
            parts[i] = new LeviathanPart(this, i);
        }
        // comme le dragon (MC-158205) : son numero et ceux de ses onze parties sont reserves d'un coup dans le compteur d'entites. Ceux
        // pris a la creation (le sien, puis un par partie) ne sont pas surs de se suivre : la generation du monde cree des entites sur
        // d'autres fils (les animaux des chunks) et peut en glisser entre eux ; les renumeroter sans reserver donnerait a une partie le
        // numero d'une autre entite, que getEntityOrPart rendrait a la place de l'anneau
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        // il pique et il monte : le regard n'est pas remis a plat a chaque tick
        lookControl = new LookControl(this) {
            @Override
            protected boolean resetXRotOnTick() {
                return false;
            }
        };
    }

    /** 1 200 PV avant le bonus du groupe, armure 12. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1200).add(Attributes.ARMOR, 12)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.FLYING_SPEED, 0.6);
    }

    /** Son vol et ses attaques : les tests et la seconde phase y font appel. */
    public LeviathanMoves moves() {
        return moves;
    }

    public Phase phase() {
        return entityData.get(DATA_DEEP) ? Phase.DEEP : Phase.CALM;
    }

    private void setPhase(Phase phase) {
        entityData.set(DATA_DEEP, phase == Phase.DEEP);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DEEP, false);
    }

    /** Les UUID de ses cristaux de l'abime, charges ou non (gardes en NBT) : vide en premiere phase. */
    public Set<UUID> crystals() {
        return crystals.ids();
    }

    /** Ses cristaux de l'abime que le niveau a charges, vivants. */
    public List<AbyssCrystal> loadedCrystals() {
        return crystals.loaded();
    }

    /** Le bloc de l'autel du neant, 8 blocs sous son point d'attache. */
    public BlockPos altar() {
        return home().below(HOME_HEIGHT);
    }

    @Override
    protected int arenaRadius() {
        return ARENA_RADIUS;
    }

    // l'arene et la recompense sont publiques (le socle les garde protegees) : les tests les lisent

    /** Le sol de l'arene est la plateforme sous l'autel. */
    @Override
    public int arenaFloorY() {
        return altar().getY() - 1;
    }

    /** Trois blocs au sud de l'autel, sur la plateforme centrale. */
    @Override
    public BlockPos returnPoint() {
        return AbyssLayout.returnPoint(altar());
    }

    /** Le coeur du neant et le trophee du Leviathan. */
    @Override
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> rewardTable() {
        return fr.piko.api.boss.PikoBossRewards.VOID_LEVIATHAN;
    }

    @Override
    protected int rewardXp() {
        return REWARD_XP;
    }

    @Override
    protected String advancement() {
        return "void_leviathan";
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.PURPLE;
    }

    @Override
    public Holder<SoundEvent> music() {
        return PikoSounds.MUSIC_LEVIATHAN;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return PikoSounds.LEVIATHAN_AMBIENT.get();
    }

    /** Sa voix dure 3 s : un grondement toutes les dix secondes environ, pas plus. */
    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    /** Un coup accepte qui ne le tue pas le fait tressaillir (animation, comme l'Archonte). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive()) {
            level().broadcastEntityEvent(this, EVENT_HURT);
        }
        return hurt;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return PikoSounds.LEVIATHAN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PikoSounds.LEVIATHAN_DEATH.get();
    }

    // ------------------------------------------------------------------------------------------------ corps

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    /**
     * Les parties ont les numeros qui suivent le sien : sur le serveur, la plage reservee a la creation ; sur le client, {@code
     * recreateFromPacket} lui donne celui du serveur par ici, et elles le suivent. Le client vise une partie par ce numero.
     */
    @Override
    public void setId(int id) {
        super.setId(id);
        numberParts();
    }

    /** Numero du Leviathan + 1 + son rang : le meme calcul des deux cotes. */
    private void numberParts() {
        for (int i = 0; i < parts.length; i++) {
            parts[i].setId(getId() + 1 + i);
        }
    }

    /** Les parties naissent sur la tete : le premier tick les met sur le chemin, sans les tirer depuis l'origine du monde. */
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        for (LeviathanPart part : parts) {
            part.setPos(position());
            part.setOldPosAndRot();
        }
    }

    /**
     * Des deux cotes : la tete est notee sur le chemin, puis chaque partie va a son segment, en gardant sa place d'avant pour
     * l'affichage (comme le dragon).
     */
    @Override
    public void aiStep() {
        super.aiStep();
        body.push(position());
        for (int i = 0; i < parts.length; i++) {
            parts[i].setOldPosAndRot();
            parts[i].setPos(body.segment(i));
        }
        if (level() instanceof ServerLevel server && isAlive()) {
            tickPhase(server);
        }
    }

    /**
     * Sous la moitie de ses PV (pas au repos, ou il reprendrait sa seconde phase seul), il passe en seconde phase : ses cristaux naissent.
     * Dedans, ses cristaux le soignent toutes les {@link LeviathanCrystals#STEP} ticks. Dans {@code aiStep} : sans IA aussi.
     */
    private void tickPhase(ServerLevel server) {
        if (phase() == Phase.CALM && !isResting() && getHealth() < getMaxHealth() / 2) {
            setPhase(Phase.DEEP);
            crystals.raise(server);
        } else if (phase() == Phase.DEEP && tickCount % LeviathanCrystals.STEP == 0) {
            crystals.heal(server);
        }
    }

    /** Au repos : plus de cristaux, retour a la premiere phase. */
    @Override
    protected void resetPhase() {
        crystals.dismiss();
        setPhase(Phase.CALM);
        moves.calm();
    }

    /** A sa mort, ses cristaux disparaissent avec lui. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel) {
            crystals.dismiss();
        }
    }

    /** Detruit (tue, efface), il emporte ses cristaux ; decharge avec son chunk, non : ils sont sauves avec le leur. */
    @Override
    public void remove(RemovalReason reason) {
        boolean first = !isRemoved();
        super.remove(reason);
        if (first && reason.shouldDestroy() && level() instanceof ServerLevel) {
            crystals.dismiss();
        }
    }

    /** Ses nuages de souffle disparaissent avec lui. */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        moves.dismiss();
    }

    /** Son vol et ses attaques : un pas par tick (le serveur seul, ou le Leviathan decide). */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (level() instanceof ServerLevel server) {
            moves.tick(server);
        }
    }

    // ------------------------------------------------------------------------------------------------ poussees

    /** Ni l'eau, ni un ventilateur de Create, ni un joueur ne le deplacent : l'Archonte, elle, se laissait pousser. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    // ------------------------------------------------------------------------------------------------ animations (client)

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            updateAnimations();
        }
    }

    /** La nage tant qu'il vit ; les gestes s'arretent a leur fin ; a sa mort, le corps se brise. */
    private void updateAnimations() {
        stopAfter(biteAnimation, BITE_MS);
        stopAfter(breathAnimation, BREATH_MS);
        stopAfter(roarAnimation, ROAR_MS);
        stopAfter(diveAnimation, DIVE_MS);
        stopAfter(hurtAnimation, HURT_MS);
        swimAnimation.animateWhen(isAlive(), tickCount);
        if (deathTime == SHATTER_TICK) {
            shatter();
        }
    }

    private static void stopAfter(AnimationState state, long millis) {
        if (state.isStarted() && state.getAccumulatedTime() >= millis) {
            state.stop();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            // le rugissement ouvre l'annonce d'une plongee : les yeux flambent tout du long
            case EVENT_ROAR -> {
                startGesture(roarAnimation);
                flareEyes(LeviathanMoves.DIVE_WARNING);
            }
            // fin de l'annonce, il plonge : les yeux brillent encore un peu
            case EVENT_DIVE -> {
                startGesture(diveAnimation);
                flareEyes(DIVE_FLARE);
            }
            case EVENT_BITE -> startGesture(biteAnimation);
            case EVENT_BREATH -> startGesture(breathAnimation);
            // un coup recu se superpose aux gestes, sans redemarrer tant qu'il joue (comme l'Archonte)
            case EVENT_HURT -> hurtAnimation.startIfStopped(tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Morsure, souffle, rugissement et plongee se remplacent : le modele additionne les animations qui jouent. */
    private void startGesture(AnimationState gesture) {
        for (AnimationState other : List.of(biteAnimation, breathAnimation, roarAnimation, diveAnimation)) {
            if (other != gesture) {
                other.stop();
            }
        }
        gesture.start(tickCount);
    }

    /** Les yeux flambent pendant {@code ticks} ticks ; deja allumes, ils le restent sans se rallumer. */
    private void flareEyes(int ticks) {
        if (eyeFlare(0) <= 0) {
            flareStart = tickCount;
        }
        flareEnd = Math.max(flareEnd, tickCount + ticks);
    }

    /** Client : l'eclat en plus des yeux, de 0 a 1 (ils s'allument en quelques ticks et s'eteignent doucement). */
    public float eyeFlare(float partialTick) {
        float now = tickCount + partialTick;
        return Mth.clamp((now - flareStart) / FLARE_RISE, 0, 1) * Mth.clamp((flareEnd - now) / FLARE_FADE, 0, 1);
    }

    /** Mort : la tete, chaque anneau et la queue se brisent en etoiles noires (il ne reste que des particules). */
    private void shatter() {
        stars(position().add(0, 1, 0), 1.1f, 18);
        for (int i = 0; i < parts.length; i++) {
            float scale = LeviathanBody.scale(i);
            stars(parts[i].position().add(0, LeviathanPart.BASE_SIZE * scale / 2, 0), scale, 6 + Math.round(10 * scale));
        }
    }

    private void stars(Vec3 center, float size, int count) {
        double spread = 0.35 * size;
        for (int i = 0; i < count; i++) {
            double dx = random.nextGaussian() * spread, dy = random.nextGaussian() * spread, dz = random.nextGaussian() * spread;
            ParticleOptions star = i % 5 == 0 ? VIOLET_STAR : i % 3 == 0 ? ParticleTypes.SQUID_INK : BLACK_STAR;
            level().addParticle(star, center.x + dx, center.y + dy, center.z + dz, dx * 0.12, dy * 0.12 + 0.02, dz * 0.12);
        }
    }

    // ------------------------------------------------------------------------------------------------ sauvegarde

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("phase", phase().name().toLowerCase(Locale.ROOT));
        crystals.save(tag);
    }

    /** Une ancienne sauvegarde n'a ni phase ni cristaux : il se relit en premiere phase, sans cristal. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhase(Phase.CALM);
        for (Phase candidate : Phase.values()) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(tag.getString("phase"))) {
                setPhase(candidate);
            }
        }
        crystals.load(tag);
    }
}
