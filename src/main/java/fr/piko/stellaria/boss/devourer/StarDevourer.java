package fr.piko.stellaria.boss.devourer;

import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.HelperOwner;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Le Devoreur d'etoiles, boss du Puits : un trou noir de 6 x 6 blocs qui flotte au centre du Puits, 2 blocs au-dessus du niveau ou l'on se
 * tient, et ne bouge pas. Son point d'attache est la : sa position y est remise a chaque tick ; il se tourne seulement vers la cible la plus
 * proche. Rien ne le pousse, mais on se cogne a lui, et il est la pour etre frappe.
 * <p>
 * Il garde une {@link Phase}, envoyee aux clients et sauvee, qui suit ses PV a chaque tick, repos compris (au-dessus de 66 % la premiere,
 * au-dessus de 33 % la seconde, puis la derniere). Il garde aussi son horloge, les ticks de combat (hors repos), sauvee : ses attaques la
 * lisent (le bord ronge en tire son rayon sur), et le repos la remet a zero. Ses {@link #AWAKEN_TICKS} premiers ticks de combat sont son
 * eveil : aucune attaque.
 * <p>
 * Ses aides ne sont jamais sauvees : il garde leurs UUID en memoire ({@link #adopt}), et une aide qu'il ne compte plus parmi les siennes
 * ({@link #owns}) disparait.
 * <p>
 * Son corps frappe : un joueur dont la boite touche la sienne (gonflee de {@link #CONTACT_REACH}) prend {@link #CONTACT_DAMAGE} (degats
 * normaux), une fois par {@link #CONTACT_COOLDOWN} ticks. Sa boite tient au-dessus de l'horizon : on ne le touche qu'en montant sur lui.
 * <p>
 * Son champ, apres l'eveil et meme epuise : l'attraction vers le centre ({@link DevourerPull}), l'horizon et le bord ronge
 * ({@link WellErosion}), dont les anneaux suivent son horloge et reviennent intacts au repos et a sa mort.
 * <p>
 * Ses attaques, apres l'eveil : la devoration ({@link DevourerMoves}), des la seconde phase les souvenirs ({@link DevourerMemories}), en
 * derniere phase la singularite ({@link DevourerLastPhase}), qui l'epuise a sa fin. Une seule a la fois ({@link #attackBusy}) : il les
 * enchaine ({@link #chain}), une attaque due, ou une vague de mangeurs, partant {@link #CHAIN_GAP} ticks apres la fin de la precedente, a
 * tour de role si plusieurs sont dues ; rien ne commence pendant l'epuisement ; une attaque en cours va a son terme. Ses aides,
 * l'aiguille fantome d'un souvenir et les mangeurs du vide de la derniere phase ({@link VoidEater}), sont retirees au repos, a sa mort et
 * au chargement ; la singularite aussi s'y arrete (pylones eteints, ciel rendu). Son epuisement est envoye aux clients ({@link #looksExhausted}).
 * <p>
 * Sa recompense : le trophee de la table de butin, et la relique Horizon ({@link #withRelic}).
 * <p>
 * Cote client, il garde l'etat de ses animations (StarDevourerModel) : le repos en boucle, la montee du vide et les gestes a leur
 * evenement, arretes a la fin de leur animation (les durees {@code *_MS}, ici, cote commun : aucune classe du client n'est nommee) ; le
 * dernier souvenir annonce (la couleur de sa lumiere), la charge de la supernova (il blanchit) et l'horloge de son disque, ralentie a
 * l'epuisement et accelere pendant l'ecrasement de la singularite.
 */
public class StarDevourer extends StellariaBoss implements HelperOwner {
    /** Rayon de l'arene autour du centre : celui du Puits. */
    public static final int ARENA_RADIUS = WellLayout.RADIUS;
    /** Il flotte 2 blocs au-dessus du niveau ou l'on se tient (un bloc au-dessus de la plateforme). */
    public static final int HOVER = 2;
    public static final int REWARD_XP = 2500;
    /** Les 60 premiers ticks de combat sont son eveil (sa montee du vide) : il n'attaque pas. */
    public static final int AWAKEN_TICKS = 60;
    /** Les cibles se rafraichissent toutes les 20 ticks. */
    public static final int TARGET_EVERY = 20;
    /** Le contact : 14 degats normaux (pas d'astre), une fois par 10 ticks et par joueur, a 0,2 bloc de sa boite. */
    public static final float CONTACT_DAMAGE = 14f;
    public static final int CONTACT_COOLDOWN = 10;
    public static final double CONTACT_REACH = 0.2;
    /** Entre la fin d'une attaque et le debut de la suivante deja due, un repit de 20 ticks. */
    public static final int CHAIN_GAP = 20;
    /** Sa mort dure 40 ticks (son effondrement en lumiere), au lieu des 20 de Minecraft. */
    public static final int DEATH_TICKS = 40;
    /**
     * Evenements d'entite envoyes aux clients : le geste a jouer (son animation). Un souvenir s'annonce par {@code EVENT_MEMORY} plus son
     * indice, de 72 a 75.
     */
    public static final byte EVENT_EMERGE = 70, EVENT_DEVOUR = 71, EVENT_MEMORY = 72, EVENT_SINGULARITY = 76, EVENT_EXHAUST = 77, EVENT_HURT = 78;
    /**
     * Durees des animations d'un geste (ses animations JSON), en millisecondes. Elles
     * sont ici, cote commun, comme celles du Chronarque : le client les lit pour arreter un geste, et StarDevourerGeometry les relit d'ici.
     */
    public static final long EMERGE_MS = 3000, DEVOUR_MS = 1500, MEMORY_MS = 1600, SINGULARITY_MS = 8000, EXHAUST_MS = 3000, HURT_MS = 500;
    /** Client : son disque tourne a 0,3 fois sa vitesse pendant l'epuisement, a 2,5 fois pendant l'ecrasement de la singularite. */
    public static final float DISK_EXHAUSTED = 0.3f, DISK_CRUSHING = 2.5f;
    /** Client : l'ecrasement commence a la fin de l'annonce de la singularite, a 4 000 ms de son animation. */
    private static final long CRUSH_FROM_MS = DevourerLastPhase.SINGULARITY_WARNING * 50L;
    /** La phase est envoyee aux clients (son aspect en depend). */
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(StarDevourer.class, EntityDataSerializers.INT);
    /** Epuise, recopie de {@link #isExhausted()} a chaque tick serveur : les clients le montrent. */
    private static final EntityDataAccessor<Boolean> DATA_EXHAUSTED = SynchedEntityData.defineId(StarDevourer.class, EntityDataSerializers.BOOLEAN);

    /** Au-dessus de 66 % des PV la premiere, au-dessus de 33 % la seconde, puis la derniere. */
    public enum Phase { FIRST, SECOND, LAST }

    /**
     * Ses attaques, celles qu'il lance de lui-meme quand elles sont dues : la vague de mangeurs (instantanee, elle n'occupe pas la garde), la
     * singularite, la devoration et le souvenir. L'ordre departage deux attaques qui n'ont encore jamais joue.
     */
    public enum Attack { WAVE, SINGULARITY, DEVOUR, MEMORY }

    /** Ce qui frappe un joueur : le corps, l'horizon, le bord ronge, la devoration, les souvenirs (lances, plongee, supernova, aiguille). */
    public enum Strike { CONTACT, HORIZON, EDGE, DEVOUR, LANCE, DIVE, SUPERNOVA, HAND }

    /** Pour les tests : prevenu de chaque frappe qui a porte sur un joueur, apres les degats. Nul en jeu. */
    @Nullable
    public static BiConsumer<ServerPlayer, Strike> onStrike;

    /** Les ticks de combat : ceux ou il n'est pas au repos. Sauve. */
    private int clock;
    /** Les joueurs vises, tries par UUID, rafraichis toutes les {@link #TARGET_EVERY} ticks (jamais cherches dans le niveau entre-temps). */
    private List<ServerPlayer> targets = List.of();
    /** La liste a ete cherchee depuis qu'il est entre dans le niveau (ou depuis son repos). Pas sauve. */
    private boolean targetsFound;
    /** Les UUID de ses aides : en memoire seulement, jamais sauves. */
    private final Set<UUID> helpers = new HashSet<>();
    /** L'heure de jeu ou chaque joueur peut de nouveau etre frappe par le contact. Pas sauve. */
    private final Map<UUID, Long> nextContact = new HashMap<>();
    /** Pour les tests : prevenu de chaque geste annonce aux clients. */
    @Nullable
    private Consumer<Byte> gestureListener;
    /** L'attraction, l'horizon et le bord ronge : leur etat n'est jamais sauve (l'horloge suffit). */
    private final DevourerPull pull = new DevourerPull(this);
    private final WellErosion erosion = new WellErosion();
    /** La devoration : rien n'est sauve (un Devoreur relu repart du minuteur plein). */
    private final DevourerMoves moves = new DevourerMoves(this);
    /** Les souvenirs : rien n'est sauve non plus (un Devoreur relu repart du minuteur plein, aux lances). */
    private final DevourerMemories memories = new DevourerMemories(this);
    /** Les mangeurs et la singularite : rien n'est sauve (un Devoreur relu repart des minuteurs pleins, sans mangeur). */
    private final DevourerLastPhase lastPhase = new DevourerLastPhase(this);
    /** Les ticks de repit qui restent avant la prochaine attaque ; une attaque etait en cours au tick d'avant. Pas sauves. */
    private int gap;
    private boolean wasBusy;
    /** Le tick (tickCount) ou chaque attaque a commence pour la derniere fois : la plus ancienne passe d'abord. Pas sauve. */
    private final Map<Attack, Integer> launched = new EnumMap<>(Attack.class);
    /** Pour les tests : les attaques qu'il ne lance plus de lui-meme. Pas sauvees. */
    private final Set<Attack> held = EnumSet.noneOf(Attack.class);
    // Animations, cote client (StarDevourerModel) : le repos en boucle, la montee du vide et les gestes a leur evenement ; la mort suit
    // deathTime
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState emergeAnimation = new AnimationState();
    public final AnimationState devourAnimation = new AnimationState();
    public final AnimationState memoryAnimation = new AnimationState();
    public final AnimationState singularityAnimation = new AnimationState();
    public final AnimationState exhaustAnimation = new AnimationState();
    public final AnimationState hurtAnimation = new AnimationState();
    /** Client : l'indice du dernier souvenir annonce ({@link DevourerMemories.Memory}), qui donne la couleur de sa lumiere. */
    private int memoryShown;
    /** Client : le tick ou la charge de la supernova a ete annoncee ; loin dans le passe tant qu'il n'y en a pas eu. */
    private int novaTick = -10 * DevourerMemories.NOVA_CHARGE;
    /** Client : l'horloge du disque (des ticks, chacun compte au facteur de vitesse du moment) et sa valeur au tick d'avant. */
    private double diskClock, diskClockO;

    public StarDevourer(EntityType<? extends StarDevourer> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** 6 000 PV avant le bonus du groupe, armure 20, aucun recul. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 6000).add(Attributes.ARMOR, 20)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.FIRST.ordinal());
        builder.define(DATA_EXHAUSTED, false);
    }

    /** La phase d'apres la part de PV restante : au-dessus de 0,66, la premiere ; au-dessus de 0,33, la seconde ; sinon la derniere. */
    public static Phase phaseFor(float healthRatio) {
        if (healthRatio > 0.66f) {
            return Phase.FIRST;
        }
        return healthRatio > 0.33f ? Phase.SECOND : Phase.LAST;
    }

    public Phase phase() {
        Phase[] phases = Phase.values();
        return phases[Math.floorMod(entityData.get(DATA_PHASE), phases.length)];
    }

    public void setPhase(Phase phase) {
        if (phase != phase()) {
            entityData.set(DATA_PHASE, phase.ordinal());
        }
    }

    /** Les ticks de combat comptes depuis l'invocation ou depuis la fin du dernier repos. */
    public int clock() {
        return clock;
    }

    /** Pour les tests : met l'horloge a {@code ticks} ticks de combat. */
    public void setClock(int ticks) {
        clock = Math.max(0, ticks);
    }

    /** Il s'eveille : les {@link #AWAKEN_TICKS} premiers ticks de combat. */
    public boolean awakening() {
        return clock < AWAKEN_TICKS;
    }

    /** Sa gueule, d'ou partent ses rayons : le milieu de sa boite. */
    public Vec3 maw() {
        return getBoundingBox().getCenter();
    }

    /** La devoration (pour les tests). */
    public DevourerMoves moves() {
        return moves;
    }

    /** Les souvenirs (pour les tests). */
    public DevourerMemories memories() {
        return memories;
    }

    /** Les mangeurs et la singularite (pour les tests). */
    public DevourerLastPhase lastPhase() {
        return lastPhase;
    }

    /**
     * Une attaque est en cours : la devoration, un souvenir ou la singularite (arbitrage 10 du plan) ; aucune autre ne commence avant sa fin
     * et le repit qui la suit ({@link #CHAIN_GAP}), ni une vague de mangeurs.
     */
    public boolean attackBusy() {
        return moves.busy() || memories.busy() || lastBusy();
    }

    /** Pour les tests : ces attaques ne partent plus d'elles-memes (les autres, si) ; rien : toutes repartent. */
    public void holdAttacks(Attack... attacks) {
        held.clear();
        held.addAll(List.of(attacks));
    }

    /** Cette attaque vient de commencer (d'elle-meme ou a la main) : elle passe apres les autres attaques dues. */
    void launched(Attack attack) {
        launched.put(attack, tickCount);
    }

    /**
     * L'enchainement, a la fin de chaque tick de combat apres l'eveil : une attaque qui vient de finir laisse {@link #CHAIN_GAP} ticks de
     * repit (ils passent aussi pendant l'epuisement). Puis, si rien n'est en cours, ni repit, ni epuisement : la vague due part (elle est
     * instantanee), puis, parmi la singularite, la devoration et le souvenir dus, celle qui a commence il y a le plus longtemps (jamais
     * d'abord, dans l'ordre de {@link Attack}) : aucune n'affame les autres.
     */
    private void chain(ServerLevel level) {
        boolean busy = attackBusy();
        if (wasBusy && !busy) {
            gap = CHAIN_GAP;
        }
        wasBusy = busy;
        if (gap > 0) {
            gap--;
            return;
        }
        if (busy || isExhausted()) {
            return;
        }
        if (!held.contains(Attack.WAVE) && lastPhase.waveDue(targets)) {
            lastPhase.spawnEaters();
        }
        Attack next = null;
        for (Attack attack : List.of(Attack.SINGULARITY, Attack.DEVOUR, Attack.MEMORY)) {
            if (!held.contains(attack) && due(attack) && (next == null || since(attack) < since(next))) {
                next = attack;
            }
        }
        if (next != null) {
            switch (next) {
                case SINGULARITY -> lastPhase.startSingularity();
                case DEVOUR -> moves.devour();
                case MEMORY -> memories.launch(level, targets);
                default -> {}
            }
            wasBusy = attackBusy();
        }
    }

    private boolean due(Attack attack) {
        return switch (attack) {
            case SINGULARITY -> lastPhase.singularityDue(targets);
            case DEVOUR -> moves.due();
            case MEMORY -> memories.due(targets);
            case WAVE -> lastPhase.waveDue(targets);
        };
    }

    /** Le tick ou cette attaque a commence pour la derniere fois ; jamais : bien avant tout. */
    private int since(Attack attack) {
        return launched.getOrDefault(attack, Integer.MIN_VALUE);
    }

    /** La singularite est en cours. */
    boolean lastBusy() {
        return lastPhase.busy();
    }

    /** Ce que voient les clients : il est epuise (recopie de {@link #isExhausted()} a chaque tick serveur). */
    public boolean looksExhausted() {
        return entityData.get(DATA_EXHAUSTED);
    }

    /** La singularite assombrit le ciel de ceux qui voient sa barre ({@code dark}), ou le leur rend. */
    void darkenSky(boolean dark) {
        setBarDarkens(dark);
    }

    /** Le milieu de la plateforme du Puits, au niveau de son dessus : trois blocs sous son point d'attache. */
    public BlockPos center() {
        return home().below(HOVER + 1);
    }

    @Override
    protected int arenaRadius() {
        return ARENA_RADIUS;
    }

    /** Le Devoreur garde son arene : pas de construction ni d'explosion, objets tombes rendus. */
    @Override
    protected boolean guardsArena() {
        return true;
    }

    // l'arene et la recompense sont publiques (le socle les garde protegees) : les tests les lisent

    /** Le sol de l'arene est le dessus de la plateforme. */
    @Override
    public int arenaFloorY() {
        return center().getY();
    }

    /** Le point de retour du Puits, toujours dans le dernier rayon sur. */
    @Override
    public BlockPos returnPoint() {
        return WellLayout.returnPoint(center());
    }

    /** Le trophee du Devoreur, puis la relique Horizon (premiere victoire, ensuite une fois sur cinq). */
    @Override
    public ResourceKey<LootTable> rewardTable() {
        return PikoBossRewards.STAR_DEVOURER;
    }

    @Override
    public List<ItemStack> rollRewards(ServerPlayer player) {
        return withRelic(super.rollRewards(player), player, Relics.item(Relic.HORIZON));
    }

    @Override
    protected int rewardXp() {
        return REWARD_XP;
    }

    @Override
    protected String advancement() {
        return "star_devourer";
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.PURPLE;
    }

    @Override
    public Holder<SoundEvent> music() {
        return PikoSounds.MUSIC_STAR_DEVOURER;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PikoSounds.STAR_DEVOURER_DEATH.get();
    }

    /**
     * Le serveur seul, a chaque tick. La phase suit les PV, repos compris. Au repos, il reste chez lui. Au combat : ses cibles (toutes les
     * 20 ticks), la derniere phase (la singularite avance d'abord : l'attraction lit son ecrasement), le contact (ni pendant l'eveil, ni
     * epuise), l'attraction, la devoration et les souvenirs (pas pendant l'eveil ; ceux-ci ne commencent qu'en seconde phase, les mangeurs et
     * la singularite qu'en derniere, mais une attaque en cours va a son terme), puis l'enchainement qui lance l'attaque due ; le bord et
     * l'horizon, puis un tick d'horloge ; il reste chez lui, tourne vers le joueur qu'il devore, sinon vers la cible la plus proche.
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        setPhase(phaseFor(getHealth() / getMaxHealth()));
        if (isResting()) {
            hold(null);
            return;
        }
        if (!targetsFound || tickCount % TARGET_EVERY == 0) {
            refreshTargets(server);
        }
        // l'horloge compte les ticks deja passes : rien ne frappe ni ne tire tant qu'elle est sous AWAKEN_TICKS ; epuise, seuls l'attraction,
        // l'horizon, le bord et les mangeurs deja la continuent (arbitrage 10 du plan) : le contact se tait aussi. Le contact passe avant
        // l'horizon : apres la frappe d'astre, plus forte, il ne porterait pas avant 10 ticks, alors qu'elle passe l'invulnerabilite qu'il laisse
        if (!awakening()) {
            lastPhase.tick(server, targets);
            if (!isExhausted()) {
                touch(server);
            }
            pull.tick(server, targets);
            moves.tick(server);
            memories.tick(server, targets);
            chain(server);
        }
        // les anneaux suivent l'horloge des l'eveil ; les frappes attendent sa fin
        erosion.tick(server, this, targets);
        clock++;
        ServerPlayer devoured = moves.target();
        hold(devoured != null ? devoured : nearestTarget(this));
    }

    /** A chaque tick serveur, IA ou non, repos compris : les clients voient s'il est epuise. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && looksExhausted() != isExhausted()) {
            entityData.set(DATA_EXHAUSTED, isExhausted());
        }
    }

    /** Il reste a son point d'attache, sans elan ; tourne vers {@code facing} s'il y en a un. */
    private void hold(@Nullable Entity facing) {
        Vec3 anchor = Vec3.atBottomCenterOf(home());
        if (!position().equals(anchor)) {
            setPos(anchor.x, anchor.y, anchor.z);
        }
        setDeltaMovement(Vec3.ZERO);
        if (facing != null) {
            face(facing.getX() - getX(), facing.getZ() - getZ());
        }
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

    /**
     * La cible la plus proche de {@code from} a l'horizontale, qui se bat encore ({@link #fights} : dans l'arene compris) ; a distance egale,
     * la premiere dans l'ordre des UUID (les cibles y sont rangees). Lui s'y tourne, un mangeur sans proie la chasse.
     */
    @Nullable
    ServerPlayer nearestTarget(Entity from) {
        ServerPlayer nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : targets) {
            double distance = Mth.lengthSquared(player.getX() - from.getX(), player.getZ() - from.getZ());
            if (fights(player) && distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    /**
     * Le joueur suivant a tour de role : parmi les cibles qui se battent, rangees par UUID, la premiere qui vient apres {@code last} ; s'il
     * n'y en a pas apres lui (ou sans {@code last}), la premiere. Null si personne ne se bat. La devoration et les mangeurs le suivent.
     */
    @Nullable
    ServerPlayer nextInTurn(@Nullable UUID last) {
        ServerPlayer first = null;
        ServerPlayer next = null;
        for (ServerPlayer player : targets) {
            if (!fights(player)) {
                continue;
            }
            UUID id = player.getUUID();
            if (first == null || id.compareTo(first.getUUID()) < 0) {
                first = player;
            }
            if (last != null && id.compareTo(last) > 0 && (next == null || id.compareTo(next.getUUID()) < 0)) {
                next = player;
            }
        }
        return next != null ? next : first;
    }

    /**
     * Le contact : chaque cible qui se bat encore et dont la boite touche la sienne, gonflee de {@link #CONTACT_REACH}, prend
     * {@link #CONTACT_DAMAGE} (une attaque de monstre), est en danger, puis attend {@link #CONTACT_COOLDOWN} ticks. Un coup qui ne porte
     * pas (le joueur sort d'une frappe plus forte, encore invulnerable) ne compte pas : ni danger, ni recharge, ni ecouteur ; il reessaie
     * au tick suivant. Seul un coup pare par le bouclier attend sa recharge sans compter : Minecraft use le bouclier avant de regarder
     * l'invulnerabilite, et un contact a chaque tick le briserait en deux secondes.
     */
    private void touch(ServerLevel level) {
        long now = level.getGameTime();
        nextContact.values().removeIf(next -> next <= now);
        AABB body = getBoundingBox().inflate(CONTACT_REACH);
        for (ServerPlayer player : targets) {
            if (!fights(player) || nextContact.containsKey(player.getUUID()) || !player.getBoundingBox().intersects(body)) {
                continue;
            }
            DamageSource source = damageSources().mobAttack(this);
            if (player.hurt(source, CONTACT_DAMAGE)) {
                markEndangered(player);
                nextContact.put(player.getUUID(), now + CONTACT_COOLDOWN);
                struck(player, Strike.CONTACT);
            } else if (player.isDamageSourceBlocked(source)) {
                nextContact.put(player.getUUID(), now + CONTACT_COOLDOWN);
            }
        }
    }

    /**
     * Une frappe d'astre : {@code share} des PV max du joueur ({@link AstralDamage#strike}). Si elle porte, le joueur est en danger, puis
     * l'ecouteur des tests est prevenu ; sinon rien ne compte. Vrai si elle a porte. Le contact n'y passe pas : ses degats sont normaux.
     */
    public boolean strike(ServerPlayer player, Strike kind, float share) {
        if (AstralDamage.strike(this, player, share)) {
            markEndangered(player);
            struck(player, kind);
            return true;
        }
        return false;
    }

    private static void struck(ServerPlayer player, Strike kind) {
        BiConsumer<ServerPlayer, Strike> listener = onStrike;
        if (listener != null) {
            listener.accept(player, kind);
        }
    }

    /** Un mangeur du vide tient ce joueur : son attraction double ({@link DevourerPull#EATER_FACTOR}). */
    public boolean eaterOn(ServerPlayer player) {
        return lastPhase.latched(player.getUUID());
    }

    /**
     * La singularite ecrase ce joueur : son attraction devient {@link DevourerPull#SINGULARITY}, sauf a {@link DevourerPull#REFUGE} blocs ou
     * moins de l'emprise du pylone allume.
     */
    public boolean crushes(ServerPlayer player) {
        return lastPhase.crushes(player.position());
    }

    /**
     * Ce joueur se bat encore, a cet instant : vivant, connecte, dans ce niveau, en survie ou en aventure, et dans l'arene ({@link #inArena}).
     * Chaque action d'un tick le reverifie (l'attraction, le contact, l'horizon et le bord, la devoration, les souvenirs, les mangeurs) : la
     * liste des cibles a jusqu'a {@link #TARGET_EVERY} ticks, et un joueur teleporte loin n'est plus ni attire, ni frappe, ni choisi des le
     * tick suivant. Seuls ses attaques et ses mangeurs le lisent : la recompense, les participants, les PV par joueur et le repos sont ceux
     * de StellariaBoss, qui ne passent pas par lui.
     */
    public boolean fights(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && player.level() == level() && !player.isSpectator()
                && !player.isCreative() && inArena(player);
    }

    /**
     * Les joueurs vises : vivants, en survie ou en aventure, ni machines, a 48 blocs ou moins (les participants y sont compris), tries par
     * UUID. Rafraichie toutes les {@link #TARGET_EVERY} ticks ; ses attaques travaillent sur elle.
     */
    public List<ServerPlayer> targets() {
        return targets;
    }

    /**
     * Ce joueur est dans l'arene, a cet instant : a {@link #ARENA_RANGE} blocs ou moins de lui, la portee de ses cibles. Teleporte plus loin
     * (perle, commande, pierre de retour), il en sort tout de suite, sans attendre le rafraichissement de la liste : {@link #fights} le
     * regarde, et plus rien ne le suit.
     */
    public boolean inArena(ServerPlayer player) {
        return player.distanceToSqr(this) <= (double) ARENA_RANGE * ARENA_RANGE;
    }

    /** Les cibles maintenant (la meme regle que toutes les {@link #TARGET_EVERY} ticks). */
    void refreshTargets(ServerLevel level) {
        List<ServerPlayer> found = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (fights(player) && !player.isFakePlayer()) {
                found.add(player);
            }
        }
        found.sort(Comparator.comparing(Entity::getUUID));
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
     * Au repos : l'horloge repart de zero, la phase suit les PV, les cibles et les delais du contact sont oublies, la devoration, le souvenir
     * et la singularite en cours s'arretent (l'aiguille fantome et les mangeurs sont retires, les pylones eteints, le ciel rendu) ; le Puits
     * redevient intact (sauf l'horizon).
     */
    @Override
    protected void resetPhase() {
        super.resetPhase();
        clock = 0;
        setPhase(phaseFor(getHealth() / getMaxHealth()));
        targets = List.of();
        targetsFound = false;
        nextContact.clear();
        moves.stop();
        forgetChain();
        if (level() instanceof ServerLevel server) {
            memories.stop(server);
            lastPhase.clear(server);
            erosion.restore(server, center());
        }
    }

    /** Repos, mort ou chargement : ni repit, ni tour en memoire. */
    private void forgetChain() {
        gap = 0;
        wasBusy = false;
        launched.clear();
    }

    /** Un coup qui porte s'annonce aux clients (le geste de la blessure). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            gesture(EVENT_HURT);
        }
        return hurt;
    }

    /**
     * A sa mort, il oublie ses cibles et les delais du contact (un mort n'a plus de pas d'IA), la devoration, le souvenir et la singularite
     * en cours s'arretent (l'aiguille fantome et les mangeurs sont retires, les pylones eteints, le ciel rendu), et le Puits redevient intact
     * (sauf l'horizon).
     */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel server) {
            targets = List.of();
            nextContact.clear();
            moves.stop();
            forgetChain();
            memories.stop(server);
            lastPhase.clear(server);
            erosion.restore(server, center());
        }
    }

    /** Sa mort dure {@link #DEATH_TICKS} ticks (son animation d'effondrement), puis il est retire, comme dans Minecraft apres 20. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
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
     * Client : les gestes s'arretent a la fin de leur animation, le repos joue en boucle (le modele ne le montre qu'entre les gestes), et
     * l'horloge du disque avance d'un tick multiplie par le facteur du moment ({@link #DISK_EXHAUSTED} epuise, {@link #DISK_CRUSHING}
     * pendant l'ecrasement) : un changement de vitesse ne fait pas sauter le disque.
     */
    private void updateAnimations() {
        stopAfter(emergeAnimation, EMERGE_MS);
        stopAfter(devourAnimation, DEVOUR_MS);
        stopAfter(memoryAnimation, MEMORY_MS);
        stopAfter(singularityAnimation, SINGULARITY_MS);
        stopAfter(exhaustAnimation, EXHAUST_MS);
        stopAfter(hurtAnimation, HURT_MS);
        idleAnimation.startIfStopped(tickCount);
        float factor = looksExhausted() ? DISK_EXHAUSTED : crushing() ? DISK_CRUSHING : 1f;
        diskClockO = diskClock;
        diskClock += factor;
    }

    private static void stopAfter(AnimationState state, long millis) {
        if (state.isStarted() && state.getAccumulatedTime() >= millis) {
            state.stop();
        }
    }

    /** Client : la singularite ecrase (son animation a passe l'annonce). */
    private boolean crushing() {
        return singularityAnimation.isStarted() && singularityAnimation.getAccumulatedTime() >= CRUSH_FROM_MS;
    }

    /**
     * Client : l'animation de chaque geste. La montee du vide arrete tout ; la devoration, un souvenir, la singularite et l'epuisement se
     * remplacent ; le coup recu s'ajoute (et repart du debut). Un souvenir retient son indice (la couleur de sa lumiere) ; celui de la
     * supernova lance aussi le blanchiment de la charge.
     */
    @Override
    public void handleEntityEvent(byte id) {
        int memory = id - EVENT_MEMORY;
        if (memory >= 0 && memory < DevourerMemories.Memory.values().length) {
            memoryShown = memory;
            if (memory == DevourerMemories.Memory.SUPERNOVA.ordinal()) {
                novaTick = tickCount;
            }
            startGesture(memoryAnimation);
            return;
        }
        switch (id) {
            case EVENT_EMERGE -> {
                for (AnimationState state : List.of(emergeAnimation, devourAnimation, memoryAnimation, singularityAnimation, exhaustAnimation,
                        hurtAnimation)) {
                    state.stop();
                }
                novaTick = -10 * DevourerMemories.NOVA_CHARGE;
                emergeAnimation.start(tickCount);
            }
            case EVENT_DEVOUR -> startGesture(devourAnimation);
            case EVENT_SINGULARITY -> startGesture(singularityAnimation);
            case EVENT_EXHAUST -> startGesture(exhaustAnimation);
            case EVENT_HURT -> hurtAnimation.start(tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Les gestes se remplacent : le modele additionne les animations qui jouent. */
    private void startGesture(AnimationState gesture) {
        for (AnimationState other : List.of(emergeAnimation, devourAnimation, memoryAnimation, singularityAnimation, exhaustAnimation)) {
            if (other != gesture) {
                other.stop();
            }
        }
        gesture.start(tickCount);
    }

    /** Client : un geste joue (le modele ne montre pas le repos pendant ce temps) ; le coup recu n'en est pas un. */
    public boolean gesturing() {
        return emergeAnimation.isStarted() || devourAnimation.isStarted() || memoryAnimation.isStarted() || singularityAnimation.isStarted()
                || exhaustAnimation.isStarted();
    }

    /** Client : l'indice du dernier souvenir annonce ({@link DevourerMemories.Memory#ordinal}), la couleur de sa lumiere. */
    public int memoryShown() {
        return memoryShown;
    }

    /**
     * Client : l'angle d'une bande du disque qui tourne a {@code speed} radians par tick, d'apres l'horloge du disque (ralentie a
     * l'epuisement, acceleree pendant l'ecrasement) ; le modele passe la vitesse de chaque bande.
     */
    public float diskSpin(float speed, float partialTick) {
        return (float) (Mth.lerp(partialTick, diskClockO, diskClock) * speed % (Math.PI * 2));
    }

    /**
     * Client : la part de blanc de la charge de la supernova, de 0 a son annonce a 1 au bout de {@link DevourerMemories#NOVA_CHARGE}
     * ticks ; 0 en dehors de la charge, et mort.
     */
    public float novaWhite(float partialTick) {
        float age = tickCount - novaTick + partialTick;
        if (deathTime > 0 || age < 0 || age >= DevourerMemories.NOVA_CHARGE) {
            return 0;
        }
        return age / DevourerMemories.NOVA_CHARGE;
    }

    /** Ni l'eau, ni un ventilateur de Create, ni un joueur ne le deplacent. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    /** On se cogne a lui comme a un bloc : il est la pour etre frappe, pas traverse. */
    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("phase", phase().name().toLowerCase(Locale.ROOT));
        tag.putInt("clock", clock);
    }

    /**
     * Une phase inconnue (autre version) ou absente : la premiere (elle suit de toute facon les PV des le premier tick). La devoration, les
     * souvenirs, les mangeurs et la singularite repartent a neuf : rien d'eux n'est sauve ; un pylone reste allume s'eteint au premier tick de
     * combat (pas de bloc ecrit pendant la lecture).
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
        moves.stop();
        forgetChain();
        lastPhase.forget();
        if (level() instanceof ServerLevel server) {
            memories.stop(server);
        }
    }
}
