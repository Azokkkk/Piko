package fr.piko.stellaria.boss.chronarch;

import fr.piko.registry.PikoEffects;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.ParryItems;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;

/**
 * Les attaques du Chronarque hors des aiguilles ({@link DialHands}) : un objet par Chronarque, appele a chaque tick de combat (pas au
 * repos), apres les aiguilles. Il ne vise que les joueurs de {@link Chronarch#targets()}, rafraichie toutes les 20 ticks : jamais de
 * recherche dans le niveau. Rien pendant l'eveil. Aucune attaque ne casse de bloc : les marques d'heure qui s'allument sont un etat de bloc.
 * <p>
 * Le balancier, au corps a corps : quand un joueur vise est a {@link #PENDULUM_RANGE} blocs ou moins, il leve son balancier (le geste
 * {@link Chronarch#EVENT_PENDULUM}) pendant {@link #PENDULUM_WARNING} ticks, puis frappe : {@link #PENDULUM_DAMAGE} a ceux qui sont encore a
 * portee. Il attend ensuite {@link #PENDULUM_COOLDOWN} ticks avant de le relever.
 * <p>
 * La sonnerie, toutes les {@link #CHIME_EVERY} ticks : 3, 5 puis 7 heures tirees sans repetition ({@link #chimeSectors}) s'allument (le geste
 * {@link Chronarch#EVENT_CHIME} et la cloche) ; {@link #CHIME_WARNING} ticks plus tard, elles frappent : des colonnes de lumiere, et
 * {@link #CHIME_SHARE} des PV max a chaque joueur vise sur le Cadran ({@link #onDial}) dont le secteur sonne. Puis elles s'eteignent.
 * <p>
 * La stase, toutes les {@link #STASIS_EVERY} ticks ({@link #STASIS_EVERY_FAST} des la seconde phase) : un joueur vise du Cadran, chacun son
 * tour dans l'ordre des UUID. {@link #STASIS_WARNING} ticks d'annonce (un anneau de lumiere au-dessus de sa tete, un tic aigu, le geste
 * {@link Chronarch#EVENT_STASIS}), puis il est fige ({@link PikoEffects#STASIS}) pendant {@link #STASIS_TICKS} ticks, ou
 * {@link #STASIS_TICKS_SHORT} s'il porte le sablier de cendre. {@link #HOUR_LIGHT} ticks apres le gel, la marque de son secteur s'allume ;
 * {@link #HOUR_STRIKE} ticks apres le gel, elle frappe : {@link #FROZEN_SHARE} des PV max au fige s'il y est encore (sans le
 * deplacer s'il est encore fige), {@link #SECTOR_SHARE} aux autres joueurs vises du secteur. Un joueur qui n'est plus vise (parti, mort,
 * trop loin) perd sa stase, et son heure ne frappe pas.
 * <p>
 * L'attente mutuelle : la sonnerie ne part pas pendant une stase, ni la stase pendant une sonnerie ; le minuteur de celle qui est due reste
 * a 0 et elle part des que l'autre a frappe. {@link #chime} et {@link #stasis}, publiques pour les tests, partent tout de
 * suite.
 * <p>
 * Les echos, des la seconde phase, toutes les {@link EchoTrails#EVERY} ticks : il lache les echos de ses cibles les plus proches
 * ({@link EchoTrails#release}, publique elle aussi). En premiere phase, leur minuteur attend. Ils ne dependent ni de la sonnerie ni de la
 * stase.
 * <p>
 * {@link #stop} annule tout (repos, mort, debut d'un rembobinage), les echos en cours disparaissent, et relance les minuteurs au rythme de la
 * phase (fin d'un rembobinage) ; un Chronarque relu repart a neuf, avec ses minuteurs.
 * <p>
 * Deregle (epuise apres un rembobinage rate, {@link Chronarch#isExhausted}), il ne fait rien de tout cela : ni balancier, ni sonnerie, ni
 * stase, ni echo, et les minuteurs attendent. Pendant la canalisation d'un rembobinage, le Chronarque n'appelle pas {@link #tick} : aucun echo
 * ne sort, et leur minuteur attend aussi.
 */
