package fr.piko.stellaria.boss;

import fr.piko.Piko;
import fr.piko.registry.PikoDamageTypes;
import fr.piko.stellaria.StellariaAdvancements;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Socle commun des boss de Stellaria. Comme le Gardien : vol sans gravite, jamais de disparition ni de changement de
 * dimension, pas de degats de chute, un point d'attache garde en NBT. En plus :
 * <ul>
 * <li>les PV suivent le groupe : base x (1 + 0,5 x (joueurs - 1)), au plus 8 joueurs comptes ;</li>
 * <li>seuls les vrais joueurs a 48 blocs ou moins comptent (eux, leurs projectiles, leurs animaux) ; les degats d'effet sans
 * source (feu, poison, wither) comptent sans faire de participant ;</li>
 * <li>le delai entre deux coups est compte par joueur (animaux compris), pas pour tout le monde comme dans Minecraft : un
 * groupe additionne ses degats ;</li>
 * <li>plafonds : 5 % des PV max par coup, 10 % par fenetre glissante de 20 ticks, tous joueurs confondus ;</li>
 * <li>l'arene : repos quand personne n'est la, retour des participants tombes, retour du boss s'il sort de son arene, ni
 * vehicule ni laisse, barre de boss pour les joueurs a 48 blocs ;</li>
 * <li>la victoire : chaque participant present recoit les recompenses du boss, son XP et son progres. Pas de butin au sol ;</li>
 * <li>pas de mort hors des degats : une execution (l'affixe Executing d'Apotheosis) lui rend ses PV.</li>
 * </ul>
 * Le travail est partage : {@link BossDamage} (credit, delai, plafonds, participants), {@link BossArena} (point d'attache, repos,
 * retours) et {@link BossRewards} (victoire) ; cette classe garde ce qui touche l'entite elle-meme.
 */
public abstract class StellariaBoss extends Monster {
    public static final int ARENA_RANGE = 48;
    public static final int MAX_PLAYERS = 8;
    public static final float HIT_CAP = 0.05f;
    public static final float SECOND_CAP = 0.10f;
    public static final int PLAYER_COOLDOWN = 10;
    /** Ticks sans joueur a 48 blocs avant le repos. */
    public static final int REST_DELAY = 600;
    /** PV regagnes au repos, en part des PV max par seconde. */
    public static final float REST_HEAL = 0.02f;
    /** Un participant plus bas que le sol de l'arene de plus de ces blocs, dans sa colonne, est ramene au point de retour. */
    public static final int FALL_DEPTH = 16;
    public static final float RETURN_DAMAGE = 4;
    public static final int RETURN_SLOW_FALLING = 60;
    public static final int RETURN_BLINDNESS = 20;
    /** Epuise, un boss subit le double des degats, et ses deux plafonds (par coup et par seconde) doublent aussi. */
    public static final float EXHAUSTED_DAMAGE = 2f;
    /** Un joueur en danger (pousse vers le vide par une attaque du boss) est ramene comme un participant pendant ces ticks. */
    public static final int ENDANGERED_TICKS = 200;
    /** Le boss revient a son point d'attache au-dela de son rayon d'arene plus cette marge. */
    public static final int ESCAPE_MARGIN = 8;
    /**
     * Un objet tombe de l'arene est cherche jusqu'a ces blocs sous la limite du retour ({@link #FALL_DEPTH} sous le sol) : parti du sol
     * sans elan, il met une trentaine de ticks a traverser cette tranche, plus que la cadence de 20 ticks du retour.
     */
    public static final int ITEM_SEARCH_DEPTH = 48;
    private static final ResourceLocation GROUP_HEALTH = Piko.id("boss_group");

    /** Credit, delai par joueur, plafonds et participants. */
    final BossDamage damage = new BossDamage();
    /** Point d'attache, repos et retours d'arene. */
    private final BossArena arena = new BossArena(this);
    /** Barre de boss, creee au premier tick serveur (sa couleur vient de la sous-classe). */
    @Nullable
    private ServerBossEvent bar;
    /**
     * Ses derniers PV au-dessus de zero (chaque changement les ecrit, des le constructeur de LivingEntity : pas d'initialiseur) :
     * une execution les lui rend.
     */
    private float lastHealth;
    /** L'heure de jeu ou l'epuisement finit (0 : jamais epuise). */
    private long exhaustedUntil;

    protected StellariaBoss(EntityType<? extends StellariaBoss> type, Level level) {
        super(type, level);
        setNoGravity(true);
        // les recompenses passent par die(), a chaque participant : pas d'orbe au sol
        xpReward = 0;
    }

