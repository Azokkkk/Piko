package fr.piko.stellaria.boss.archon;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoParticles;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DecorBlock;
import fr.piko.stellaria.TallDecorBlock;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.entity.StellarSentinel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * L'Archonte, pretresse des astres, premier boss de la suite de Stellaria. Trois phases :
 * <ul>
 * <li>{@link Phase#CALM} : une salve de lances de lumiere toutes les 5 s, sous 1 a 3 joueurs selon le groupe, et une orbe de
 * priere toutes les 3 s ;</li>
 * <li>{@link Phase#SHIELDED}, sous 50 % de ses PV : elle prie dans une bulle, invulnerable, et quatre sentinelles liees naissent
 * au-dessus des cristaux des coins de la chambre forte ;</li>
 * <li>{@link Phase#UNBOUND}, les quatre mortes (suivies par leur UUID, meme loin ou dans un chunk pas encore charge) : la bulle
 * eclate ; elle se teleporte dans la chambre toutes les 5 s et ses lances tombent deux par cible.</li>
 * </ul>
 * Chaque attaque s'annonce par des particules ; aucune ne casse de bloc, et elle n'attaque pas au contact. Le rythme des attaques
 * demande une cible (son IA) ; les lances deja annoncees, les phases et la bulle tournent aussi sans IA.
 */
public class Archon extends StellariaBoss {
    /** La chambre forte fait 13 x 13 blocs : 6 de chaque cote du centre. */
    public static final int ARENA_RADIUS = 6;
    public static final int REWARD_XP = 300;
    /** Les sentinelles liees naissent a home + (+-4, 1, +-4) : au-dessus des cristaux des coins de la chambre forte. */
    public static final int SENTINEL_OFFSET = 4;
    /** PV d'une sentinelle liee, avant le facteur du groupe. */
    public static final double SENTINEL_HEALTH = 30;
    /** Ticks entre le cercle dore d'une lance et sa chute. */
    public static final int LANCE_DELAY = 30;
    public static final double LANCE_RADIUS = 1.5;
    public static final float LANCE_DAMAGE = 10;
    public static final float ORB_DAMAGE = 6;
    /** Une orbe renvoyee lui enleve cette part de ses PV max. */
    public static final float ORB_SHARE = 0.04f;
    /** Le rythme du combat : un pas toutes les 20 ticks, avec une cible. */
    public static final int COMBAT_STEP = 20;
    public static final int LANCE_EVERY = 100;
    public static final int ORB_EVERY = 60;
    /** Ticks entre le geste de l'orbe et son depart : le lancer culmine a 0,42 s dans l'animation (8 ticks). */
    public static final int ORB_RELEASE_DELAY = 8;
    public static final int TELEPORT_EVERY = 100;
    /** Une salve vise au plus 3 joueurs (autant que de participants). */
    public static final int MAX_LANCE_TARGETS = 3;
    /** Liberee, sa seconde lance tombe a cette distance de la premiere : deux cercles qui se touchent. */
    public static final double LANCE_SPREAD = 3;
    /** Elle se teleporte a home +- 4 en x et en z. */
    public static final int TELEPORT_RANGE = 4;
    /** Un point d'arrivee est cherche de 2 blocs au-dessus de home a 3 en dessous : dans la chambre forte, jusqu'au sol. */
    private static final int SCAN_UP = 2;
    private static final int SCAN_DOWN = 3;
    private static final int TELEPORT_TRIES = 12;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.3f), 1.2f);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED = SynchedEntityData.defineId(Archon.class, EntityDataSerializers.BOOLEAN);
    /** Evenements d'entite envoyes aux clients : l'animation a jouer. */
    public static final byte EVENT_AWAKEN = 70, EVENT_LANCES = 71, EVENT_ORB = 72, EVENT_TELEPORT = 73, EVENT_HURT = 74;
    /** Duree des animations jouees une fois (ses animations JSON), en millisecondes. */
    private static final long AWAKEN_MS = 2400, LANCES_MS = 1600, ORB_MS = 1000, TELEPORT_MS = 900, HURT_MS = 450;
    /** A ce tick de sa mort, son halo eclate en poussiere d'etoiles. */
    private static final int HALO_BURST_TICK = 15;

    public enum Phase { CALM, SHIELDED, UNBOUND }

    /** La statue dont elle est sortie, a remettre quand elle disparait ; rien si on l'a invoquee autrement. */
    @Nullable
    private ArchonSummon.Statue statue;
    private Phase phase = Phase.CALM;
    /** Lances annoncees, pas encore tombees (perdues a la sauvegarde : elles ne durent que 30 ticks). */
    private final List<Lance> lances = new ArrayList<>();
    /** Orbes dont le geste est joue, pas encore parties (perdues a la sauvegarde : elles n'attendent que 8 ticks). */
    private final List<PendingOrb> orbs = new ArrayList<>();
    private int lanceTimer;
    private int orbTimer;
    private int teleportTimer;
    /**
     * Ses sentinelles liees pas encore vues mortes, par UUID (gardees en NBT) : la bulle tient tant qu'il en reste une. Une
     * sentinelle introuvable n'est pas morte : attiree hors de la chambre, ou dans un chunk dont les entites ne sont pas encore
     * chargees (redemarrage, chambre a cheval sur deux chunks), elle vit peut-etre.
     */
    private final Set<UUID> sentinels = new LinkedHashSet<>();
    /** Celles deja trouvees dans le niveau (pas en NBT) : leur mort ou leur retrait se lit sur elles, meme hors des chunks charges. */
    private final Map<UUID, StellarSentinel> foundSentinels = new HashMap<>();
    /** Relue en priere d'une sauvegarde sans liste de sentinelles : elle reprendra ses sentinelles liees vivantes autour d'elle. */
    private boolean adoptSentinels;
    // Animations, cote client (ArchonModel) : le repos tourne toujours, la priere tant qu'elle est dans sa bulle, les autres a
    // leur evenement ; la mort suit deathTime
    public final AnimationState awakenAnimation = new AnimationState();
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState lancesAnimation = new AnimationState();
    public final AnimationState orbAnimation = new AnimationState();
    public final AnimationState prayAnimation = new AnimationState();
    public final AnimationState teleportAnimation = new AnimationState();
    public final AnimationState hurtAnimation = new AnimationState();

    public Archon(EntityType<? extends Archon> type, Level level) {
        super(type, level);
    }

    /** 800 PV avant le bonus du groupe, armure 10, aucun recul. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 800).add(Attributes.ARMOR, 10)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.FLYING_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Elle vise qui la frappe, sinon le joueur le plus proche qu'elle voit. */
    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public Holder<SoundEvent> music() {
        return PikoSounds.MUSIC_ARCHON;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return PikoSounds.ARCHON_AMBIENT.get();
    }

    /** Sa voix dure 3 s : un murmure toutes les dix secondes environ, pas plus. */
    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return PikoSounds.ARCHON_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PikoSounds.ARCHON_DEATH.get();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SHIELDED, false);
    }

    @Override
    protected int arenaRadius() {
        return ARENA_RADIUS;
    }

    /** Le centre de la chambre forte, son point d'attache. */
    @Override
    protected BlockPos returnPoint() {
        return home();
    }

    /** Le sol de la chambre forte, 3 blocs sous son centre. */
    @Override
    protected int arenaFloorY() {
        return home().getY() - ArchonSummon.FLOOR_DEPTH;
    }

    /** Le halo et le trophee. */
    @Override
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> rewardTable() {
        return fr.piko.api.boss.PikoBossRewards.ARCHON;
    }

    @Override
    protected int rewardXp() {
        return REWARD_XP;
    }

    @Override
    protected String advancement() {
        return "archon";
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    // ------------------------------------------------------------------------------------------------ phases

    public Phase phase() {
        return phase;
    }

    /** Dans sa bulle, invulnerable : vrai sur le client aussi (pour le modele). */
    public boolean isShielded() {
        return entityData.get(DATA_SHIELDED);
    }

    private void setPhase(Phase next) {
        phase = next;
        entityData.set(DATA_SHIELDED, next == Phase.SHIELDED);
    }

    /** Dans sa bulle, elle refuse tout coup, sauf {@code /kill}. Un coup accepte qui ne la tue pas la fait reculer (animation). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isShielded() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive()) {
            level().broadcastEntityEvent(this, EVENT_HURT);
        }
        return hurt;
    }

    /**
     * Les lances annoncees tombent, et les phases avancent : sous la moitie de ses PV (pas au repos, ou elle reprendrait sa priere
     * seule), la bulle ; ses sentinelles liees toutes vues mortes ou retirees (suivies a chaque tick, decide toutes les 20 ticks),
     * la liberation. Dans {@code aiStep} : sans IA aussi.
     */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server) || !isAlive()) {
            return;
        }
        tickLances(server);
        tickOrbs(server);
        if (phase == Phase.CALM && !isResting() && getHealth() < getMaxHealth() / 2) {
            raiseShield(server);
        } else if (phase == Phase.SHIELDED) {
            if (tickCount % 10 == 0) {
                bubble(server);
            }
            trackSentinels(server);
            if (tickCount % COMBAT_STEP == 0 && !adoptSentinels && sentinels.isEmpty()) {
                breakShield(server);
            }
        }
    }

    /** La bulle : quatre sentinelles liees, une au-dessus de chaque cristal des coins, avec 30 PV x le facteur du groupe. */
    private void raiseShield(ServerLevel server) {
        setPhase(Phase.SHIELDED);
        // elle prie : le lancer en cours est perdu
        orbs.clear();
        forgetSentinels();
        playSound(PikoSounds.ARCHON_SHIELD.get(), 1.5f, 1f);
        double health = SENTINEL_HEALTH * healthFactor(participants().size());
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                StellarSentinel sentinel = PikoEntities.SENTINEL.get().create(server);
                if (sentinel == null) {
                    continue;
                }
                Vec3 spot = sentinelSpot(sentinel, home().offset(dx * SENTINEL_OFFSET, 1, dz * SENTINEL_OFFSET));
                sentinel.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
                sentinel.bindTo(getUUID());
                AttributeInstance maxHealth = sentinel.getAttribute(Attributes.MAX_HEALTH);
                if (maxHealth != null) {
                    maxHealth.setBaseValue(health);
                }
                sentinel.setHealth(sentinel.getMaxHealth());
                if (server.addFreshEntity(sentinel)) {
                    sentinels.add(sentinel.getUUID());
                    foundSentinels.put(sentinel.getUUID(), sentinel);
                    server.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 0.6, spot.z, 20, 0.3, 0.4, 0.3, 0.05);
                }
            }
        }
        bubble(server);
    }

    private void breakShield(ServerLevel server) {
        setPhase(Phase.UNBOUND);
        teleportTimer = 0;
        Vec3 center = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 60, 0.8, 1.0, 0.8, 0.15);
    }

    /** Une sphere de points dores autour d'elle. */
    private void bubble(ServerLevel server) {
        Vec3 center = getBoundingBox().getCenter();
        double radius = getBbHeight() * 0.7;
        for (int i = 0; i < 24; i++) {
            double y = 1 - 2 * (i + 0.5) / 24;
            double ring = Math.sqrt(1 - y * y);
            double angle = i * 2.39996 + tickCount * 0.05;
            server.sendParticles(GOLD, center.x + Math.cos(angle) * ring * radius, center.y + y * radius,
                    center.z + Math.sin(angle) * ring * radius, 1, 0, 0, 0, 0);
        }
    }

    /**
     * {@code wanted} s'il est libre pour {@code sentinel} ; sinon le premier endroit libre en descendant sa colonne jusqu'au sol de
     * la chambre (aucune ne nait dans un pilier ou un cristal) ; sinon au-dessus de chez elle.
     */
    private Vec3 sentinelSpot(StellarSentinel sentinel, BlockPos wanted) {
        for (int y = wanted.getY(); y >= home().getY() - SCAN_DOWN; y--) {
            Vec3 spot = freeAt(sentinel, wanted.getX(), y, wanted.getZ());
            if (spot != null) {
                return spot;
            }
        }
        return Vec3.atBottomCenterOf(home().above());
    }

    /**
     * En priere, a chaque tick : chaque sentinelle liee est cherchee par son UUID. Trouvee, elle est gardee, et oubliee des
     * qu'elle meurt ou qu'elle est retiree pour de bon. Introuvable, elle n'est pas morte : la bulle l'attend. Dechargee avec son
     * chunk, elle reviendra (un autre objet, le meme UUID) : on la cherchera de nouveau.
     */
    private void trackSentinels(ServerLevel server) {
        if (adoptSentinels && vaultEntitiesLoaded(server)) {
            // une ancienne sauvegarde ne dit pas qui sont ses sentinelles : elle reprend celles qui vivent, liees a elle
            adoptSentinels = false;
            for (StellarSentinel sentinel : boundSentinels()) {
                if (sentinel.isAlive()) {
                    sentinels.add(sentinel.getUUID());
                    foundSentinels.put(sentinel.getUUID(), sentinel);
                }
            }
        }
        Iterator<UUID> ids = sentinels.iterator();
        while (ids.hasNext()) {
            UUID id = ids.next();
            StellarSentinel sentinel = foundSentinels.get(id);
            if (sentinel != null && sentinel.getRemovalReason() == RemovalReason.UNLOADED_TO_CHUNK) {
                foundSentinels.remove(id);
                sentinel = null;
            }
            if (sentinel == null && server.getEntity(id) instanceof StellarSentinel loaded) {
                foundSentinels.put(id, loaded);
                sentinel = loaded;
            }
            // morte, en train de mourir, tuee, retiree ou partie dans une autre dimension
            if (sentinel != null && !sentinel.isAlive()) {
                ids.remove();
                foundSentinels.remove(id);
            }
        }
    }

    /** Les entites des chunks de la chambre forte (chez elle +- le rayon de l'arene) sont-elles chargees ? */
    private boolean vaultEntitiesLoaded(ServerLevel server) {
        BlockPos home = home();
        int minX = SectionPos.blockToSectionCoord(home.getX() - ARENA_RADIUS), maxX = SectionPos.blockToSectionCoord(home.getX() + ARENA_RADIUS);
        int minZ = SectionPos.blockToSectionCoord(home.getZ() - ARENA_RADIUS), maxZ = SectionPos.blockToSectionCoord(home.getZ() + ARENA_RADIUS);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!server.areEntitiesLoaded(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Les sentinelles liees a elle dans le niveau, jusqu'a 48 blocs de chez elle. */
    private List<StellarSentinel> boundSentinels() {
        return level().getEntitiesOfClass(StellarSentinel.class, new AABB(home()).inflate(ARENA_RANGE),
                sentinel -> getUUID().equals(sentinel.boundTo()));
    }

    /** Ne suit plus aucune sentinelle. */
    private void forgetSentinels() {
        sentinels.clear();
        foundSentinels.clear();
        adoptSentinels = false;
    }

    /**
     * Retire ses sentinelles liees (au repos, a sa mort, quand elle disparait) : celles qu'elle a trouvees, meme egarees hors des
     * chunks charges, et celles liees a elle jusqu'a 48 blocs.
     */
    private void dismissSentinels() {
        for (StellarSentinel sentinel : foundSentinels.values()) {
            sentinel.discard();
        }
        for (StellarSentinel sentinel : boundSentinels()) {
            sentinel.discard();
        }
        forgetSentinels();
    }

    /** Au repos : plus de sentinelles ni de lances en attente, retour au calme. */
    @Override
    protected void resetPhase() {
        dismissSentinels();
        lances.clear();
        orbs.clear();
        lanceTimer = 0;
        orbTimer = 0;
        teleportTimer = 0;
        setPhase(Phase.CALM);
    }

    // ------------------------------------------------------------------------------------------------ attaques

    /** Le rythme, toutes les 20 ticks avec un joueur a viser : rien en priere ; sinon lances, orbe, et liberee, teleportation. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Player target = aimedPlayer();
        if (target == null) {
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % COMBAT_STEP != 0 || phase == Phase.SHIELDED) {
            return;
        }
        if (phase == Phase.UNBOUND && (teleportTimer += COMBAT_STEP) >= TELEPORT_EVERY) {
            teleportTimer = 0;
            teleportInArena();
        }
        if ((lanceTimer += COMBAT_STEP) >= LANCE_EVERY) {
            lanceTimer = 0;
            castLances(lanceCenters(target));
        }
        if ((orbTimer += COMBAT_STEP) >= ORB_EVERY) {
            orbTimer = 0;
            launchOrb(target);
        }
    }

    /**
     * Le joueur qu'elle vise, ses lances et ses orbes ne touchant que des joueurs : sa cible si c'en est un. Sinon (le loup ou le
     * PikoCat qui l'a frappee, un monstre), le maitre de l'animal s'il est un vrai joueur a 48 blocs, ou a defaut le joueur de la
     * chambre forte le plus proche ; il devient sa cible. Rien sans cible vivante ni joueur a viser.
     */
    @Nullable
    private Player aimedPlayer() {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            return null;
        }
        if (target instanceof Player player) {
            return player;
        }
        Player aimed = target instanceof OwnableEntity pet && pet.getOwner() instanceof Player owner && aimable(owner)
                ? owner
                : arenaPlayers().stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        setTarget(aimed);
        return aimed;
    }

    /** Un vrai joueur vivant (ni spectateur, ni creatif, ni machine) a 48 blocs de chez elle. */
    private boolean aimable(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.isFakePlayer() && player.level() == level()
                && player.position().distanceToSqr(Vec3.atBottomCenterOf(home())) <= (double) ARENA_RANGE * ARENA_RANGE;
    }

    /** Sous sa cible et d'autres joueurs de la chambre, autant que de participants (1 a 3) ; liberee, une seconde lance a cote. */
    private List<Vec3> lanceCenters(Player target) {
        List<Player> aimed = new ArrayList<>(List.of(target));
        List<Player> others = arenaPlayers();
        others.remove(target);
        Util.shuffle(others, random);
        int count = Mth.clamp(participants().size(), 1, MAX_LANCE_TARGETS);
        for (Player other : others) {
            if (aimed.size() >= count) {
                break;
            }
            aimed.add(other);
        }
        List<Vec3> centers = new ArrayList<>();
        for (Player player : aimed) {
            centers.add(player.position());
            if (phase == Phase.UNBOUND) {
                double angle = random.nextDouble() * Math.PI * 2;
                centers.add(player.position().add(Math.cos(angle) * LANCE_SPREAD, 0, Math.sin(angle) * LANCE_SPREAD));
            }
        }
        return centers;
    }

    /** Les vrais joueurs vivants de la chambre forte (ni spectateur, ni creatif, ni machine). */
    private List<Player> arenaPlayers() {
        Vec3 center = Vec3.atBottomCenterOf(home());
        List<Player> found = new ArrayList<>();
        for (Player player : level().players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.isFakePlayer()
                    && Math.abs(player.getX() - center.x) <= ARENA_RADIUS + 1 && Math.abs(player.getZ() - center.z) <= ARENA_RADIUS + 1
                    && Math.abs(player.getY() - center.y) <= ARENA_RADIUS) {
                found.add(player);
            }
        }
        return found;
    }

    /**
     * Annonce une lance sur chaque centre : un cercle dore de 1,5 bloc de rayon, puis, {@link #LANCE_DELAY} ticks plus tard, la
     * lance, 10 degats magiques (les siens) a chaque vrai joueur dans le cercle.
     */
    public void castLances(List<Vec3> centers) {
        level().broadcastEntityEvent(this, EVENT_LANCES);
        long strike = level().getGameTime() + LANCE_DELAY;
        for (Vec3 center : centers) {
            lances.add(new Lance(center, strike));
            if (level() instanceof ServerLevel server) {
                circle(server, center);
                // le sifflement dure autant que le delai : son impact tombe avec la lance
                soundAt(server, PikoSounds.ARCHON_LANCE.get(), center.x, center.y, center.z);
            }
        }
    }

    /** Les centres des lances annoncees, pas encore tombees. */
    public List<Vec3> pendingLances() {
        return lances.stream().map(Lance::center).toList();
    }

    private void tickLances(ServerLevel server) {
        long now = server.getGameTime();
        Iterator<Lance> pending = lances.iterator();
        while (pending.hasNext()) {
            Lance lance = pending.next();
            if (now >= lance.strikeAt()) {
                strike(server, lance.center());
                pending.remove();
            } else if ((lance.strikeAt() - now) % 5 == 0) {
                circle(server, lance.center());
            }
        }
    }

    private static void circle(ServerLevel server, Vec3 center) {
        for (int i = 0; i < 20; i++) {
            double angle = i * Math.PI * 2 / 20;
            server.sendParticles(GOLD, center.x + Math.cos(angle) * LANCE_RADIUS, center.y + 0.1, center.z + Math.sin(angle) * LANCE_RADIUS,
                    1, 0, 0, 0, 0);
        }
    }

    private void strike(ServerLevel server, Vec3 center) {
        for (int i = 0; i < 12; i++) {
            server.sendParticles(ParticleTypes.END_ROD, center.x, center.y + i * 0.5, center.z, 1, 0.05, 0.1, 0.05, 0);
        }
        server.sendParticles(GOLD, center.x, center.y + 0.2, center.z, 30, 0.7, 0.1, 0.7, 0);
        DamageSource source = damageSources().indirectMagic(this, this);
        for (ServerPlayer player : server.players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isFakePlayer() && inLance(player.position(), center)) {
                player.hurt(source, LANCE_DAMAGE);
            }
        }
    }

    /** Dans le cercle (a moins de 1,5 bloc a l'horizontale) et dans la colonne de la lance (d'un bloc sous le centre a trois au-dessus). */
    private static boolean inLance(Vec3 feet, Vec3 center) {
        double dy = feet.y - center.y;
        return Mth.lengthSquared(feet.x - center.x, feet.z - center.z) < LANCE_RADIUS * LANCE_RADIUS && dy >= -1 && dy <= 3;
    }

    /**
     * Annonce une orbe de priere vers {@code target} : le geste se joue tout de suite, l'orbe part {@link #ORB_RELEASE_DELAY} ticks
     * plus tard, quand le lancer culmine. Rien si, d'ici la, elle est morte, au repos ou en priere, ou si sa cible a disparu.
     */
    public void launchOrb(LivingEntity target) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        server.broadcastEntityEvent(this, EVENT_ORB);
        orbs.add(new PendingOrb(target, server.getGameTime() + ORB_RELEASE_DELAY));
    }

    private void tickOrbs(ServerLevel server) {
        long now = server.getGameTime();
        Iterator<PendingOrb> pending = orbs.iterator();
        while (pending.hasNext()) {
            PendingOrb orb = pending.next();
            if (now >= orb.releaseAt()) {
                pending.remove();
                releaseOrb(server, orb.target());
            }
        }
    }

    /** Un de ses sons, en un point du niveau (la ou tombe une lance, la ou part une orbe) ; rien si elle est muette. */
    private void soundAt(ServerLevel server, SoundEvent sound, double x, double y, double z) {
        if (!isSilent()) {
            server.playSound(null, x, y, z, sound, getSoundSource(), 1f, 1f);
        }
    }

    /** L'orbe part de ses mains, un bloc devant elle, vers la position de sa cible a cet instant. */
    private void releaseOrb(ServerLevel server, LivingEntity target) {
        if (!target.isAlive() || target.level() != server) {
            return;
        }
        Vec3 hands = position().add(0, getBbHeight() * 0.6, 0);
        Vec3 toward = target.getBoundingBox().getCenter().subtract(hands);
        Vec3 heading = toward.lengthSqr() > 1.0E-6 ? toward.normalize() : getLookAngle();
        Vec3 start = hands.add(heading);
        PrayerOrb orb = new PrayerOrb(server, this, target);
        orb.moveTo(start.x, start.y - orb.getBbHeight() / 2, start.z, getYRot(), 0);
        orb.setDeltaMovement(heading.scale(PrayerOrb.SPEED));
        server.addFreshEntity(orb);
        server.sendParticles(ParticleTypes.END_ROD, start.x, start.y, start.z, 16, 0.25, 0.25, 0.25, 0.04);
        soundAt(server, PikoSounds.ARCHON_ORB.get(), start.x, start.y, start.z);
    }

    /** Une orbe renvoyee par {@code deflector} la touche ; voir {@link #hurtByOrb(ServerPlayer, Entity)}. */
    public void hurtByOrb(ServerPlayer deflector) {
        hurtByOrb(deflector, deflector);
    }

    /**
     * L'orbe {@code orb}, renvoyee par {@code deflector}, la touche : 4 % de ses PV max, en magie (qui passe l'armure), par
     * {@link #hurt} et au nom de ce joueur : son delai, les participants et les plafonds s'appliquent.
     */
    public void hurtByOrb(ServerPlayer deflector, Entity orb) {
        hurt(damageSources().indirectMagic(orb, deflector), getMaxHealth() * ORB_SHARE);
    }

    /**
     * Vers un point au hasard a home +- 4 en x et en z, pose sur le sol (sol + 1), ou elle ne touche aucun bloc ; apres quelques
     * essais sans place, chez elle.
     */
    public void teleportInArena() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        // avant le saut : le client la defait en etoiles la ou elle etait
        server.broadcastEntityEvent(this, EVENT_TELEPORT);
        Vec3 from = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 30, 0.4, 0.8, 0.4, 0.05);
        BlockPos home = home();
        Vec3 spot = null;
        for (int i = 0; i < TELEPORT_TRIES && spot == null; i++) {
            spot = groundSpot(home.getX() + random.nextInt(2 * TELEPORT_RANGE + 1) - TELEPORT_RANGE,
                    home.getZ() + random.nextInt(2 * TELEPORT_RANGE + 1) - TELEPORT_RANGE);
        }
        if (spot == null) {
            returnHome();
        } else {
            teleportTo(spot.x, spot.y, spot.z);
            setDeltaMovement(Vec3.ZERO);
            getNavigation().stop();
        }
        Vec3 to = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 30, 0.4, 0.8, 0.4, 0.05);
        // la ou elle se reforme : le son va de la dissolution au tintement
        playSound(PikoSounds.ARCHON_TELEPORT.get(), 1f, 1f);
    }

    /** Le plus haut point de la colonne (x, z), de home + 2 a home - 3, pose sur un bloc et ou elle ne touche rien ; ou rien. */
    @Nullable
    private Vec3 groundSpot(int x, int z) {
        for (int y = home().getY() + SCAN_UP; y >= home().getY() - SCAN_DOWN; y--) {
            BlockPos below = new BlockPos(x, y - 1, z);
            if (!level().getBlockState(below).getCollisionShape(level(), below).isEmpty()) {
                Vec3 spot = freeAt(this, x, y, z);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** Les pieds de {@code entity} au centre de la colonne (x, z), a la hauteur y, si sa boite n'y touche aucun bloc ; ou rien. */
    @Nullable
    private Vec3 freeAt(Entity entity, int x, int y, int z) {
        Vec3 spot = new Vec3(x + 0.5, y, z + 0.5);
        return level().noCollision(entity, entity.getDimensions(entity.getPose()).makeBoundingBox(spot)) ? spot : null;
    }

    // ------------------------------------------------------------------------------------------------ animations (client)

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            updateAnimations();
        }
    }

    /** Le repos des qu'aucune base ne joue (eveil, priere, mort) ; les animations d'un coup s'arretent a leur fin. */
    private void updateAnimations() {
        prayAnimation.animateWhen(isShielded() && isAlive(), tickCount);
        stopAfter(awakenAnimation, AWAKEN_MS);
        stopAfter(lancesAnimation, LANCES_MS);
        stopAfter(orbAnimation, ORB_MS);
        stopAfter(teleportAnimation, TELEPORT_MS);
        stopAfter(hurtAnimation, HURT_MS);
        idleAnimation.animateWhen(deathTime == 0 && !awakenAnimation.isStarted() && !prayAnimation.isStarted(), tickCount);
        if (deathTime == HALO_BURST_TICK) {
            burstHalo();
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
            case EVENT_AWAKEN -> awakenAnimation.start(tickCount);
            case EVENT_LANCES -> startGesture(lancesAnimation);
            case EVENT_ORB -> startGesture(orbAnimation);
            case EVENT_TELEPORT -> {
                startGesture(teleportAnimation);
                scatterStars();
            }
            // un coup recu se superpose aux gestes (il bouge peu), mais ne redemarre pas tant qu'il joue : a plusieurs, elle ne
            // tressaillirait plus sans arret
            case EVENT_HURT -> hurtAnimation.startIfStopped(tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /**
     * Lances, orbe et teleportation se remplacent : le modele additionne les animations qui jouent, et deux gestes l'un sur
     * l'autre fermeraient les bras (jusqu'a -210 degres).
     */
    private void startGesture(AnimationState gesture) {
        for (AnimationState other : List.of(lancesAnimation, orbAnimation, teleportAnimation)) {
            if (other != gesture) {
                other.stop();
            }
        }
        gesture.start(tickCount);
    }

    /** Teleportation : elle se defait en poussiere d'etoiles la ou elle etait (l'evenement arrive avant le saut). */
    private void scatterStars() {
        for (int i = 0; i < 24; i++) {
            double y = getY() + random.nextDouble() * getBbHeight();
            double angle = random.nextDouble() * Mth.TWO_PI;
            double radius = 0.2 + random.nextDouble() * 0.4;
            level().addParticle(PikoParticles.STARDUST.get(), getX() + Math.cos(angle) * radius, y, getZ() + Math.sin(angle) * radius,
                    Math.cos(angle) * 0.03, 0.01 + random.nextDouble() * 0.03, Math.sin(angle) * 0.03);
        }
    }

    /** Mort : son halo, derriere sa tete, eclate en un anneau de poussiere d'etoiles. */
    private void burstHalo() {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        // derriere la tete : 0,4 bloc a l'oppose de son regard, a 2,35 blocs du sol
        double cx = getX() + Mth.sin(yaw) * 0.4, cy = getY() + 2.35, cz = getZ() - Mth.cos(yaw) * 0.4;
        double rightX = Mth.cos(yaw), rightZ = Mth.sin(yaw);
        for (int i = 0; i < 32; i++) {
            double angle = i * Mth.TWO_PI / 32;
            double side = Math.cos(angle), up = Math.sin(angle);
            level().addParticle(PikoParticles.STARDUST.get(), cx + side * rightX * 0.5, cy + up * 0.5, cz + side * rightZ * 0.5,
                    side * rightX * 0.08, up * 0.08, side * rightZ * 0.08);
        }
    }

    // ------------------------------------------------------------------------------------------------ statue, mort, sauvegarde

    public void setStatue(ArchonSummon.Statue statue) {
        this.statue = statue;
    }

    @Nullable
    public ArchonSummon.Statue statue() {
        return statue;
    }

    /** A sa mort, ses sentinelles liees disparaissent avec elle. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel) {
            dismissSentinels();
        }
    }

    /**
     * Morte ou retiree, elle remet sa statue : les deux moities, tournees comme avant ; ses sentinelles liees s'en vont. Pas au
     * dechargement d'un chunk (elle reviendrait en double au rechargement, avec l'Archonte relue), pas sur un bloc pose
     * entre-temps, et une seule fois.
     */
    @Override
    public void remove(RemovalReason reason) {
        boolean first = !isRemoved();
        super.remove(reason);
        if (first && reason.shouldDestroy() && level() instanceof ServerLevel server) {
            dismissSentinels();
            restoreStatue(server);
        }
    }

    private void restoreStatue(ServerLevel server) {
        if (statue == null) {
            return;
        }
        BlockPos lower = statue.lower();
        if (!server.getBlockState(lower).isAir() || !server.getBlockState(lower.above()).isAir()) {
            return;
        }
        int flags = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;
        BlockState bottom = PikoBlocks.STAR_STATUE.get().defaultBlockState().setValue(DecorBlock.FACING, statue.facing());
        server.setBlock(lower, bottom, flags);
        server.setBlock(lower.above(), bottom.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER), flags);
        statue = null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (statue != null) {
            tag.putLong("statue", statue.lower().asLong());
            tag.putByte("statue_facing", (byte) statue.facing().get2DDataValue());
        }
        tag.putString("phase", phase.name().toLowerCase(Locale.ROOT));
        ListTag ids = new ListTag();
        for (UUID id : sentinels) {
            ids.add(NbtUtils.createUUID(id));
        }
        tag.put("sentinels", ids);
    }

    /**
     * Une ancienne sauvegarde n'a ni statue ni phase : elle se relit sans statue, calme. Relue en priere sans liste de
     * sentinelles, elle reprendra celles qui vivent autour d'elle, une fois la chambre chargee.
     */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        statue = tag.contains("statue", Tag.TAG_LONG)
                ? new ArchonSummon.Statue(BlockPos.of(tag.getLong("statue")), Direction.from2DDataValue(tag.getByte("statue_facing")))
                : null;
        Phase saved = Phase.CALM;
        for (Phase candidate : Phase.values()) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(tag.getString("phase"))) {
                saved = candidate;
            }
        }
        setPhase(saved);
        forgetSentinels();
        for (Tag id : tag.getList("sentinels", Tag.TAG_INT_ARRAY)) {
            sentinels.add(NbtUtils.loadUUID(id));
        }
        adoptSentinels = saved == Phase.SHIELDED && !tag.contains("sentinels", Tag.TAG_LIST);
    }

    /** Une lance annoncee : son centre et le temps de jeu de sa chute. */
    private record Lance(Vec3 center, long strikeAt) {}

    /** Une orbe annoncee : sa cible et le temps de jeu de son depart. */
    private record PendingOrb(LivingEntity target, long releaseAt) {}
}