public final class ChronarchMoves {
    /** Le balancier : a 3,5 blocs, 20 ticks d'annonce, 12 degats, puis 40 ticks avant le suivant. */
    public static final double PENDULUM_RANGE = 3.5;
    public static final int PENDULUM_WARNING = 20;
    public static final float PENDULUM_DAMAGE = 12f;
    public static final int PENDULUM_COOLDOWN = 40;
    /** La sonnerie : toutes les 300 ticks, 30 ticks d'annonce, 25 % des PV max dans les secteurs qui sonnent. */
    public static final int CHIME_EVERY = 300;
    public static final int CHIME_WARNING = 30;
    public static final float CHIME_SHARE = 0.25f;
    /** La stase : toutes les 500 ticks (400 des la seconde phase), 30 ticks d'annonce, puis fige 80 ticks (20 avec le sablier de cendre). */
    public static final int STASIS_EVERY = 500;
    public static final int STASIS_EVERY_FAST = 400;
    public static final int STASIS_WARNING = 30;
    public static final int STASIS_TICKS = 80;
    public static final int STASIS_TICKS_SHORT = 20;
    /** L'heure du fige : allumee 20 ticks apres le gel, elle frappe 50 ticks apres : 40 % au fige, 25 % aux autres de son secteur. */
    public static final int HOUR_LIGHT = 20;
    public static final int HOUR_STRIKE = 50;
    public static final float FROZEN_SHARE = 0.40f;
    public static final float SECTOR_SHARE = 0.25f;
    private static final int HOURS = 12;
    /** Les colonnes de lumiere d'une heure qui frappe : du disque a 12 blocs de haut, a 6, 12 et 18 blocs du centre. */
    private static final int COLUMN_HEIGHT = 12;
    private static final int[] COLUMN_RADII = {6, 12, 18};
    /** L'annonce de la stase : un tic aigu et l'anneau de 12 points, toutes les 5 ticks. */
    private static final int STASIS_TICK_EVERY = 5;
    private static final float STASIS_TICK_PITCH = 1.6f;
    private static final int RING_POINTS = 12;

    private final Chronarch chronarch;
    /** Ticks d'annonce restants du balancier leve ; 0 : il n'est pas leve. */
    private int pendulumWarning;
    /** Ticks avant qu'il ne puisse relever son balancier. Sauve. */
    private int pendulumCooldown;
    /** Ticks avant la prochaine sonnerie ; a 0, elle est due (et attend la fin d'une stase). Sauve. */
    private int chimeTimer = CHIME_EVERY;
    /** Ticks d'annonce restants de la sonnerie en cours ; 0 : pas de sonnerie. */
    private int chimeWarning;
    /** Les heures de la sonnerie en cours. */
    private Set<Integer> chimeHours = Set.of();
    /** Ticks avant la prochaine stase ; a 0, elle est due (et attend la fin d'une sonnerie, ou un joueur a viser). Sauve. */
    private int stasisTimer = STASIS_EVERY;
    /** Le joueur vise par la stase en cours, de l'annonce a la frappe de son heure ; null : pas de stase. */
    @Nullable
    private ServerPlayer stasisTarget;
    /** Les ticks passes depuis le debut de la stase en cours : le gel a {@link #STASIS_WARNING}. */
    private int stasisAge;
    /** L'heure du fige, allumee {@link #HOUR_LIGHT} ticks apres le gel ; -1 avant. */
    private int stasisHour = -1;
    /** Le dernier joueur fige : il garde la stase apres la frappe de son heure, {@link #stop} la lui retire encore. */
    @Nullable
    private ServerPlayer frozen;
    /** L'UUID du dernier joueur vise par la stase : la suivante vise celui qui vient apres lui. Sauve. */
    @Nullable
    private UUID lastInTurn;
    /** Relu : au premier tick, les douze marques s'eteignent (le monde les a gardees allumees, ses attaques en cours sont perdues). */
    private boolean unlightOnTick;
    /** Ticks avant les prochains echos ; il ne descend qu'a partir de la seconde phase. Sauve. */
    private int echoTimer = EchoTrails.EVERY;