    /** Rayon de l'arene autour du point d'attache. */
    protected abstract int arenaRadius();

    /** Ou reviennent les participants tombes, et ou tombe ce qui ne tient pas dans un inventaire plein. */
    protected abstract BlockPos returnPoint();

    /** Le Y des blocs du sol de l'arene : le retour d'arene se compte depuis lui. */
    protected abstract int arenaFloorY();

    /** Vrai si le boss garde son arene : pas de construction, pas d'explosion, objets tombes rendus ({@link ArenaGuard}). Faux par defaut. */
    protected boolean guardsArena() {
        return false;
    }

    /** La table de butin des recompenses : chaque participant en tire sa propre part ({@code piko:boss_rewards/*}). */
    public abstract ResourceKey<LootTable> rewardTable();

    /** La part de ce participant : un tirage de la table du boss. */
    public List<ItemStack> rollRewards(ServerPlayer player) {
        return roll(this, rewardTable(), player);
    }

    /** Un tirage de cette table pour ce boss et ce joueur, comme le butin d'un monstre qu'il aurait tue (tireur direct et chance compris) ; une table absente (retiree par un datapack) ne donne rien. */
    public static List<ItemStack> roll(StellariaBoss boss, ResourceKey<LootTable> table, ServerPlayer player) {
        if (!(boss.level() instanceof ServerLevel server)) {
            return List.of();
        }
        LootParams params = new LootParams.Builder(server)
                .withParameter(LootContextParams.THIS_ENTITY, boss)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, boss.damageSources().playerAttack(player))
                .withParameter(LootContextParams.ATTACKING_ENTITY, player)
                .withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, player)
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.ENTITY);
        // un modificateur de butin d'addon qui leve : ce joueur ne recoit rien de la table, mais garde XP et progres (BossRewards)
        var loot = server.getServer().reloadableRegistries().getLootTable(table);
        return fr.piko.addon.AddonCalls.get(loot, "butin " + table.location(), () -> List.copyOf(loot.getRandomItems(params)), List.of());
    }

    /** La chance de la relique d'un boss apres la premiere victoire d'un joueur : une sur cinq. */
    public static final float RELIC_CHANCE = 0.2f;

    /**
     * Ajoute la relique du boss a la part de ce participant : toujours s'il n'a pas encore le progres du boss (sa premiere victoire, lu
     * avant que {@link BossRewards} l'accorde : butin, XP, puis progres), sinon une fois sur {@code 1 / RELIC_CHANCE}.
     */
    public List<ItemStack> withRelic(List<ItemStack> rewards, ServerPlayer player, ItemLike relic) {
        return withRelic(rewards, player, relic, player.getRandom().nextFloat());
    }

    /** Comme {@link #withRelic(List, ServerPlayer, ItemLike)}, {@code roll} (de 0 a 1) etant le tirage (pour les tests). */
    public List<ItemStack> withRelic(List<ItemStack> rewards, ServerPlayer player, ItemLike relic, float roll) {
        if (!relicDrops(!StellariaAdvancements.has(player, advancement()), roll)) {
            return rewards;
        }
        List<ItemStack> all = new ArrayList<>(rewards);
        all.add(new ItemStack(relic));
        return all;
    }

    /** La relique tombe a la premiere victoire, puis quand le tirage est sous {@link #RELIC_CHANCE}. */
    public static boolean relicDrops(boolean firstVictory, float roll) {
        return firstVictory || roll < RELIC_CHANCE;
    }

    /** XP de chaque participant. */
    protected abstract int rewardXp();

    /** Progres accorde a chaque participant (identifiant dans l'espace piko). */
    protected abstract String advancement();

    protected abstract BossEvent.BossBarColor barColor();

    /**
     * La musique de combat : le client la joue en boucle, a la place de celle du monde, tant que le boss est vivant a 48 blocs ou
     * moins du joueur (client.stellaria.boss.BossMusic).
     */
    public abstract Holder<SoundEvent> music();

    /** Au repos : le boss repart en premiere phase et retire ses aides. Rien par defaut. */
    protected void resetPhase() {}

    /** Facteur des PV pour un groupe : personne compte comme un joueur seul, plus de 8 comptent pour 8. */
    public static double healthFactor(int players) {
        return 1 + 0.5 * (Mth.clamp(players, 1, MAX_PLAYERS) - 1);
    }

    /** A l'invocation : PV max selon le groupe, puis PV au plein. */
    public void onSummoned(int players) {
        setGroupHealth(players);
        setHealth(getMaxHealth());
    }

    private void setGroupHealth(int players) {
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.addOrReplacePermanentModifier(new AttributeModifier(GROUP_HEALTH, healthFactor(players) - 1,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Au prochain coup credite, recompter les joueurs presents et recalculer les PV max (en gardant la part de PV). */
    protected void recountOnNextHit() {
        arena.recountOnNextHit();
    }

    private void recountGroup() {
        float share = getHealth() / getMaxHealth();
        setGroupHealth(countPlayersNearby());
        setHealth(share * getMaxHealth());
    }

    /** Vrais joueurs du niveau a 48 blocs ou moins, sans les spectateurs ni les faux joueurs. */
    public int countPlayersNearby() {
        int count = 0;
        for (Player player : level().players()) {
            if (!player.isSpectator() && !player.isFakePlayer() && player.distanceToSqr(this) <= (double) ARENA_RANGE * ARENA_RANGE) {
                count++;
            }
        }
        return count;
    }

    /** Le vrai joueur a qui revient un degat, ou rien : voir {@link BossDamage#creditedPlayer}. */
    @Nullable
    public static UUID creditedPlayer(ServerLevel level, DamageSource source, Vec3 bossPos) {
        return BossDamage.creditedPlayer(level, source, bossPos);
    }

    /** Les vrais joueurs qui ont blesse le boss pendant ce combat, eux-memes ou par leur animal. */
    public Set<UUID> participants() {
        return damage.participants();
    }

    /**
     * Regle de credit et delai par joueur. {@code /kill} passe toujours. Un coup accepte remet le delai de Minecraft
     * ({@code invulnerableTime}) a zero : deux joueurs peuvent frapper au meme tick, le delai par joueur le remplace.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server)) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            invulnerableTime = 0;
            return super.hurt(source, amount);
        }
        BossDamage.Admission admission = damage.admit(server, source, position(), server.getGameTime());
        if (admission == null) {
            return false;
        }
        if (admission.credited() != null) {
            // seul un coup credite met fin au repos et recompte le groupe : un poison qui tique sans personne autour
            // recompterait zero joueur, et un boss invoque a huit tomberait a ses PV de base
            arena.wake();
            if (arena.consumeRecount()) {
                recountGroup();
            }
        }
        invulnerableTime = 0;
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            invulnerableTime = 0;
        } else {
            damage.reject(admission);
        }
        return hurt;
    }

    /** Ni chute, ni noyade, ni etouffement, ni ecrasement, ni vide : le boss revient chez lui a la place. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.FALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || super.isInvulnerableTo(source);
    }

    /**
     * Plafonne un degat final (apres l'armure), appele par {@link BossEvents} : voir {@link BossDamage#cap}. Les plafonds sont
     * multiplies par {@link #capMultiplier()}.
     */
    public float capDamage(DamageSource source, float amount) {
        return damage.cap(source, amount, getMaxHealth() * capMultiplier(), level().getGameTime());
    }

    /** Multiplie les deux plafonds : {@link #EXHAUSTED_DAMAGE} quand le boss est epuise, sinon 1. */
    protected float capMultiplier() {
        return damageMultiplier();
    }

    /** Epuise le boss pendant {@code ticks} ticks : il subit le double des degats, plafonds compris. Un nouvel epuisement remplace le precedent. */
    public void exhaust(int ticks) {
        exhaustedUntil = level().getGameTime() + ticks;
    }

    public boolean isExhausted() {
        return level().getGameTime() < exhaustedUntil;
    }

    /** Le multiplicateur des degats recus : {@link #EXHAUSTED_DAMAGE} si le boss est epuise, sinon 1. */
    public float damageMultiplier() {
        return isExhausted() ? EXHAUSTED_DAMAGE : 1f;
    }

    /** Point d'attache : le boss y revient. Par defaut, la ou il est entre dans le niveau. */
    public BlockPos home() {
        return arena.home();
    }

    public void setHome(BlockPos pos) {
        arena.setHome(pos);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) {
            arena.enter(level().getGameTime());
        }
    }

    /**
     * Toutes les 10 ticks : participants tombes et boss sorti de l'arene. Toutes les 20 ticks : repos et joueurs de la barre.
     * Dans {@code aiStep} et pas dans l'IA : tout cela tourne aussi pour un boss sans IA.
     */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (isAlive()) {
            if (arena.isResting() && getHealth() < getMaxHealth()) {
                heal(getMaxHealth() * REST_HEAL / 20);
            }
            if (tickCount % 10 == 0) {
                arena.keepInArena();
                checkParticipants();
            }
            if (tickCount % 20 == 0) {
                restIfAlone(server.getGameTime());
                if (guardsArena()) {
                    arena.returnFallenItems(server);
                }
            }
        }
        if (tickCount % 20 == 0) {
            updateBarPlayers(server);
            // le nom peut changer avec le combat (le Chronarque y compte les heures) : relu toutes les 20 ticks, renvoye s'il change
            Component name = barName();
            if (!name.equals(bar().getName())) {
                bar().setName(name);
            }
        }
        bar().setProgress(getHealth() / getMaxHealth());
    }

    public boolean isResting() {
        return arena.isResting();
    }

    /** Appele toutes les 20 ticks : sans joueur a 48 blocs depuis 600 ticks, le boss se met au repos. */
    public void restIfAlone(long gameTime) {
        arena.restIfAlone(gameTime);
    }

    /** Repos : voir {@link BossArena#startRest}. */
    public void startRest() {
        arena.startRest();
    }

    /** Ramene le boss a son point d'attache, sans elan. */
    protected void returnHome() {
        arena.returnHome();
    }

    /**
     * Une attaque du boss pousse ce joueur vers le vide : pendant {@link #ENDANGERED_TICKS} ticks, le retour d'arene le ramene comme un
     * participant, sans en faire un participant (un nouveau venu n'a rien frappe). Cet etat n'est pas sauve.
     */
    public void markEndangered(ServerPlayer player) {
        arena.markEndangered(player, level().getGameTime());
    }

    /** Appele toutes les 10 ticks : ramene les participants et les joueurs en danger tombes, voir {@link BossArena#checkParticipants}. */
    public void checkParticipants() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        arena.checkParticipants(server);
    }

    /** Le nom de la barre de boss : celui du boss par defaut. Relu toutes les 20 ticks, la barre ne change que s'il change. */
    protected Component barName() {
        return getDisplayName();
    }

    private ServerBossEvent bar() {
        if (bar == null) {
            bar = new ServerBossEvent(barName(), barColor(), BossEvent.BossBarOverlay.NOTCHED_10);
        }
        return bar;
    }

    /** La barre assombrit le ciel de ceux qui la voient ({@code darkens}), ou plus ; envoye aux clients. Pas sauve. */
    protected void setBarDarkens(boolean darkens) {
        bar().setDarkenScreen(darkens);
    }

    /** La barre assombrit le ciel (pour les tests). */
    public boolean barDarkens() {
        return bar().shouldDarkenScreen();
    }

    /** Les joueurs a 48 blocs ou moins voient la barre ; les autres la perdent. */
    private void updateBarPlayers(ServerLevel server) {
        ServerBossEvent event = bar();
        Set<ServerPlayer> near = new HashSet<>();
        for (ServerPlayer player : server.players()) {
            if (player.distanceToSqr(this) <= (double) ARENA_RANGE * ARENA_RANGE) {
                near.add(player);
            }
        }
        for (ServerPlayer player : List.copyOf(event.getPlayers())) {
            if (!near.contains(player)) {
                event.removePlayer(player);
            }
        }
        near.forEach(event::addPlayer);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (bar != null) {
            bar.setName(barName());
        }
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(health);
        if (getHealth() > 0) {
            lastHealth = getHealth();
        }
    }

    /**
     * Victoire : chaque participant a 48 blocs ou moins recoit les recompenses dans son inventaire (ce qui ne tient pas tombe
     * au point de retour), l'XP et le progres du boss. Pas de {@code KilledTrigger}, qui n'irait qu'au dernier coup.
     * <p>
     * Une execution (tag {@code piko:is_execution}) ne tue pas un boss vivant : l'affixe Executing d'Apotheosis met ses PV a zero
     * puis appelle {@code die()}, sans passer par {@link #hurt} ni par les plafonds. Le boss retrouve ses derniers PV (au moins 1)
     * et le combat continue ; sans ce retour, a zero PV, il finirait retire sans recompense. {@code /kill} n'en est pas une.
     */
    @Override
    public void die(DamageSource source) {
        if (!dead && !isRemoved() && source.is(PikoDamageTypes.IS_EXECUTION)) {
            setHealth(Math.max(1, lastHealth));
            return;
        }
        boolean wasDead = dead;
        super.die(source);
        if (!wasDead && dead && level() instanceof ServerLevel server) {
            BossRewards.give(server, this);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /**
     * Jamais retire en Paisible : {@code Monster} dit oui, et {@code Mob.checkDespawn} le retire avant toute regle de
     * persistance. Un boss invoque reste (le monde de demonstration est en Paisible).
     */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        damage.save(tag);
        if (exhaustedUntil > 0) {
            tag.putLong("exhausted", exhaustedUntil);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        damage.load(tag);
        exhaustedUntil = tag.getLong("exhausted");
        if (bar != null) {
            bar.setName(barName());
        }
    }
}
