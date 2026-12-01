package fr.piko.stellaria.boss.chronarch;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Le rembobinage du Chronarque, un par Chronarque, appele a chaque tick de combat (pas au repos), apres minuit et avant les aiguilles.
 * <p>
 * Le depart : a {@link #FIRST_AT} des PV ou moins en premiere phase, a {@link #SECOND_AT} ou moins en seconde, jamais en derniere ni pendant
 * l'eveil ({@link #due}). La phase ne change qu'a la fin d'un rembobinage : chaque seuil ne sert donc qu'une fois. Au depart, ses autres
 * attaques s'arretent ({@link ChronarchMoves#stop}), il revient au centre, annonce son geste ({@link Chronarch#EVENT_REWIND}) et son son, et
 * le soin est calcule : les PV perdus dans les {@link #HEAL_WINDOW} derniers ticks ({@link Chronarch#damageTaken}), {@link #HEAL_CAP} des PV
 * max au plus. Des sabliers ({@link Hourglass}) se posent sur les socles du Cadran, tires au hasard sans repetition : un par joueur vise, de
 * 1 a 3 ({@link #hourglassCount}).
 * <p>
 * La canalisation : {@link #CHANNEL} ticks, invulnerable (sauf a /kill : {@link Chronarch#hurt}), au centre, sans marcher ; ses autres
 * attaques se taisent, les aiguilles et minuit continuent. Une bulle de lumiere l'entoure, et une seule marque d'heure est allumee : elle
 * recule d'une heure toutes les {@link #MARK_EVERY} ticks, le cadran tourne a l'envers (apres minuit, les douze restent allumees).
 * <p>
 * La fenetre : le premier sablier brise l'ouvre pour {@link #WINDOW} ticks. Tous brises avant qu'elle ne se ferme : le rembobinage rate, il
 * est deregle (epuise {@link #DERAIL} ticks, le geste {@link Chronarch#EVENT_DERAIL} et son son). Sinon, a la fermeture, les brises se
 * reforment. Au bout de la canalisation sans raté, il regagne le soin calcule. Dans les deux cas : la phase suivante (les aiguilles la
 * suivent), puis ses attaques repartent, leurs minuteurs au rythme de la nouvelle phase ; les sabliers sont retires, les marques s'eteignent.
 * <p>
 * Le repos et la mort l'annulent ({@link #cancel}). Les sabliers ne sont jamais sauves ; sont sauves, dans la cle {@code rewind}, la
 * canalisation en cours et le soin calcule. Relue en pleine canalisation, elle repart a {@link #CHANNEL} ticks avec le meme soin, et des
 * sabliers neufs se posent au premier tick ; les anciens, qu'il ne compte plus, disparaissent d'eux-memes.
 */
public final class ChronarchRewind {
    /** 200 ticks de canalisation ; une fenetre de 40 ticks pour briser tous les sabliers, 3 coups chacun. */
    public static final int CHANNEL = 200;
    public static final int WINDOW = 40;
    public static final int HITS = 3;
    /** Le soin : les PV perdus dans les 400 derniers ticks, 15 % des PV max au plus. */
    public static final int HEAL_WINDOW = 400;
    public static final float HEAL_CAP = 0.15f;
    /** Rate, il est deregle (epuise) 160 ticks. */
    public static final int DERAIL = 160;
    /** Il rembobine a 50 % des PV ou moins en premiere phase, a 20 % ou moins en seconde. */
    public static final float FIRST_AT = 0.5f;
    public static final float SECOND_AT = 0.2f;
    /** La marque allumee recule d'une heure toutes les 10 ticks. */
    public static final int MARK_EVERY = 10;
    /** Trois sabliers au plus : un par socle. */
    public static final int MAX_HOURGLASSES = 3;
    private static final int HOURS = 12;
    private static final List<Integer> ALL_HOURS = IntStream.range(0, HOURS).boxed().toList();
    /** La bulle : 20 points de lumiere a 2,5 blocs de son milieu, toutes les 4 ticks, qui tournent lentement. */
    private static final int BUBBLE_EVERY = 4;
    private static final int BUBBLE_POINTS = 20;
    private static final double BUBBLE_RADIUS = 2.5;
    private static final double BUBBLE_TURN = 0.05;
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    /** Un socle tire et le sablier qui y est pose (refait s'il manque). */
    private static final class Slot {
        final BlockPos socket;
        @Nullable
        Hourglass glass;

        Slot(BlockPos socket) {
            this.socket = socket;
        }
    }

    private final Chronarch chronarch;
    /** La canalisation est en cours. Sauve. */
    private boolean channeling;
    /** Les ticks de canalisation restants. */
    private int remaining;
    /** Les PV qu'il regagnera au bout de la canalisation. Sauve. */
    private float heal;
    /** Les ticks restants de la fenetre ouverte par le premier sablier brise ; 0 : pas de fenetre. */
    private int window;
    /** L'heure de la marque allumee pendant la canalisation. */
    private int hour;
    private final List<Slot> slots = new ArrayList<>();
    /** Relue en pleine canalisation : les sabliers neufs se posent au premier tick (pas pendant la relecture, ou le niveau n'est pas pret). */
    private boolean restartOnTick;

    ChronarchRewind(Chronarch chronarch) {
        this.chronarch = chronarch;
    }

    // ------------------------------------------------------------------------------------------------ valeurs

    /** Le nombre de sabliers pour ce nombre de joueurs vises : un par joueur, un au moins, trois au plus. */
    public static int hourglassCount(int players) {
        return Mth.clamp(players, 1, MAX_HOURGLASSES);
    }

    /** La part des PV max a laquelle il rembobine dans cette phase : 50 % en premiere, 20 % en seconde ; en derniere, jamais (-1). */
    public static float threshold(Chronarch.Phase phase) {
        return switch (phase) {
            case FIRST -> FIRST_AT;
            case SECOND -> SECOND_AT;
            case LAST -> -1;
        };
    }

    /** La phase qui suit un rembobinage : la seconde apres la premiere, puis la derniere. */
    public static Chronarch.Phase next(Chronarch.Phase phase) {
        return phase == Chronarch.Phase.FIRST ? Chronarch.Phase.SECOND : Chronarch.Phase.LAST;
    }

    // ------------------------------------------------------------------------------------------------ etat

    /** La canalisation est en cours (relue, elle l'est des la relecture). */
    public boolean channeling() {
        return channeling;
    }

    /** Les ticks de canalisation restants ; 0 sans canalisation. */
    public int remaining() {
        return channeling ? remaining : 0;
    }

    /** Les PV qu'il regagnera si personne ne brise tous les sabliers a temps ; 0 sans canalisation. */
    public float heal() {
        return heal;
    }

    /** Les sabliers poses, encore dans le niveau. */
    public List<Hourglass> hourglasses() {
        List<Hourglass> glasses = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.glass != null && !slot.glass.isRemoved()) {
                glasses.add(slot.glass);
            }
        }
        return glasses;
    }

    // ------------------------------------------------------------------------------------------------ le tick

    /**
     * Un tick de combat, une fois les cibles rafraichies. Sans canalisation : elle part si elle est due. Relue : les sabliers neufs se posent.
     * Sinon : les sabliers perdus sont refaits, la bulle, la fenetre (les brises se reforment a sa fermeture), puis la fin ou la marque
     * suivante.
     */
    public void tick(ServerLevel level) {
        if (!channeling) {
            if (due()) {
                start(level);
            }
            return;
        }
        if (restartOnTick) {
            restartOnTick = false;
            // relu, le Chronarque n'a pas encore cherche ses cibles : on les compte avant de poser les sabliers
            chronarch.refreshTargets(level);
            begin(level);
            return;
        }
        keepHourglasses(level);
        remaining--;
        int age = CHANNEL - remaining;
        if (age % BUBBLE_EVERY == 0) {
            bubble(level, age);
        }
        if (window > 0 && --window == 0) {
            reformBroken();
        }
        if (remaining <= 0) {
            // personne n'a brise tous les sabliers a temps : il regagne ce qu'il a perdu
            if (heal > 0) {
                chronarch.heal(heal);
            }
            finish(level);
        } else if (age % MARK_EVERY == 0) {
            showHour(level, hour - 1);
        }
    }

    /** Il rembobine maintenant : eveille, vivant, et ses PV au seuil de sa phase ou dessous. */
    private boolean due() {
        float at = threshold(chronarch.phase());
        return at > 0 && !chronarch.awakening() && chronarch.isAlive() && chronarch.getHealth() <= chronarch.getMaxHealth() * at;
    }

    /**
     * Le rembobinage part, tout de suite (s'il ne canalise pas deja) : ses autres attaques s'arretent, le soin est calcule, puis il canalise.
     * Publique : les tests l'appellent ; elle n'attend pas le seuil.
     */
    public void start(ServerLevel level) {
        if (channeling) {
            return;
        }
        chronarch.moves().stop(level);
        heal = Math.min(chronarch.damageTaken(HEAL_WINDOW), HEAL_CAP * chronarch.getMaxHealth());
        remaining = CHANNEL;
        begin(level);
    }

    /**
     * La canalisation commence (ou recommence, relue) : au centre, le geste et le son, des sabliers neufs sur des socles tires, et la marque de
     * l'heure de la grande aiguille allumee seule.
     */
    private void begin(ServerLevel level) {
        channeling = true;
        chronarch.setChanneling(true);
        window = 0;
        chronarch.goHome();
        chronarch.gesture(Chronarch.EVENT_REWIND);
        chronarch.playSound(PikoSounds.CHRONARCH_REWIND.get(), Chronarch.LOUD, 1f);
        removeHourglasses();
        for (BlockPos socket : drawSockets(hourglassCount(chronarch.targets().size()), chronarch.getRandom())) {
            Slot slot = new Slot(socket);
            slots.add(slot);
            place(level, slot);
        }
        BlockPos center = chronarch.center();
        float angle = chronarch.hands().angle(DialHands.Kind.LONG, level.getGameTime());
        hour = Math.floorMod(Math.round(angle / (Mth.TWO_PI / HOURS)), HOURS);
        if (chronarch.pastMidnight()) {
            DialLayout.light(level, center, ALL_HOURS, true);
        } else {
            DialLayout.unlightAll(level, center);
            DialLayout.light(level, center, List.of(hour), true);
        }
        bubble(level, 0);
    }

    /** {@code count} socles du Cadran, tires au hasard sans repetition. */
    private List<BlockPos> drawSockets(int count, RandomSource random) {
        List<BlockPos> left = new ArrayList<>(DialLayout.sockets(chronarch.center()));
        List<BlockPos> drawn = new ArrayList<>();
        while (drawn.size() < count && !left.isEmpty()) {
            drawn.add(left.remove(random.nextInt(left.size())));
        }
        return drawn;
    }

    // ------------------------------------------------------------------------------------------------ les sabliers

    /** Pose un sablier neuf debout sur le socle de {@code slot}, a lui avant d'entrer dans le niveau ; s'il n'y entre pas, il le rend. */
    private void place(ServerLevel level, Slot slot) {
        Hourglass made = PikoEntities.HOURGLASS.get().create(level);
        if (made == null) {
            return;
        }
        Vec3 at = Vec3.atBottomCenterOf(slot.socket.above());
        made.moveTo(at.x, at.y, at.z, 0, 0);
        made.bind(chronarch.getUUID());
        chronarch.adopt(made);
        if (level.addFreshEntity(made)) {
            slot.glass = made;
        } else {
            chronarch.release(made);
        }
    }

    /** Un sablier qui n'est plus dans le niveau (retire, perdu avec son chunk) est refait, entier, sur son socle. */
    private void keepHourglasses(ServerLevel level) {
        for (Slot slot : slots) {
            if (slot.glass != null && level.getEntity(slot.glass.getUUID()) == slot.glass) {
                continue;
            }
            if (slot.glass != null) {
                chronarch.release(slot.glass);
                slot.glass = null;
            }
            place(level, slot);
        }
    }

    /**
     * Un de ses sabliers vient de se briser (ses {@link #HITS} coups) : le premier ouvre la fenetre ; s'ils le sont tous avant qu'elle ne se
     * ferme, le rembobinage rate.
     */
    public void onBroken(Hourglass glass) {
        if (!channeling || !(chronarch.level() instanceof ServerLevel level) || slots.stream().noneMatch(slot -> slot.glass == glass)) {
            return;
        }
        if (window == 0) {
            window = WINDOW;
        }
        for (Slot slot : slots) {
            if (slot.glass == null || slot.glass.isRemoved() || !slot.glass.broken()) {
                return;
            }
        }
        derail(level);
    }

    /** La fenetre se ferme : les sabliers brises se reforment. */
    private void reformBroken() {
        for (Slot slot : slots) {
            if (slot.glass != null && !slot.glass.isRemoved() && slot.glass.broken()) {
                slot.glass.reform();
            }
        }
    }

    private void removeHourglasses() {
        for (Slot slot : slots) {
            if (slot.glass != null) {
                chronarch.release(slot.glass);
                slot.glass.discard();
            }
        }
        slots.clear();
    }

    // ------------------------------------------------------------------------------------------------ la fin

    /** Tous les sabliers brises a temps : le rembobinage rate, il est deregle (epuise) {@link #DERAIL} ticks, sans rien regagner. */
    private void derail(ServerLevel level) {
        finish(level);
        chronarch.exhaust(DERAIL);
        chronarch.gesture(Chronarch.EVENT_DERAIL);
        chronarch.playSound(PikoSounds.CHRONARCH_DERAIL.get(), Chronarch.LOUD, 1f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chronarch.getX(), chronarch.getY(0.5), chronarch.getZ(), 40, 0.8, 1.2, 0.8, 0.2);
    }

    /**
     * Fin de la canalisation, ratee ou non : la phase suivante d'abord (les aiguilles la suivent), puis ses attaques repartent
     * ({@link ChronarchMoves#stop} lit la nouvelle phase : la stase revient toutes les 400 ticks des la seconde) et les marques s'eteignent
     * (apres minuit, les douze restent allumees). Les sabliers sont retires.
     */
    private void finish(ServerLevel level) {
        Chronarch.Phase next = next(chronarch.phase());
        clear();
        chronarch.setPhase(next);
        chronarch.moves().stop(level);
        if (chronarch.pastMidnight()) {
            DialLayout.light(level, chronarch.center(), ALL_HOURS, true);
        }
    }

    /** Repos ou mort : la canalisation s'arrete sans soin ni changement de phase, les sabliers sont retires et les marques s'eteignent. */
    public void cancel(ServerLevel level) {
        boolean was = channeling;
        clear();
        if (was) {
            DialLayout.unlightAll(level, chronarch.center());
        }
    }

    private void clear() {
        channeling = false;
        restartOnTick = false;
        chronarch.setChanneling(false);
        remaining = 0;
        window = 0;
        heal = 0;
        removeHourglasses();
    }

    // ------------------------------------------------------------------------------------------------ l'affichage

    /** La marque allumee passe a l'heure {@code next} ; apres minuit, rien (les douze restent allumees). */
    private void showHour(ServerLevel level, int next) {
        int wrapped = Math.floorMod(next, HOURS);
        if (!chronarch.pastMidnight()) {
            BlockPos center = chronarch.center();
            DialLayout.light(level, center, List.of(hour), false);
            DialLayout.light(level, center, List.of(wrapped), true);
        }
        hour = wrapped;
    }

    /** La bulle de lumiere autour de lui : des points repartis sur une sphere (une spirale doree), qui tourne lentement. */
    private void bubble(ServerLevel level, int age) {
        double x = chronarch.getX(), y = chronarch.getY(0.5), z = chronarch.getZ();
        for (int i = 0; i < BUBBLE_POINTS; i++) {
            double up = 1 - 2 * (i + 0.5) / BUBBLE_POINTS;
            double around = Math.sqrt(1 - up * up);
            double angle = i * GOLDEN_ANGLE + age * BUBBLE_TURN;
            level.sendParticles(ParticleTypes.END_ROD, x + Math.cos(angle) * around * BUBBLE_RADIUS, y + up * BUBBLE_RADIUS,
                    z + Math.sin(angle) * around * BUBBLE_RADIUS, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------------------------------------ sauvegarde

    /** La canalisation en cours et le soin calcule, dans la cle {@code rewind} du NBT du Chronarque. */
    void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putBoolean("channeling", channeling);
        saved.putFloat("heal", heal);
        tag.put("rewind", saved);
    }

    /**
     * Relue en pleine canalisation (et pas au repos) : elle repart a {@link #CHANNEL} ticks avec le soin sauve ; les sabliers neufs se posent
     * au premier tick. Les anciens sabliers ne sont plus a lui : ils disparaissent d'eux-memes. Sans cle : pas de canalisation.
     */
    void load(CompoundTag tag, boolean resting) {
        for (Slot slot : slots) {
            if (slot.glass != null) {
                chronarch.release(slot.glass);
            }
        }
        slots.clear();
        CompoundTag saved = tag.getCompound("rewind");
        channeling = saved.getBoolean("channeling") && !resting;
        float savedHeal = saved.getFloat("heal");
        heal = channeling && Float.isFinite(savedHeal) ? Math.max(0, savedHeal) : 0;
        remaining = channeling ? CHANNEL : 0;
        window = 0;
        restartOnTick = channeling;
        chronarch.setChanneling(channeling);
    }
}