    ChronarchMoves(Chronarch chronarch) {
        this.chronarch = chronarch;
    }

    // ------------------------------------------------------------------------------------------------ valeurs

    /** Le nombre d'heures d'une sonnerie dans cette phase : 3, 5 puis 7 (il reste toujours 5 secteurs surs). */
    public static int chimeSectors(Chronarch.Phase phase) {
        return switch (phase) {
            case FIRST -> 3;
            case SECOND -> 5;
            case LAST -> 7;
        };
    }

    /** Les heures d'une sonnerie dans cette phase, tirees sans repetition, de 0 a 11 (rangees dans l'ordre). */
    public static Set<Integer> drawChime(Chronarch.Phase phase, RandomSource random) {
        List<Integer> left = new ArrayList<>(HOURS);
        for (int hour = 0; hour < HOURS; hour++) {
            left.add(hour);
        }
        Set<Integer> drawn = new TreeSet<>();
        for (int i = 0; i < chimeSectors(phase); i++) {
            drawn.add(left.remove(random.nextInt(left.size())));
        }
        return Collections.unmodifiableSet(drawn);
    }

    /** Les ticks entre deux stases dans cette phase : 500 en premiere, 400 ensuite. */
    public static int stasisEvery(Chronarch.Phase phase) {
        return phase == Chronarch.Phase.FIRST ? STASIS_EVERY : STASIS_EVERY_FAST;
    }

    /**
     * Sur le Cadran de centre {@code center} : la regle de {@link Chronarch#onDial} (21,5 blocs a l'horizontale, de 8 sous le disque a 24
     * au-dessus).
     */
    public static boolean onDial(BlockPos center, Vec3 pos) {
        return Chronarch.onDial(center, pos);
    }

    // ------------------------------------------------------------------------------------------------ etat

    /** Le balancier est leve : il frappera a la fin de l'annonce. */
    public boolean pendulumPending() {
        return pendulumWarning > 0;
    }

    /** Une sonnerie s'annonce : ses heures frapperont a la fin de l'annonce. */
    public boolean chimePending() {
        return chimeWarning > 0;
    }

    /** Une stase est en cours, de son annonce a la frappe de l'heure du fige. */
    public boolean stasisPending() {
        return stasisTarget != null;
    }

    /** L'UUID du joueur vise par la stase en cours ; null s'il n'y en a pas. */
    @Nullable
    public UUID stasisTarget() {
        return stasisTarget != null ? stasisTarget.getUUID() : null;
    }

    /** Les ticks avant la prochaine sonnerie (0 : elle est due). */
    public int chimeTimer() {
        return chimeTimer;
    }

    /** Les ticks avant la prochaine stase (0 : elle est due). */
    public int stasisTimer() {
        return stasisTimer;
    }

    /** Pour les tests : la prochaine sonnerie dans {@code ticks} ticks de combat. */
    public void setChimeTimer(int ticks) {
        chimeTimer = Math.max(0, ticks);
    }

    /** Pour les tests : la prochaine stase dans {@code ticks} ticks de combat. */
    public void setStasisTimer(int ticks) {
        stasisTimer = Math.max(0, ticks);
    }

    /** Les ticks avant les prochains echos (0 : ils sont dus) ; en premiere phase, il attend. */
    public int echoTimer() {
        return echoTimer;
    }

    /** Pour les tests : les prochains echos dans {@code ticks} ticks de combat, a partir de la seconde phase. */
    public void setEchoTimer(int ticks) {
        echoTimer = Math.max(0, ticks);
    }

    // ------------------------------------------------------------------------------------------------ les attaques

