package fr.piko.stellaria.boss.chronarch;

import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.HelperOwner;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * Le Chronarque, boss du Cadran des astres : un automate d'horloger de 3,5 blocs qui marche sur le disque. Son point d'attache est au
 * centre, au niveau ou l'on se tient (un bloc au-dessus du disque). Il marche vers la cible la plus proche, a 18 blocs du centre au plus,
 * apres ses 40 ticks d'eveil.
 * <p>
 * Il garde une {@link Phase}, envoyee aux clients et sauvee : elle ne change au combat que par ses rembobinages ({@link ChronarchRewind}, a
 * 50 % puis a 20 % des PV) ; au repos, elle suit les PV. Il garde aussi son horloge, les ticks de combat (hors repos), sauvee : a
 * {@link #MIDNIGHT}, minuit sonne, puis toutes les {@link #MIDNIGHT_EVERY} ticks les douze heures frappent tout le Cadran. Le repos la remet a
 * zero. Sa barre montre le temps avant minuit.
 * <p>
 * Ses aides (aiguilles, sabliers, echos) ne sont jamais sauvees : il garde leurs UUID en memoire ({@link #adopt}), et une aide qu'il ne
 * compte plus parmi les siennes ({@link #owns}) disparait.
 * <p>
 * Ses attaques : les aiguilles qui balaient le disque ({@link DialHands}, l'etat est ici, les entites {@link DialHand} ne font que les
 * montrer), le balancier au corps a corps, la sonnerie des heures, la stase et, des la seconde phase, les echos ({@link ChronarchMoves} ;
 * les trajets gardes et les echos laches sont dans {@link EchoTrails}). Aucune ne frappe pendant l'eveil. Pendant un rembobinage, il canalise
 * au centre, invulnerable (sauf a /kill), et seules les aiguilles et minuit continuent. Deregle (epuise apres un rembobinage rate), ses
 * attaques se taisent aussi ; les aiguilles et minuit continuent.
 * <p>
 * Son journal des degats : les PV vraiment perdus (apres l'armure et les plafonds), avec le tick, gardes 400 ticks en memoire
 * ({@link #damageTaken}) ; le rembobinage reussi les lui rend, 15 % au plus.
 * <p>
 * Sa recompense : le trophee de la table de butin, et la relique Contretemps ({@link #withRelic}).
 */
public class Chronarch extends StellariaBoss implements HelperOwner {
    /** Rayon de l'arene autour du centre : celui du disque. */
    public static final int ARENA_RADIUS = 20;
    /** Il ne marche jamais a plus de 18 blocs du centre, a 0,18 bloc par tick. */
    public static final int WALK_RADIUS = 18;
    public static final double WALK_SPEED = 0.18;
    /** Il s'arrete a 2,5 blocs de sa cible (a l'horizontale) : a portee d'epee et de balancier. */
    public static final double STOP_DISTANCE = 2.5;
    public static final int REWARD_XP = 1500;
    /** Les 40 premiers ticks de combat sont son eveil : il ne marche pas et n'attaque pas. */
    public static final int AWAKEN_TICKS = 40;
    /** Minuit a 18 000 ticks de combat (15 minutes), puis toutes les 60 ticks, 25 % des PV max a tout le Cadran. */
    public static final int MIDNIGHT = 18_000;
    public static final int MIDNIGHT_EVERY = 60;
    public static final float MIDNIGHT_SHARE = 0.25f;
    /** Les cibles se rafraichissent toutes les 20 ticks. */
    public static final int TARGET_EVERY = 20;
    /**
     * Sur le Cadran : a 21,5 blocs ou moins du milieu du bloc central, a l'horizontale (le coin exterieur du bloc du bord le plus loin est
     * a 21 blocs, et le joueur y deborde de sa demi-largeur, 0,3 bloc), de 8 blocs sous le disque a 24 au-dessus.
     */
    public static final double DIAL_REACH = DialLayout.RADIUS + 1.5;
    public static final int DIAL_BELOW = 8;
    public static final int DIAL_ABOVE = 24;
    /** Son volume : ses coups de minuit s'entendent de tout le Cadran (le volume ne fait qu'en etendre la portee). */
    static final float LOUD = 4;
    /** Evenements d'entite envoyes aux clients : le geste a jouer (son animation). */
    public static final byte EVENT_AWAKEN = 70, EVENT_PENDULUM = 71, EVENT_CHIME = 72, EVENT_STASIS = 73, EVENT_REWIND = 74, EVENT_DERAIL = 75,
            EVENT_HURT = 76;
    /**
     * Durees des animations d'un geste (ses animations JSON), en millisecondes : le
     * rembobinage dure sa canalisation ({@link ChronarchRewind#CHANNEL} ticks), le dereglement son epuisement ({@link ChronarchRewind#DERAIL}).
     */
    public static final long AWAKEN_MS = 2000, PENDULUM_MS = 1500, CHIME_MS = 1500, STASIS_MS = 1500, REWIND_MS = 10000, DERAIL_MS = 8000,
            HURT_MS = 400;
    /** Client : les rouages tournent a 1, 1,4 puis 1,9 selon la phase, a l'envers et plus vite pendant le rembobinage. */
    private static final float[] GEAR_SPEEDS = {1f, 1.4f, 1.9f};
    private static final float GEAR_REWIND = -2.6f, GEAR_EASE = 0.15f;
    /** Client : les rouages restent a l'arret pendant la descente de l'eveil (ses 1 200 premieres millisecondes). */
    private static final long GEAR_WAKE_MS = 1200;
    /** Client : le balancier se remet a battre en douceur (part gagnee par tick) apres un geste qui le tient. */
    private static final float SWAY_EASE = 0.12f;
    /** Les douze heures du Cadran. */
    private static final List<Integer> ALL_HOURS = IntStream.range(0, 12).boxed().toList();
    /** La phase est envoyee aux clients (son aspect et ses aiguilles en dependent). */
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Chronarch.class, EntityDataSerializers.INT);
    /** La canalisation du rembobinage est envoyee aux clients (son aspect et sa bulle en dependent). */
    private static final EntityDataAccessor<Boolean> DATA_CHANNELING = SynchedEntityData.defineId(Chronarch.class, EntityDataSerializers.BOOLEAN);

    /** Premiere phase jusqu'au premier rembobinage (a 50 %), seconde jusqu'au second (a 20 %), puis la derniere. */
    public enum Phase { FIRST, SECOND, LAST }

    /** Les ticks de combat : ceux ou il n'est pas au repos. Sauve. */
    private int clock;
    /** Les joueurs vises, rafraichis toutes les {@link #TARGET_EVERY} ticks (jamais cherches dans le niveau entre-temps). */
    private List<ServerPlayer> targets = List.of();
    /** La liste a ete cherchee depuis qu'il est entre dans le niveau (ou depuis son repos). Pas sauve. */
    private boolean targetsFound;
    /** Les UUID de ses aides : en memoire seulement, jamais sauves. */
    private final Set<UUID> helpers = new HashSet<>();
    /** Pour les tests : prevenu de chaque geste annonce aux clients. */
    @Nullable
    private Consumer<Byte> gestureListener;
    /** Ses aiguilles (leur angle est sauve) et ses autres attaques. */
    private final DialHands hands = new DialHands(this);
    private final ChronarchMoves moves = new ChronarchMoves(this);
    /** Son rembobinage : la canalisation, les sabliers, la fenetre et le soin. */
    private final ChronarchRewind rewind = new ChronarchRewind(this);
    /** Les trajets gardes de ses cibles et ses echos laches. */
    private final EchoTrails echoes = new EchoTrails(this);
    /** Les PV vraiment perdus, avec le tick : les {@link ChronarchRewind#HEAL_WINDOW} derniers ticks, en memoire seulement. */
    private final ArrayDeque<Lost> damageLog = new ArrayDeque<>();
    // Animations, cote client (ChronarchModel) : l'eveil et les gestes a leur evenement, la marche par walkAnimation ; la mort suit deathTime
    public final AnimationState awakenAnimation = new AnimationState();
    public final AnimationState pendulumAnimation = new AnimationState();
    public final AnimationState chimeAnimation = new AnimationState();
    public final AnimationState stasisAnimation = new AnimationState();
    public final AnimationState rewindAnimation = new AnimationState();
    public final AnimationState derailAnimation = new AnimationState();
    public final AnimationState hurtAnimation = new AnimationState();
    /** Client : l'horloge des rouages (en ticks de rouage) et sa valeur au tick d'avant, sa vitesse du moment. */
    private double gearClock, gearClockO;
    private float gearSpeed;
    /** Client : l'ampleur du battement du balancier (0 tenu par un geste, 1 libre) et sa valeur au tick d'avant. */
    private float sway, swayO;
    /** Client : il canalisait au tick d'avant (un client arrive en pleine canalisation le voit agenouille). */
    private boolean wasChanneling;

    /** Des PV perdus au tick {@code tick}. */
    private record Lost(long tick, float amount) {}

    public Chronarch(EntityType<? extends Chronarch> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** 4 500 PV avant le bonus du groupe, armure 18, aucun recul. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4500).add(Attributes.ARMOR, 18)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.FIRST.ordinal());
        builder.define(DATA_CHANNELING, false);
    }

    /** La phase d'apres la part de PV restante : au-dessus de 50 %, la premiere ; au-dessus de 20 %, la seconde ; sinon la derniere. */
    public static Phase phaseFor(float healthRatio) {
        if (healthRatio > 0.5f) {
            return Phase.FIRST;
        }
        return healthRatio > 0.2f ? Phase.SECOND : Phase.LAST;
    }

    public Phase phase() {
        Phase[] phases = Phase.values();
        return phases[Math.floorMod(entityData.get(DATA_PHASE), phases.length)];
    }

    /** Change de phase ; ses aiguilles prennent la vitesse de la nouvelle, sans sauter. */
    public void setPhase(Phase phase) {
        if (phase != phase()) {
            entityData.set(DATA_PHASE, phase.ordinal());
            hands.phaseChanged(phase, level().getGameTime());
        }
    }

    /** Ses aiguilles : leur angle, leur vitesse, le balayage. */
    public DialHands hands() {
        return hands;
    }

    /** Ses attaques hors des aiguilles : le balancier, la sonnerie, la stase et le minuteur des echos. */
    public ChronarchMoves moves() {
        return moves;
    }

    /** Son rembobinage, a 50 % puis a 20 % des PV. */
    public ChronarchRewind rewind() {
        return rewind;
    }

    /** Ses echos : les trajets gardes de ses cibles, et les echos laches (leur minuteur est dans {@link ChronarchMoves}). */
    public EchoTrails echoes() {
        return echoes;
    }

    /** Il canalise un rembobinage : lu des deux cotes (la valeur est envoyee aux clients). */
    public boolean isChanneling() {
        return entityData.get(DATA_CHANNELING);
    }

    /** Le rembobinage dit aux clients s'il canalise. */
    void setChanneling(boolean channeling) {
        entityData.set(DATA_CHANNELING, channeling);
    }

    /** Le rembobinage le ramene au centre, sans elan. */
    void goHome() {
        returnHome();
    }

    /**
     * Les PV vraiment perdus (apres l'armure, les plafonds et l'absorption) dans les {@code ticks} derniers ticks, ce tick compris :
     * {@link ChronarchRewind#HEAL_WINDOW} au plus, le journal n'en garde pas davantage. Un degat de /kill y compte comme les autres.
     */
    public float damageTaken(int ticks) {
        long now = level().getGameTime();
        float lost = 0;
        for (Lost entry : damageLog) {
            if (now - entry.tick() < ticks) {
                lost += entry.amount();
            }
        }
        return lost;
    }

    /** Les ticks de combat comptes depuis l'invocation ou depuis la fin du dernier repos. */
    public int clock() {
        return clock;
    }

    /** Pour les tests : met l'horloge a {@code ticks} ticks de combat. */
    public void setClock(int ticks) {
        clock = Math.max(0, ticks);
    }

    /** Le temps {@code ticksLeft} (en ticks) en minutes et secondes, {@code "mm:ss"}, la seconde entamee comptant pour une. */
    public static String clock(int ticksLeft) {
        int seconds = Math.max(0, (ticksLeft + 19) / 20);
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    /** Il s'eveille : les {@link #AWAKEN_TICKS} premiers ticks de combat. */
    public boolean awakening() {
        return clock < AWAKEN_TICKS;
    }

    /** Minuit a sonne : son horloge a passe {@link #MIDNIGHT}. */
    public boolean pastMidnight() {
        return clock >= MIDNIGHT;
    }

    /** « Le Chronarque — 15:00 », le temps avant minuit ; puis « Le Chronarque — minuit ». */
    @Override
    public Component barName() {
        if (pastMidnight()) {
            return Component.translatable("bossbar.piko.chronarch.midnight", getDisplayName());
        }
        return Component.translatable("bossbar.piko.chronarch", getDisplayName(), clock(MIDNIGHT - clock));
    }

    /** Le milieu du disque du Cadran, au niveau de son dessus : le bloc sous son point d'attache. */
    public BlockPos center() {
        return home().below();
    }

    @Override
    protected int arenaRadius() {
        return ARENA_RADIUS;
    }

    /** Le Chronarque garde son arene : pas de construction ni d'explosion, objets tombes rendus. */
    @Override
    protected boolean guardsArena() {
        return true;
    }

    // l'arene et la recompense sont publiques (le socle les garde protegees) : les tests les lisent

    /** Le sol de l'arene est le dessus du disque. */
    @Override
    public int arenaFloorY() {
        return center().getY();
    }

    /** Trois blocs a l'est du socle du cadran. */
    @Override
    public BlockPos returnPoint() {
        return DialLayout.returnPoint(center());
    }

    /** Le trophee du Chronarque, puis la relique Contretemps (premiere victoire, ensuite une fois sur cinq). */
    @Override
    public ResourceKey<LootTable> rewardTable() {
        return PikoBossRewards.CHRONARCH;
    }

    @Override
    public List<ItemStack> rollRewards(ServerPlayer player) {
        return withRelic(super.rollRewards(player), player, Relics.item(Relic.AFTERSTRIKE));
    }

    @Override
    protected int rewardXp() {
        return REWARD_XP;
    }

    @Override
    protected String advancement() {
        return "chronarch";
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    public Holder<SoundEvent> music() {
        return PikoSounds.MUSIC_CHRONARCH;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PikoSounds.CHRONARCH_DEATH.get();
    }

    /**
     * Le serveur seul, a chaque tick. Au repos, il reste chez lui et sa phase suit ses PV. Au combat : ses cibles (toutes les 20 ticks), leurs
     * trajets (a chaque tick), minuit, le rembobinage (son depart a 50 % ou a 20 %, puis la canalisation), les aiguilles, ses autres attaques
     * hors canalisation (la stase, la sonnerie, leurs minuteurs, le balancier, puis le minuteur des echos ; rien s'il est deregle), puis un
     * tick d'horloge, et un pas vers la cible la plus proche (ni pendant l'eveil, ni deregle, ni pendant la canalisation).
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (isResting()) {
            setPhase(phaseFor(getHealth() / getMaxHealth()));
            stand(null);
            return;
        }
        if (!targetsFound || tickCount % TARGET_EVERY == 0) {
            refreshTargets(server);
        }
        // les trajets d'abord, a chaque tick, eveil, epuisement et canalisation compris : les echos laches plus loin dans ce tick finissent
        // par la position de ce tick ;
        // l'horloge compte les ticks deja passes : minuit sonne au tick ou elle vaut MIDNIGHT, puis toutes les 60 ticks ; le rembobinage,
        // les aiguilles et les autres attaques la lisent avant elle aussi, et ne partent donc pas pendant les 40 premiers ticks de combat
        // (l'eveil) ; le rembobinage passe avant les aiguilles : a sa fin, la phase suivante leur donne sa vitesse des ce tick ;
        // dans moves.tick : rien s'il est deregle, sinon la stase en cours, la sonnerie en cours, les minuteurs (l'attente mutuelle), le
        // balancier, puis le minuteur des echos (des la seconde phase) ; pendant la canalisation, moves.tick n'est pas appele (moves.stop
        // arrete ses attaques a son debut, les echos en cours compris, et les relance a sa fin)
        echoes.record(targets);
        strikeMidnight(server);
        rewind.tick(server);
        hands.tick(server, targets);
        if (!rewind.channeling()) {
            moves.tick(server);
        }
        clock++;
        if (canWalk()) {
            walk();
        } else {
            stand(null);
        }
    }

    /** Il peut marcher : ni pendant son eveil, ni epuise (deregle), ni pendant la canalisation d'un rembobinage (il reste au centre). */
    protected boolean canWalk() {
        return !awakening() && !isExhausted() && !rewind.channeling();
    }

    /** Vers la cible la plus proche, le but garde a 18 blocs du centre ; il s'arrete a 2,5 blocs d'elle. Il regarde ou il va. */
    private void walk() {
        ServerPlayer nearest = nearestTarget();
        if (nearest == null) {
            stand(null);
            return;
        }
        Vec3 axis = axis();
        Vec3 here = new Vec3(getX(), axis.y, getZ());
        Vec3 goal = new Vec3(nearest.getX(), axis.y, nearest.getZ());
        Vec3 fromAxis = goal.subtract(axis);
        if (fromAxis.lengthSqr() > (double) WALK_RADIUS * WALK_RADIUS) {
            goal = axis.add(fromAxis.normalize().scale(WALK_RADIUS));
        }
        Vec3 way = goal.subtract(here);
        double reach = Math.min(way.length(), here.distanceTo(new Vec3(nearest.getX(), axis.y, nearest.getZ())) - STOP_DISTANCE);
        if (reach <= 1e-3) {
            stand(nearest);
            return;
        }
        Vec3 step = way.normalize().scale(Math.min(WALK_SPEED, reach));
        face(step.x, step.z);
        setDeltaMovement(step.x, axis.y - getY(), step.z);
    }

    /** Il ne bouge pas, au niveau ou l'on se tient ; tourne vers {@code facing} s'il y en a un. */
    private void stand(@Nullable Entity facing) {
        if (facing != null) {
            face(facing.getX() - getX(), facing.getZ() - getZ());
        }
        setDeltaMovement(0, home().getY() - getY(), 0);
    }

    private void face(double dx, double dz) {
        if (dx * dx + dz * dz < 1e-6) {
            return;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    /** L'axe du Cadran : le milieu du bloc central, au niveau ou l'on se tient. */
    private Vec3 axis() {
        BlockPos center = center();
        return new Vec3(center.getX() + 0.5, home().getY(), center.getZ() + 0.5);
    }

    @Nullable
    private ServerPlayer nearestTarget() {
        ServerPlayer nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : targets) {
            double distance = Mth.lengthSquared(player.getX() - getX(), player.getZ() - getZ());
            if (player.isAlive() && distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    /** De {@link #MIDNIGHT} en avant, toutes les {@link #MIDNIGHT_EVERY} ticks : les douze marques s'allument et frappent tout le Cadran. */
    private void strikeMidnight(ServerLevel server) {
        if (clock < MIDNIGHT || (clock - MIDNIGHT) % MIDNIGHT_EVERY != 0) {
            return;
        }
        BlockPos center = center();
        DialLayout.light(server, center, ALL_HOURS, true);
        playSound(clock == MIDNIGHT ? PikoSounds.CHRONARCH_MIDNIGHT.get() : PikoSounds.CHRONARCH_BELL.get(), LOUD, 1f);
        for (ServerPlayer player : targets) {
            if (player.isAlive() && onDial(center, player.position())) {
                AstralDamage.strike(this, player, MIDNIGHT_SHARE);
            }
        }
    }

    /**
     * Un point sur le Cadran de centre {@code center} : a 21,5 blocs ou moins du milieu du bloc central, a l'horizontale, et de 8 blocs sous le
     * disque a 24 au-dessus (la zone de la garde). Ce qui frappe tout le Cadran ne touche que la.
     */
    public static boolean onDial(BlockPos center, Vec3 pos) {
        return Mth.lengthSquared(pos.x - (center.getX() + 0.5), pos.z - (center.getZ() + 0.5)) <= DIAL_REACH * DIAL_REACH
                && pos.y >= center.getY() - DIAL_BELOW && pos.y <= center.getY() + DIAL_ABOVE;
    }

    /**
     * Les joueurs vises : vivants, ni creatifs ni spectateurs, ni machines, a 48 blocs ou moins (les participants y sont compris). Rafraichie
     * toutes les {@link #TARGET_EVERY} ticks ; ses attaques travaillent sur elle.
     */
    public List<ServerPlayer> targets() {
        return targets;
    }

    /** Les cibles maintenant (la meme regle que toutes les {@link #TARGET_EVERY} ticks) : le rembobinage relu les compte avant ses sabliers. */
    void refreshTargets(ServerLevel level) {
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

    // ------------------------------------------------------------------------------------------------ les aides

    /** Vrai si cette aide (son UUID) est a lui : une aide qu'il ne compte plus disparait. */
    @Override
    public boolean owns(UUID helper) {
        return helpers.contains(helper);
    }

    /** Cette aide est a lui (a appeler avant de la faire entrer dans le niveau). */
    public void adopt(Entity helper) {
        helpers.add(helper.getUUID());
    }

    /** Cette aide n'est plus a lui : elle disparaitra d'elle-meme. */
    public void release(Entity helper) {
        helpers.remove(helper.getUUID());
    }

    // ------------------------------------------------------------------------------------------------ repos, coups et mort

    /**
     * Au repos : l'horloge repart de zero, la phase suit les PV (et la vitesse des aiguilles avec elle), les cibles, leurs trajets et le
     * journal des degats sont oublies, le rembobinage en cours s'arrete (sans soin, les sabliers retires) et ses attaques aussi
     * ({@link ChronarchMoves#stop} : le balancier leve retombe, la sonnerie et la stase en cours ne frappent pas, la stase est retiree, les
     * echos disparaissent, les marques s'eteignent, les minuteurs repartent).
     */
    @Override
    protected void resetPhase() {
        super.resetPhase();
        clock = 0;
        setPhase(phaseFor(getHealth() / getMaxHealth()));
        targets = List.of();
        targetsFound = false;
        damageLog.clear();
        echoes.clear();
        if (level() instanceof ServerLevel server) {
            rewind.cancel(server);
            moves.stop(server);
        }
    }

    /**
     * Pendant la canalisation d'un rembobinage, rien ne le blesse (ni un coup, ni un degat qui passe les plafonds), sauf /kill, qui passe
     * l'invulnerabilite. Un coup qui porte s'annonce aux clients (le geste de la blessure).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isChanneling() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            gesture(EVENT_HURT);
        }
        return hurt;
    }

    /**
     * Le journal des degats : les PV vraiment perdus par ce degat (apres l'armure, les plafonds, l'absorption et les autres mods, et sans
     * descendre sous zero), avec le tick ; ce qui a plus de {@link ChronarchRewind#HEAL_WINDOW} ticks est oublie.
     */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        float lost = before - getHealth();
        if (lost > 0 && !level().isClientSide) {
            long now = level().getGameTime();
            damageLog.addLast(new Lost(now, lost));
            while (!damageLog.isEmpty() && now - damageLog.peekFirst().tick() >= ChronarchRewind.HEAL_WINDOW) {
                damageLog.pollFirst();
            }
        }
    }

    /**
     * A sa mort, il oublie ses cibles et leurs trajets, le rembobinage en cours s'arrete (les sabliers retires) et ses attaques aussi
     * ({@link ChronarchMoves#stop} : rien ne frappe plus, la stase est retiree, les echos disparaissent, les marques s'eteignent). Ses
     * aiguilles affichees restent jusqu'a ce qu'il quitte le niveau, sans plus toucher personne (un mort n'a plus de pas d'IA).
     */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel server) {
            targets = List.of();
            echoes.clear();
            rewind.cancel(server);
            moves.stop(server);
        }
    }

    // ------------------------------------------------------------------------------------------------ gestes

    /** Annonce un geste aux clients qui le voient (ils joueront son animation) ; serveur seulement. */
    public void gesture(byte event) {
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

    /**
     * Client : les gestes s'arretent a leur fin ; le rembobinage suit aussi la canalisation envoyee (un client arrive en pleine canalisation
     * le voit s'agenouiller, une canalisation arretee avant la fin le releve) ; l'horloge des rouages et le battement du balancier avancent.
     */
    private void updateAnimations() {
        stopAfter(awakenAnimation, AWAKEN_MS);
        stopAfter(pendulumAnimation, PENDULUM_MS);
        stopAfter(chimeAnimation, CHIME_MS);
        stopAfter(stasisAnimation, STASIS_MS);
        stopAfter(rewindAnimation, REWIND_MS);
        stopAfter(derailAnimation, DERAIL_MS);
        stopAfter(hurtAnimation, HURT_MS);
        boolean channeling = isChanneling();
        if (channeling && !wasChanneling && !rewindAnimation.isStarted()) {
            rewindAnimation.start(tickCount);
        } else if (!channeling && wasChanneling && rewindAnimation.isStarted()
                && rewindAnimation.getAccumulatedTime() < REWIND_MS - 1000) {
            rewindAnimation.stop();
        }
        wasChanneling = channeling;
        float target;
        if (!isAlive() || awakenAnimation.isStarted() && awakenAnimation.getAccumulatedTime() < GEAR_WAKE_MS) {
            target = 0;
        } else if (channeling) {
            target = GEAR_REWIND;
        } else if (derailAnimation.isStarted()) {
            // deregle : des a-coups, quelques ticks vite puis presque rien
            target = tickCount % 12 < 3 ? 3f : 0.05f;
        } else {
            target = GEAR_SPEEDS[phase().ordinal()];
        }
        gearSpeed += (target - gearSpeed) * (derailAnimation.isStarted() ? 0.5f : GEAR_EASE);
        gearClockO = gearClock;
        gearClock += gearSpeed;
        boolean held = !isAlive() || pendulumAnimation.isStarted() || rewindAnimation.isStarted() || derailAnimation.isStarted()
                || awakenAnimation.isStarted();
        swayO = sway;
        sway += ((held ? 0 : 1) - sway) * SWAY_EASE;
    }

    private static void stopAfter(AnimationState state, long millis) {
        if (state.isStarted() && state.getAccumulatedTime() >= millis) {
            state.stop();
        }
    }

    /**
     * Client : l'animation de chaque geste. L'eveil arrete tout ; le balancier, la sonnerie et la stase se remplacent ; le rembobinage arrete
     * les gestes et le dereglement ; le dereglement arrete le rembobinage et les gestes ; le coup recu s'ajoute (et repart du debut).
     */
    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_AWAKEN -> {
                stopAll();
                awakenAnimation.start(tickCount);
            }
            case EVENT_PENDULUM -> startGesture(pendulumAnimation);
            case EVENT_CHIME -> startGesture(chimeAnimation);
            case EVENT_STASIS -> startGesture(stasisAnimation);
            case EVENT_REWIND -> {
                stopAll();
                rewindAnimation.start(tickCount);
            }
            case EVENT_DERAIL -> {
                stopAll();
                derailAnimation.start(tickCount);
            }
            case EVENT_HURT -> hurtAnimation.start(tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Le balancier, la sonnerie et la stase se remplacent : le modele additionne les animations qui jouent. */
    private void startGesture(AnimationState gesture) {
        for (AnimationState other : List.of(pendulumAnimation, chimeAnimation, stasisAnimation)) {
            if (other != gesture) {
                other.stop();
            }
        }
        gesture.start(tickCount);
    }

    /** Toutes les animations s'arretent. */
    private void stopAll() {
        for (AnimationState state : List.of(awakenAnimation, pendulumAnimation, chimeAnimation, stasisAnimation, rewindAnimation,
                derailAnimation, hurtAnimation)) {
            state.stop();
        }
    }

    /** Client : l'horloge des rouages (en ticks de rouage, a l'envers pendant le rembobinage), le modele la multiplie par leur vitesse. */
    public float gearClock(float partialTick) {
        return (float) Mth.lerp(partialTick, gearClockO, gearClock);
    }

    /** Client : l'ampleur du battement du balancier, de 0 (tenu par un geste, a l'eveil, mort) a 1 (libre). */
    public float pendulumSway(float partialTick) {
        return Mth.lerp(partialTick, swayO, sway);
    }

    /** Ni l'eau, ni un ventilateur de Create, ni un joueur ne le deplacent. */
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
        tag.putInt("clock", clock);
        hands.save(tag, level().getGameTime());
        moves.save(tag);
        rewind.save(tag);
    }

    /**
     * Une phase inconnue (autre version) ou absente : la premiere. Les aiguilles reprennent leur angle sauve, a la vitesse de la phase. Ses
     * autres attaques repartent a neuf avec leurs minuteurs (celui des echos compris) : rien en cours, et les marques s'eteignent au premier
     * tick. Un rembobinage en cours repart a 200 ticks avec le meme soin, et des sabliers neufs au premier tick (pas au repos). Ni le journal
     * des degats ni les trajets ne sont sauves : les echos en cours ne sont plus a lui, et disparaissent d'eux-memes.
     */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        Phase phase = Phase.FIRST;
        for (Phase candidate : Phase.values()) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(tag.getString("phase"))) {
                phase = candidate;
            }
        }
        setPhase(phase);
        clock = Math.max(0, tag.getInt("clock"));
        hands.load(tag, phase, level().getGameTime());
        moves.load(tag, phase);
        echoes.forget();
        rewind.load(tag, isResting());
    }
}
