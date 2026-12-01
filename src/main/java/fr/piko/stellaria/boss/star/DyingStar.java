package fr.piko.stellaria.boss.star;

import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * L'Etoile mourante, boss de la Couronne celeste : une etoile de 4,5 blocs de cote qui flotte au-dessus de l'anneau. Elle derive
 * (un nouveau point toutes les {@link #DRIFT_EVERY} ticks, a 14 blocs ou moins du centre, de 3 a 6 blocs au-dessus du sol de
 * l'arene) et garde sa {@link Phase}, envoyee aux clients et sauvee. Ses attaques sont dans {@link StarMoves}, sa chaleur dans {@link StarHeat} ; ses phases viennent des taches suivantes.
 * Sa recompense : le trophee de la table de butin, et la relique Nova ({@link #withRelic}).
 * Cote client, elle garde ses animations (DyingStarModel) : la pulsation tant qu'elle vit, chaque geste a son evenement d'entite,
 * la mort sur deathTime ; et l'etat de ses anneaux (leur horloge, plus rapide pendant la gravite, et leur resserrement).
 */
public class DyingStar extends StellariaBoss {
    /** Son point d'attache est a 4 blocs au-dessus du centre de la Couronne, la ou elle surgit. */
    public static final int HOME_HEIGHT = 4;
    /** Rayon de l'arene autour du centre : celui de l'anneau. */
    public static final int ARENA_RADIUS = 16;
    public static final int REWARD_XP = 1000;
    /** Elle ne s'eloigne jamais de plus de 16 blocs du centre. */
    public static final int MAX_DRIFT = 16;
    /** Sa hauteur, mesuree a ses pieds depuis le sol de l'arene : de 3 a 6 blocs (au plus bas, son dessous est a 2 blocs de l'anneau, a portee d'epee). */
    public static final int MIN_HEIGHT = 3;
    public static final int MAX_HEIGHT = 6;
    /** Un nouveau point de derive toutes les 60 ticks, a 14 blocs ou moins du centre, a 0,15 bloc par tick. */
    public static final int DRIFT_EVERY = 60;
    public static final int DRIFT_RADIUS = 14;
    public static final double DRIFT_SPEED = 0.15;
    /** Les cibles se rafraichissent toutes les 20 ticks, la chaleur et la ligne de vue se calculent toutes les 10. */
    public static final int TARGET_EVERY = 20;
    public static final int HEAT_EVERY = 10;
    /** Evenements d'entite envoyes aux clients : le geste a jouer (eruption, taches, naines, gravite, charge, eclat), apres ceux du Leviathan. */
    public static final byte EVENT_ERUPTION = 75, EVENT_SUNSPOTS = 76, EVENT_DWARFS = 77, EVENT_GRAVITY = 78, EVENT_CHARGE = 79,
            EVENT_BLAST = 80;
    /** Durees des animations d'un geste (ses animations JSON), en millisecondes. */
    static final long ERUPTION_MS = 1500, SUNSPOTS_MS = 1700, DWARFS_MS = 1800, GRAVITY_MS = 4500, CHARGE_MS = 8000, BLAST_MS = 1200,
            EXHAUST_MS = 10000;
    /**
     * Les anneaux, cote client : leur horloge avance 3 fois plus vite pendant la gravite, 1,2 fois en phase des naines, 1,4 fois en
     * supernova, et 0,4 fois epuisee ; la vitesse et le resserrement changent en douceur (cette part de l'ecart par tick).
     */
    private static final float GRAVITY_BOOST = 3, DWARFS_BOOST = 1.2f, SUPERNOVA_BOOST = 1.4f, EXHAUSTED_BOOST = 0.4f, BOOST_EASE = 0.12f,
            TIGHTEN_EASE = 0.15f;
    /** L'eclat la blanchit pendant 12 ticks ; l'epuisement s'installe en 10 ticks et s'en va sur ses 30 derniers. */
    private static final int FLASH_TICKS = 12, EXHAUST_RISE = 10, EXHAUST_FADE = 30;
    /** La phase est envoyee aux clients (son aspect en depend). */
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(DyingStar.class, EntityDataSerializers.INT);

    /** L'etat de la gravite (annonce, tirage) est envoye aux clients, pas sauve. */
    private static final EntityDataAccessor<Integer> DATA_GRAVITY = SynchedEntityData.defineId(DyingStar.class, EntityDataSerializers.INT);

    /** Les ticks de charge de la supernova qui restent (0 : elle ne charge pas), envoyes aux clients (elle se resserre et blanchit), pas sauves ici. */
    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(DyingStar.class, EntityDataSerializers.INT);

    /** Premiere phase, de 100 a 60 % des PV ; naines, de 60 a 25 % ; supernova, sous 25 %. */
    public enum Phase { BURNING, DWARFS, SUPERNOVA }

    /** Le point de derive du moment, absent avant le premier tick. Pas sauve : elle en choisit un autre a son retour. */
    @Nullable
    private Vec3 driftTarget;

    /** La chaleur des joueurs vises. */
    private final StarHeat heat = new StarHeat(this);
    /** Ses attaques. */
    private final StarMoves moves = new StarMoves(this);
    /** Les joueurs vises, rafraichis toutes les {@link #TARGET_EVERY} ticks (jamais cherches dans le niveau entre-temps). */
    private List<ServerPlayer> targets = List.of();
    /**
     * La liste a ete cherchee depuis que l'Etoile est entree dans le niveau (ou depuis son repos). Pas sauve : apres un chargement, ses
     * ticks repartent de zero et elle cherche ses cibles des son premier pas, avant celui de la chaleur (au 10e tick), qui sinon
     * effacerait la chaleur relue de tous ses joueurs.
     */
    private boolean targetsFound;
    /** Pour les tests : prevenu de chaque geste annonce aux clients. */
    @Nullable
    private Consumer<Byte> gestureListener;
    // Animations, cote client (DyingStarModel) : la pulsation tant qu'elle vit, les gestes a leur evenement ; la mort suit deathTime
    public final AnimationState pulseAnimation = new AnimationState();
    public final AnimationState eruptionAnimation = new AnimationState();
    public final AnimationState sunspotsAnimation = new AnimationState();
    public final AnimationState dwarfsAnimation = new AnimationState();
    public final AnimationState gravityAnimation = new AnimationState();
    public final AnimationState chargeAnimation = new AnimationState();
    public final AnimationState blastAnimation = new AnimationState();
    public final AnimationState exhaustAnimation = new AnimationState();
    /** Client : l'horloge des anneaux (en ticks, plus ou moins vite que le temps) et sa valeur au tick d'avant, son pas du moment. */
    private double ringClock, ringClockO;
    private float ringBoost = 1;
    /** Client : le resserrement des anneaux par la gravite (0 au repos, 1 serres), et sa valeur au tick d'avant. */
    private float tighten, tightenO;
    /** Client : le tick du dernier eclat (l'epuisement en part) ; loin dans le passe tant qu'il n'y en a pas eu. */
    private int blastTick = -10 * StarSupernova.EXHAUST;
    /** Client : elle chargeait au tick d'avant. */
    private boolean wasCharging;

    public DyingStar(EntityType<? extends DyingStar> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** 3 000 PV avant le bonus du groupe, armure 16. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3000).add(Attributes.ARMOR, 16)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.FLYING_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.BURNING.ordinal());
        builder.define(DATA_GRAVITY, Gravity.NONE.ordinal());
        builder.define(DATA_CHARGE, 0);
    }

    /** Les ticks de charge de la supernova qui restent, 0 hors charge. */
    public int chargeLeft() {
        return entityData.get(DATA_CHARGE);
    }

    /** Elle charge sa supernova. */
    public boolean charging() {
        return chargeLeft() > 0;
    }

    void setCharge(int ticks) {
        if (ticks != chargeLeft()) {
            entityData.set(DATA_CHARGE, ticks);
        }
    }

    /** La phase d'apres la part de PV restante : sous 25 %, la supernova ; sous 60 %, les naines ; sinon la premiere. */
    public static Phase phaseFor(float healthRatio) {
        if (healthRatio < 0.25f) {
            return Phase.SUPERNOVA;
        }
        return healthRatio < 0.60f ? Phase.DWARFS : Phase.BURNING;
    }

    /** L'etat de la gravite, envoye aux clients : leurs anneaux s'accelerent pendant l'annonce. */
    public enum Gravity { NONE, WARNING, PULL }

    public Gravity gravity() {
        Gravity[] states = Gravity.values();
        return states[Math.floorMod(entityData.get(DATA_GRAVITY), states.length)];
    }

    void setGravity(Gravity state) {
        if (state != gravity()) {
            entityData.set(DATA_GRAVITY, state.ordinal());
        }
    }

    public Phase phase() {
        Phase[] phases = Phase.values();
        return phases[Math.floorMod(entityData.get(DATA_PHASE), phases.length)];
    }

    public void setPhase(Phase phase) {
        entityData.set(DATA_PHASE, phase.ordinal());
    }

    /** Le milieu de l'anneau de la Couronne, 4 blocs sous son point d'attache. */
    public BlockPos center() {
        return home().below(HOME_HEIGHT);
    }

    @Override
    protected int arenaRadius() {
        return ARENA_RADIUS;
    }

    /** L'Etoile garde son arene : pas de construction ni d'explosion, objets tombes rendus. */
    @Override
    protected boolean guardsArena() {
        return true;
    }

    // l'arene et la recompense sont publiques (le socle les garde protegees) : les tests les lisent

    /** Le sol de l'arene est le dessus de l'anneau. */
    @Override
    public int arenaFloorY() {
        return center().getY();
    }

    /** Trois blocs a l'est du socle de la Couronne. */
    @Override
    public BlockPos returnPoint() {
        return CrownLayout.returnPoint(center());
    }

    /** Le trophee de l'Etoile, puis la relique Nova (premiere victoire, ensuite une fois sur cinq). */
    @Override
    public ResourceKey<LootTable> rewardTable() {
        return PikoBossRewards.DYING_STAR;
    }

    @Override
    public List<ItemStack> rollRewards(ServerPlayer player) {
        return withRelic(super.rollRewards(player), player, Relics.item(Relic.NOVA));
    }

    @Override
    protected int rewardXp() {
        return REWARD_XP;
    }

    @Override
    protected String advancement() {
        return "dying_star";
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.RED;
    }

    @Override
    public Holder<SoundEvent> music() {
        return PikoSounds.MUSIC_DYING_STAR;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PikoSounds.STAR_DEATH.get();
    }

    /** Un nouveau point de derive toutes les 60 ticks, et un pas vers lui a chaque tick (le serveur seul). */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (driftTarget == null || tickCount % DRIFT_EVERY == 0) {
            driftTarget = pickDriftTarget();
        }
        // pendant la charge, elle revient a son point d'attache et y reste
        Vec3 goal = charging() ? Vec3.atBottomCenterOf(home()) : driftTarget;
        Vec3 way = goal.subtract(position());
        double length = way.length();
        setDeltaMovement(length <= DRIFT_SPEED ? way : way.scale(DRIFT_SPEED / length));
        if (level() instanceof ServerLevel server && !isResting()) {
            if (!targetsFound || tickCount % TARGET_EVERY == 0) {
                refreshTargets(server);
            }
            if (tickCount % HEAT_EVERY == 0) {
                heat.tick(server, this, targets, HEAT_EVERY);
            }
            Phase wanted = phaseFor(getHealth() / getMaxHealth());
            if (wanted != phase()) {
                setPhase(wanted);
                moves.phaseChanged(wanted);
            }
            moves.tick(server);
        }
    }

    /** Ses attaques. */
    public StarMoves moves() {
        return moves;
    }

    /** La chaleur des joueurs. */
    public StarHeat heat() {
        return heat;
    }

    /**
     * Les joueurs vises : vivants, ni creatifs ni spectateurs, ni machines, a 48 blocs ou moins (les participants y sont compris). Rafraichie
     * toutes les {@link #TARGET_EVERY} ticks ; les attaques et la chaleur travaillent sur elle.
     */
    public List<ServerPlayer> targets() {
        return targets;
    }

    private void refreshTargets(ServerLevel level) {
        List<ServerPlayer> found = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.isFakePlayer()
                    && player.distanceToSqr(this) <= (double) ARENA_RANGE * ARENA_RANGE) {
                found.add(player);
            }
        }
        targets = List.copyOf(found);
        targetsFound = true;
    }

    /** Au repos, les cibles et la chaleur repartent de zero. */
    @Override
    protected void resetPhase() {
        super.resetPhase();
        setPhase(Phase.BURNING);
        targets = List.of();
        targetsFound = false;
        moves.stop();
        if (level() instanceof ServerLevel server) {
            heat.release(server);
        } else {
            heat.reset();
        }
    }

    /** A sa mort, les jauges se cachent. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel server) {
            targets = List.of();
            moves.stop();
            heat.release(server);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (level() instanceof ServerLevel server) {
            heat.release(server);
        }
    }

    // ------------------------------------------------------------------------------------------------ gestes et animations

    /** Annonce un geste aux clients qui la voient (ils jouent son animation) ; serveur seulement. */
    void gesture(byte event) {
        level().broadcastEntityEvent(this, event);
        if (gestureListener != null) {
            gestureListener.accept(event);
        }
    }

    /** Pour les tests : prevenu de chaque geste annonce (en plus du paquet) ; null pour ne plus l'etre. */
    public void onGesture(@Nullable Consumer<Byte> listener) {
        gestureListener = listener;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            updateAnimations();
        }
    }

    /** La pulsation tant qu'elle vit ; les gestes s'arretent a leur fin ; l'horloge et le resserrement des anneaux avancent. */
    private void updateAnimations() {
        stopAfter(eruptionAnimation, ERUPTION_MS);
        stopAfter(sunspotsAnimation, SUNSPOTS_MS);
        stopAfter(dwarfsAnimation, DWARFS_MS);
        stopAfter(gravityAnimation, GRAVITY_MS);
        stopAfter(blastAnimation, BLAST_MS);
        stopAfter(exhaustAnimation, EXHAUST_MS);
        pulseAnimation.animateWhen(isAlive(), tickCount);
        // la charge suit aussi l'etat envoye : un client arrive en pleine charge la voit au bon moment ; finie sans eclat (elle a ete
        // soignee), elle s'arrete
        boolean charging = charging();
        if (charging && !chargeAnimation.isStarted()) {
            chargeAnimation.start(tickCount - (StarSupernova.CHARGE - chargeLeft()));
        } else if (wasCharging && !charging) {
            chargeAnimation.stop();
        }
        wasCharging = charging;
        boolean pulling = gravity() != Gravity.NONE;
        float boost = pulling ? GRAVITY_BOOST : switch (phase()) {
            case BURNING -> 1;
            case DWARFS -> DWARFS_BOOST;
            case SUPERNOVA -> SUPERNOVA_BOOST;
        };
        if (exhaustion(0) > 0) {
            boost *= EXHAUSTED_BOOST;
        }
        ringBoost += (boost - ringBoost) * BOOST_EASE;
        ringClockO = ringClock;
        ringClock += ringBoost;
        tightenO = tighten;
        tighten += ((pulling ? 1 : 0) - tighten) * TIGHTEN_EASE;
    }

    private static void stopAfter(AnimationState state, long millis) {
        if (state.isStarted() && state.getAccumulatedTime() >= millis) {
            state.stop();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_ERUPTION -> startGesture(eruptionAnimation);
            case EVENT_SUNSPOTS -> startGesture(sunspotsAnimation);
            case EVENT_DWARFS -> startGesture(dwarfsAnimation);
            // la gravite tient ses anneaux, pas son corps : elle s'ajoute aux gestes
            case EVENT_GRAVITY -> gravityAnimation.start(tickCount);
            // la charge arrete tout le reste : elle se resserre seule
            case EVENT_CHARGE -> {
                stopAll();
                chargeAnimation.start(tickCount);
            }
            // l'eclat part de la pose de fin de charge ; l'epuisement commence avec lui
            case EVENT_BLAST -> {
                stopAll();
                blastAnimation.start(tickCount);
                exhaustAnimation.start(tickCount);
                blastTick = tickCount;
            }
            default -> super.handleEntityEvent(id);
        }
    }

    /** Eruption, taches et naissance des naines se remplacent : le modele additionne les animations qui jouent. */
    private void startGesture(AnimationState gesture) {
        for (AnimationState other : List.of(eruptionAnimation, sunspotsAnimation, dwarfsAnimation)) {
            if (other != gesture) {
                other.stop();
            }
        }
        gesture.start(tickCount);
    }

    /** Tous les gestes s'arretent (la pulsation continue). */
    private void stopAll() {
        for (AnimationState state : List.of(eruptionAnimation, sunspotsAnimation, dwarfsAnimation, gravityAnimation, chargeAnimation,
                blastAnimation, exhaustAnimation)) {
            state.stop();
        }
    }

    /** Client : la part de la charge deja faite, de 0 a 1 (0 hors charge) ; elle retrecit et blanchit d'autant. */
    public float chargeProgress(float partialTick) {
        int left = chargeLeft();
        return left <= 0 ? 0 : Mth.clamp((StarSupernova.CHARGE - left + partialTick) / StarSupernova.CHARGE, 0, 1);
    }

    /**
     * Client : l'epuisement apres un eclat, de 0 a 1, pendant {@link StarSupernova#EXHAUST} ticks (il s'installe puis s'en va en
     * douceur) : sa lueur baisse de moitie, ses anneaux pendent et ralentissent.
     */
    public float exhaustion(float partialTick) {
        float elapsed = tickCount + partialTick - blastTick;
        if (elapsed < 0 || elapsed >= StarSupernova.EXHAUST) {
            return 0;
        }
        return Math.min(Math.min(1, elapsed / EXHAUST_RISE), (StarSupernova.EXHAUST - elapsed) / EXHAUST_FADE);
    }

    /** Client : le blanc de l'eclat, 1 au moment de l'eclat puis 0 apres {@link #FLASH_TICKS} ticks. */
    public float blastFlash(float partialTick) {
        float elapsed = tickCount + partialTick - blastTick;
        return elapsed < 0 || elapsed >= FLASH_TICKS ? 0 : 1 - elapsed / FLASH_TICKS;
    }

    /** Client : l'angle (radians) d'un anneau qui tourne de {@code speed} radians par tick de leur horloge. */
    public float ringAngle(float speed, float partialTick) {
        return (float) (Mth.lerp(partialTick, ringClockO, ringClock) * speed % (Math.PI * 2));
    }

    /** Client : le resserrement des anneaux par la gravite, de 0 (au repos) a 1 (serres). */
    public float ringTighten(float partialTick) {
        return Mth.lerp(partialTick, tightenO, tighten);
    }

    /** Un point a 14 blocs ou moins de l'axe de la Couronne, de 3 a 6 blocs au-dessus du sol (toujours dans l'arene). */
    private Vec3 pickDriftTarget() {
        Vec3 axis = Vec3.atBottomCenterOf(center());
        double angle = random.nextDouble() * Math.PI * 2;
        double radius = Math.sqrt(random.nextDouble()) * DRIFT_RADIUS;
        double height = MIN_HEIGHT + random.nextDouble() * (MAX_HEIGHT - MIN_HEIGHT);
        return new Vec3(axis.x + Math.cos(angle) * radius, arenaFloorY() + height, axis.z + Math.sin(angle) * radius);
    }

    /** Ni l'eau, ni un ventilateur de Create, ni un joueur ne la deplacent. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("phase", phase().name().toLowerCase(Locale.ROOT));
        heat.save(tag);
        moves.save(tag);
        moves.supernova().save(tag);
    }

    /** Une phase inconnue (autre version) ou absente : la premiere. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        Phase phase = Phase.BURNING;
        for (Phase candidate : Phase.values()) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(tag.getString("phase"))) {
                phase = candidate;
            }
        }
        setPhase(phase);
        heat.load(tag);
        moves.load(tag);
        moves.supernova().load(tag);
    }
}