    /**
     * Leve le balancier, tout de suite (s'il ne l'est pas deja) : le geste aux clients et un tic grave ; il frappe {@link #PENDULUM_WARNING}
     * ticks plus tard. Publique : les tests l'appellent.
     */
    public void pendulum() {
        if (pendulumWarning > 0) {
            return;
        }
        pendulumWarning = PENDULUM_WARNING;
        chronarch.gesture(Chronarch.EVENT_PENDULUM);
        chronarch.playSound(PikoSounds.CHRONARCH_TICK.get(), 1.5f, 0.6f);
    }

    /**
     * Fait sonner ces heures, tout de suite (sauf si une sonnerie s'annonce deja) : le geste, la cloche, et leurs marques s'allument ; elles
     * frappent {@link #CHIME_WARNING} ticks plus tard. Publique : les tests l'appellent ; elle n'attend pas la stase.
     */
    public void chime(Set<Integer> sectors) {
        if (chimeWarning > 0) {
            return;
        }
        Set<Integer> hours = new TreeSet<>();
        for (int sector : sectors) {
            hours.add(Math.floorMod(sector, HOURS));
        }
        if (hours.isEmpty()) {
            return;
        }
        chimeHours = Collections.unmodifiableSet(hours);
        chimeWarning = CHIME_WARNING;
        chronarch.gesture(Chronarch.EVENT_CHIME);
        chronarch.playSound(PikoSounds.CHRONARCH_BELL.get(), Chronarch.LOUD, 1f);
        DialLayout.light(chronarch.level(), chronarch.center(), chimeHours, true);
    }

    /**
     * Annonce la stase sur {@code target}, tout de suite (sauf si une stase est deja en cours) : le geste et le premier anneau ; il sera fige
     * {@link #STASIS_WARNING} ticks plus tard. La suivante, au tour par tour, visera celui qui vient apres lui. Publique : les tests
     * l'appellent ; elle n'attend pas la sonnerie.
     */
    public void stasis(ServerPlayer target) {
        if (stasisTarget != null) {
            return;
        }
        stasisTarget = target;
        stasisAge = 0;
        stasisHour = -1;
        lastInTurn = target.getUUID();
        chronarch.gesture(Chronarch.EVENT_STASIS);
        if (chronarch.level() instanceof ServerLevel level) {
            warn(level, target);
        }
    }

    /**
     * Un tick de combat, une fois les cibles rafraichies et leurs trajets gardes, hors canalisation. Apres un rechargement, les marques
     * s'eteignent d'abord. Rien pendant l'eveil, ni deregle (epuise : les minuteurs attendent) ; sinon, dans l'ordre : la stase en cours (gel,
     * heure, frappe), la sonnerie en cours, les minuteurs (une attaque due part si l'autre n'est pas en cours : l'attente mutuelle), le
     * balancier, puis le minuteur des echos.
     */
    public void tick(ServerLevel level) {
        if (unlightOnTick) {
            unlightOnTick = false;
            DialLayout.unlightAll(level, chronarch.center());
        }
        if (chronarch.awakening()) {
            return;
        }
        // deregle par un rembobinage rate : ni balancier, ni sonnerie, ni stase, ni echo ; les aiguilles et minuit continuent, hors d'ici
        if (chronarch.isExhausted()) {
            return;
        }
        if (frozen != null && (frozen.isRemoved() || !frozen.hasEffect(PikoEffects.STASIS))) {
            frozen = null;
        }
        tickStasis(level);
        tickChime(level);
        tickTimers(level);
        tickPendulum(level);
        tickEchoes(level);
    }

    /**
     * Fin de combat, debut ou fin d'un rembobinage (repos, mort, rembobinage) : le balancier leve retombe sans frapper, la sonnerie et la stase
     * en cours s'arretent sans frapper, la stase est retiree au joueur vise (et au dernier fige), les echos en cours disparaissent (les
     * trajets restent), les douze marques s'eteignent, et les minuteurs repartent du debut, la stase au rythme de la phase du moment (a la fin
     * d'un rembobinage, la phase change avant).
     */
    public void stop(ServerLevel level) {
        cancel();
        chronarch.echoes().removeEchoes();
        pendulumCooldown = 0;
        chimeTimer = CHIME_EVERY;
        stasisTimer = stasisEvery(chronarch.phase());
        echoTimer = EchoTrails.EVERY;
        DialLayout.unlightAll(level, chronarch.center());
        // les marques sont eteintes : un rechargement en attente n'a plus a le faire (apres minuit, il les eteindrait de nouveau)
        unlightOnTick = false;
    }

    // ------------------------------------------------------------------------------------------------ la stase

    /** La stase en cours avance d'un tick : l'annonce, le gel, l'heure qui s'allume, puis la frappe. Sa cible perdue, elle s'arrete. */
    private void tickStasis(ServerLevel level) {
        ServerPlayer target = stasisTarget;
        if (target == null) {
            return;
        }
        if (!stillTargeted(level, target)) {
            dropStasis(level);
            return;
        }
        stasisAge++;
        if (stasisAge < STASIS_WARNING) {
            if (stasisAge % STASIS_TICK_EVERY == 0) {
                warn(level, target);
            }
        } else if (stasisAge == STASIS_WARNING) {
            freeze(level, target);
        } else if (stasisAge == STASIS_WARNING + HOUR_LIGHT) {
            stasisHour = DialLayout.sector(chronarch.center(), target.position());
            DialLayout.light(level, chronarch.center(), List.of(stasisHour), true);
            chronarch.playSound(PikoSounds.CHRONARCH_TICK.get(), Chronarch.LOUD, STASIS_TICK_PITCH);
        } else if (stasisAge >= STASIS_WARNING + HOUR_STRIKE) {
            strikeHour(level, target);
        }
    }

    /** L'annonce : un anneau de 12 points de lumiere au-dessus de sa tete, et un tic aigu. */
    private void warn(ServerLevel level, ServerPlayer target) {
        double y = target.getY() + target.getBbHeight() + 0.5;
        for (int i = 0; i < RING_POINTS; i++) {
            double angle = Math.PI * 2 * i / RING_POINTS;
            level.sendParticles(ParticleTypes.END_ROD, target.getX() + Math.cos(angle) * 0.7, y, target.getZ() + Math.sin(angle) * 0.7,
                    1, 0, 0, 0, 0);
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), PikoSounds.CHRONARCH_TICK.get(), SoundSource.HOSTILE, 1.5f,
                STASIS_TICK_PITCH);
    }

    /** Le gel : la stase pour 80 ticks (20 avec le sablier de cendre, depuis n'importe quelle case), son elan coupe, le son du temps fige. */
    private void freeze(ServerLevel level, ServerPlayer target) {
        int ticks = ParryItems.has(target, PikoItems.ASH_HOURGLASS) ? STASIS_TICKS_SHORT : STASIS_TICKS;
        target.addEffect(new MobEffectInstance(PikoEffects.STASIS, ticks, 0, false, true, true), chronarch);
        target.setDeltaMovement(Vec3.ZERO);
        target.hurtMarked = true;
        frozen = target;
        level.playSound(null, target.getX(), target.getY(), target.getZ(), PikoSounds.CHRONARCH_STASIS.get(), SoundSource.HOSTILE, 2f, 1f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(), 16, 0.4, 0.6, 0.4, 0.01);
    }

    /**
     * L'heure du fige frappe : une colonne de lumiere, puis {@link #FROZEN_SHARE} des PV max au fige s'il est encore sur le Cadran dans son
     * secteur, et {@link #SECTOR_SHARE} aux autres joueurs vises du secteur. La stase est finie (le fige le reste jusqu'au bout de son effet)
     * et la marque s'eteint.
     */
    private void strikeHour(ServerLevel level, ServerPlayer target) {
        int hour = stasisHour;
        BlockPos center = chronarch.center();
        if (hour >= 0) {
            columns(level, center, hour);
            chronarch.playSound(PikoSounds.CHRONARCH_BELL.get(), Chronarch.LOUD, 0.8f);
            if (inHour(center, target, hour)) {
                // encore fige : sans recul ; degele (le sablier de cendre) : un coup d'astre ordinaire
                if (target.hasEffect(PikoEffects.STASIS)) {
                    strikeFrozen(chronarch, target, FROZEN_SHARE);
                } else {
                    AstralDamage.strike(chronarch, target, FROZEN_SHARE);
                }
            }
            for (ServerPlayer player : chronarch.targets()) {
                if (!player.getUUID().equals(target.getUUID()) && stillTargeted(level, player) && inHour(center, player, hour)) {
                    AstralDamage.strike(chronarch, player, SECTOR_SHARE);
                }
            }
        }
        clearStasis();
        unlight(level, List.of(hour));
    }

    /** La stase s'arrete sans frapper (sa cible n'est plus visee) : la stase lui est retiree (s'il est encore la) et son heure s'eteint. */
    private void dropStasis(ServerLevel level) {
        ServerPlayer target = stasisTarget;
        int hour = stasisHour;
        clearStasis();
        thaw(target);
        if (frozen == target) {
            frozen = null;
        }
        unlight(level, List.of(hour));
    }

    private void clearStasis() {
        stasisTarget = null;
        stasisAge = 0;
        stasisHour = -1;
    }

    /** Le joueur perd la stase ; rien a faire pour un joueur parti (sa sauvegarde est deja faite, l'effet s'y ecoulera). */
    private static void thaw(@Nullable ServerPlayer player) {
        if (player != null && !player.isRemoved()) {
            player.removeEffect(PikoEffects.STASIS);
        }
    }

    /**
     * Le joueur que la stase suit encore : vivant, dans le niveau, ni creatif ni spectateur, a 48 blocs ou moins du Chronarque (la liste des
     * cibles a jusqu'a 20 ticks de retard sur un depart, une mort ou un changement de mode).
     */
    private boolean stillTargeted(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && player.level() == level && !player.isSpectator() && !player.isCreative()
                && player.distanceToSqr(chronarch) <= (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE;
    }

    /**
     * Le prochain joueur vise par la stase : parmi les cibles du Cadran, rangees par UUID, la premiere qui vient apres le dernier vise ; s'il
     * n'y en a pas apres lui, la premiere. Null si personne n'est sur le Cadran.
     */
    @Nullable
    private ServerPlayer nextInTurn(ServerLevel level) {
        BlockPos center = chronarch.center();
        ServerPlayer first = null;
        ServerPlayer next = null;
        for (ServerPlayer player : chronarch.targets()) {
            if (!stillTargeted(level, player) || !onDial(center, player.position())) {
                continue;
            }
            UUID id = player.getUUID();
            if (first == null || id.compareTo(first.getUUID()) < 0) {
                first = player;
            }
            if (lastInTurn != null && id.compareTo(lastInTurn) > 0 && (next == null || id.compareTo(next.getUUID()) < 0)) {
                next = player;
            }
        }
        return next != null ? next : first;
    }

    // ------------------------------------------------------------------------------------------------ la sonnerie

    /** La sonnerie en cours avance d'un tick ; a la fin de l'annonce, ses heures frappent. */
    private void tickChime(ServerLevel level) {
        if (chimeWarning > 0 && --chimeWarning == 0) {
            strikeChime(level);
        }
    }

    /**
     * Les heures sonnent : des colonnes de lumiere, {@link #CHIME_SHARE} des PV max aux joueurs vises du Cadran dans leurs secteurs, puis
     * elles s'eteignent.
     */
    private void strikeChime(ServerLevel level) {
        Set<Integer> hours = chimeHours;
        chimeHours = Set.of();
        BlockPos center = chronarch.center();
        for (int hour : hours) {
            columns(level, center, hour);
        }
        chronarch.playSound(PikoSounds.CHRONARCH_BELL.get(), Chronarch.LOUD, 0.8f);
        for (ServerPlayer player : chronarch.targets()) {
            if (stillTargeted(level, player) && onDial(center, player.position()) && hours.contains(DialLayout.sector(center, player.position()))) {
                AstralDamage.strike(chronarch, player, CHIME_SHARE);
            }
        }
        unlight(level, hours);
    }

    // ------------------------------------------------------------------------------------------------ minuteurs et balancier

    /**
     * Les minuteurs descendent ; une attaque due part si l'autre n'est pas en cours (l'attente mutuelle), sinon son minuteur reste a 0. La
     * stase due attend aussi qu'un joueur soit sur le Cadran. Un depart remet le minuteur au debut ({@link #stasisEvery} selon la phase).
     */
    private void tickTimers(ServerLevel level) {
        if (chimeTimer > 0) {
            chimeTimer--;
        }
        if (stasisTimer > 0) {
            stasisTimer--;
        }
        if (chimeTimer == 0 && !chimePending() && !stasisPending()) {
            chime(drawChime(chronarch.phase(), chronarch.getRandom()));
            chimeTimer = CHIME_EVERY;
        }
        if (stasisTimer == 0 && !stasisPending() && !chimePending()) {
            ServerPlayer next = nextInTurn(level);
            if (next != null) {
                stasis(next);
                stasisTimer = stasisEvery(chronarch.phase());
            }
        }
    }

    /** Le balancier leve descend d'un tick (et frappe a la fin), ou le delai court, ou il se leve si un joueur vise est a portee. */
    private void tickPendulum(ServerLevel level) {
        if (pendulumWarning > 0) {
            if (--pendulumWarning == 0) {
                swing(level);
            }
            return;
        }
        if (pendulumCooldown > 0) {
            pendulumCooldown--;
            return;
        }
        for (ServerPlayer player : chronarch.targets()) {
            if (inReach(level, player)) {
                pendulum();
                return;
            }
        }
    }

    /** Le coup : un arc autour de lui, et {@link #PENDULUM_DAMAGE} a chaque joueur vise encore a portee, qui est alors en danger. */
    private void swing(ServerLevel level) {
        pendulumCooldown = PENDULUM_COOLDOWN;
        level.playSound(null, chronarch.getX(), chronarch.getY(), chronarch.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5f, 0.6f);
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, chronarch.getX() + Math.cos(angle) * 2, chronarch.getY(0.4), chronarch.getZ() + Math.sin(angle) * 2,
                    1, 0, 0, 0, 0);
        }
        for (ServerPlayer player : chronarch.targets()) {
            if (inReach(level, player) && player.hurt(chronarch.damageSources().mobAttack(chronarch), PENDULUM_DAMAGE)) {
                chronarch.markEndangered(player);
            }
        }
    }

    /**
     * Le minuteur des echos, des la seconde phase (en premiere, il attend) : il descend ; a 0, les echos sortent et il repart a
     * {@link EchoTrails#EVERY}.
     */
    private void tickEchoes(ServerLevel level) {
        if (chronarch.phase() == Chronarch.Phase.FIRST) {
            return;
        }
        if (echoTimer > 0) {
            echoTimer--;
        }
        if (echoTimer == 0) {
            chronarch.echoes().release(level);
            echoTimer = EchoTrails.EVERY;
        }
    }

    /**
     * A portee du balancier : vivant, dans le niveau, ni creatif ni spectateur (la liste a jusqu'a 20 ticks), et ses pieds a
     * {@link #PENDULUM_RANGE} blocs ou moins des siens.
     */
    private boolean inReach(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && player.level() == level && !player.isSpectator() && !player.isCreative()
                && player.distanceToSqr(chronarch) <= PENDULUM_RANGE * PENDULUM_RANGE;
    }

    // ------------------------------------------------------------------------------------------------ outils

    /**
     * Frappe un joueur fige de {@code share} de ses PV max (degats d'astre) sans le deplacer : comme tout degat qui a un auteur, les degats
     * d'astre repoussent de 0,4 bloc ; le fige garde a la place l'elan qu'il avait (nul depuis le gel). Vrai si les degats ont porte.
     */
    static boolean strikeFrozen(Chronarch chronarch, ServerPlayer player, float share) {
        Vec3 motion = player.getDeltaMovement();
        if (!AstralDamage.strike(chronarch, player, share)) {
            return false;
        }
        player.setDeltaMovement(motion);
        player.hurtMarked = true;
        return true;
    }

    /** Le joueur est sur le Cadran, dans le secteur de cette heure. */
    private static boolean inHour(BlockPos center, ServerPlayer player, int hour) {
        return onDial(center, player.position()) && DialLayout.sector(center, player.position()) == hour;
    }

    /** Une heure qui frappe : trois colonnes de lumiere sur sa ligne, du disque a {@link #COLUMN_HEIGHT} blocs de haut. */
    private static void columns(ServerLevel level, BlockPos center, int hour) {
        float angle = hour * (float) (Math.PI * 2 / HOURS);
        for (int radius : COLUMN_RADII) {
            Vec3 foot = DialLayout.at(center, angle, radius);
            for (int step = 0; step < COLUMN_HEIGHT; step += 3) {
                level.sendParticles(ParticleTypes.END_ROD, foot.x, foot.y + step + 1.5, foot.z, 3, 0.05, 0.8, 0.05, 0.01);
            }
        }
    }

    /**
     * Eteint ces heures, sauf celles que l'autre attaque en cours tient allumees ; apres minuit, rien (les douze restent allumees jusqu'au
     * repos ou a la mort).
     */
    private void unlight(ServerLevel level, Collection<Integer> hours) {
        if (chronarch.pastMidnight()) {
            return;
        }
        List<Integer> off = new ArrayList<>();
        for (int hour : hours) {
            boolean held = (chimeWarning > 0 && chimeHours.contains(hour)) || (stasisTarget != null && stasisHour == hour);
            if (hour >= 0 && !held) {
                off.add(hour);
            }
        }
        DialLayout.light(level, chronarch.center(), off, false);
    }

    /** Annule ce qui est en cours sans toucher au monde : le balancier retombe, la sonnerie se tait, la stase est retiree a son joueur. */
    private void cancel() {
        pendulumWarning = 0;
        chimeWarning = 0;
        chimeHours = Set.of();
        ServerPlayer target = stasisTarget;
        clearStasis();
        thaw(target);
        thaw(frozen);
        frozen = null;
    }

    // ------------------------------------------------------------------------------------------------ sauvegarde

    /** Les minuteurs (sonnerie, stase, echos), le tour de la stase et le delai du balancier, dans la cle {@code moves} du NBT du Chronarque. */
    void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putInt("chime_timer", chimeTimer);
        saved.putInt("stasis_timer", stasisTimer);
        saved.putInt("echo_timer", echoTimer);
        if (lastInTurn != null) {
            saved.putUUID("stasis_turn", lastInTurn);
        }
        saved.putInt("pendulum_cooldown", pendulumCooldown);
        tag.put("moves", saved);
    }

    /**
     * Relu : ce qui etait en cours est perdu (comme {@link #stop}, sans toucher au monde : les marques s'eteignent au premier tick), puis
     * les minuteurs, le tour de la stase et le delai du balancier reviennent. Sans cle (un Chronarque sauve avant ces attaques, ou avant les
     * echos) : les minuteurs qui manquent au debut.
     */
    void load(CompoundTag tag, Chronarch.Phase phase) {
        cancel();
        CompoundTag saved = tag.getCompound("moves");
        chimeTimer = saved.contains("chime_timer", Tag.TAG_INT) ? Math.max(0, saved.getInt("chime_timer")) : CHIME_EVERY;
        stasisTimer = saved.contains("stasis_timer", Tag.TAG_INT) ? Math.max(0, saved.getInt("stasis_timer")) : stasisEvery(phase);
        echoTimer = saved.contains("echo_timer", Tag.TAG_INT) ? Math.max(0, saved.getInt("echo_timer")) : EchoTrails.EVERY;
        lastInTurn = saved.hasUUID("stasis_turn") ? saved.getUUID("stasis_turn") : null;
        pendulumCooldown = Math.max(0, saved.getInt("pendulum_cooldown"));
        unlightOnTick = true;
    }
}
