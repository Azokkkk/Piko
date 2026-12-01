package fr.piko.stellaria.boss.chronarch;

import fr.piko.registry.PikoEffects;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Les aiguilles du Chronarque, une par Chronarque : la grande (20 blocs, du centre au bord) tourne tout le combat, un tour en 400, 280 puis
 * 200 ticks selon la phase ; la petite (12 blocs, un tour en 140 ticks) s'y ajoute en derniere phase. Elles tournent dans le sens des
 * aiguilles d'une montre, comme {@link DialLayout#angleOf} : 0 au nord, l'est a pi / 2.
 * <p>
 * L'etat est ici, dans le Chronarque : l'angle d'une aiguille se calcule d'apres le temps de jeu ({@link #angleAt}), depuis un angle de
 * depart et le tick ou il valait. Un changement de periode repart de l'angle du moment : l'aiguille ne saute jamais. Les entites
 * {@link DialHand} ne servent qu'a l'affichage : posees au centre, elles recoivent ces valeurs et le client fait le meme calcul. Elles ne
 * sont jamais sauvees ; une aiguille perdue (rechargement, retiree) est refaite au tick suivant. Sont sauves, dans la cle {@code hands}, les
 * deux angles du moment et la petite aiguille.
 * <p>
 * Le balayage : a chaque tick de combat, sur la liste des joueurs vises (jamais de recherche dans le niveau), une aiguille touche qui elle
 * vient de passer, du niveau du sol au saut ({@link #reachable}) : 10 degats et un fort recul dans le sens de l'aiguille. On la saute ; un
 * trou ne protege pas. Rien pendant l'eveil du Chronarque. Un joueur fige par la stase ({@link PikoEffects#STASIS}) ne
 * peut ni la sauter ni s'ecarter : il perd {@link #FROZEN_SHARE} de ses PV max (degats d'astre, a travers l'armure) a la place, sans recul.
 */
public final class DialHands {
    /** Les deux aiguilles et leur longueur, en blocs depuis le centre. */
    public enum Kind {
        LONG(20f, 21.2f), SHORT(12f, 12f);

        private final float length;
        private final float reach;

        Kind(float length, float reach) {
            this.length = length;
            this.reach = reach;
        }

        /** La longueur de l'aiguille dessinee (et du rayon du Cadran). */
        public float length() {
            return length;
        }

        /**
         * Jusqu'ou elle touche, du centre au joueur : la grande va jusqu'au bord, dont le coin exterieur du bloc le plus loin est a 21 blocs
         * (21,2 + 0,3 de demi-largeur = 21,5, la portee de {@link Chronarch#onDial}) ; la petite touche a sa longueur.
         */
        public float reach() {
            return reach;
        }
    }

    /** Un tour de la grande aiguille, en ticks, par phase (premiere, seconde, derniere) ; un tour de la petite. */
    public static final List<Integer> LONG_PERIODS = List.of(400, 280, 200);
    public static final int SHORT_PERIOD = 140;
    /** 10 degats et un recul de 1,5 ; au moins 20 ticks avant qu'une aiguille ne retouche le meme joueur (plus pres de l'axe : {@link #cooldown}). */
    public static final float HAND_DAMAGE = 10f;
    public static final double HAND_KNOCKBACK = 1.5;
    public static final int HAND_COOLDOWN = 20;
    /** Elle touche jusqu'a 4 blocs sous le niveau ou l'on se tient (un trou ne protege pas) ; des pieds a 0,6 bloc ou plus en l'air l'ont sautee. */
    public static final int HOLE_DEPTH = 4;
    public static final double JUMP_CLEARANCE = 0.6;
    /** La part des PV max qu'elle enleve a un joueur fige par la stase, qui ne peut pas la sauter (a la place des 10 degats, sans recul). */
    public static final float FROZEN_SHARE = 0.30f;
    /** Le tic-tac, au centre, toutes les 20 ticks. */
    public static final int TICK_EVERY = 20;
    /** Le tic-tac s'entend sur tout le Cadran (le volume n'en etend que la portee) ; le souvenir de l'aiguille du Devoreur le reprend. */
    public static final float TICK_VOLUME = 1.5f;
    /** La demi-largeur d'une aiguille, en blocs : elle touche a 0,3 bloc de sa ligne, et jusqu'a 0,3 bloc au-dela de son bout. */
    private static final double HALF_WIDTH = 0.3;
    /** Sous 1 bloc du centre, c'est l'axe, ou se tient le Chronarque : pas de coup d'aiguille. */
    private static final double AXIS = 1;
    private static final double TAU = Math.PI * 2;

    /** Une aiguille : sa periode, son angle de depart, le tick ou il valait, et l'entite qui l'affiche. */
    private static final class Hand {
        int period;
        float angle0;
        long tick0;
        @Nullable
        DialHand entity;

        Hand(int period, long tick0) {
            this.period = period;
            this.tick0 = tick0;
        }
    }

    private final Chronarch chronarch;
    private final Map<Kind, Hand> hands = new EnumMap<>(Kind.class);
    /** La petite aiguille tourne et touche (derniere phase). Sauve. */
    private boolean shortShown;
    /** Le temps de jeu avant lequel une aiguille ne retouche pas ce joueur. */
    private final Map<UUID, Long> nextHit = new HashMap<>();

    /** Les deux aiguilles partent du nord (minuit) a la naissance du Chronarque. */
    DialHands(Chronarch chronarch) {
        this.chronarch = chronarch;
        long now = chronarch.level().getGameTime();
        hands.put(Kind.LONG, new Hand(longPeriod(Chronarch.Phase.FIRST), now));
        hands.put(Kind.SHORT, new Hand(SHORT_PERIOD, now));
    }

    /** Un tour de la grande aiguille dans cette phase, en ticks. */
    public static int longPeriod(Chronarch.Phase phase) {
        return LONG_PERIODS.get(phase.ordinal());
    }

    /**
     * L'angle d'une aiguille au temps {@code time} (en ticks de jeu, avec la fraction du tick pour le rendu) : {@code angle0} au tick
     * {@code tick0}, plus un tour toutes les {@code period} ticks, ramene de 0 a 2 pi. Le meme calcul cote serveur et cote client.
     */
    public static float angleAt(float angle0, long tick0, int period, double time) {
        double turns = period > 0 ? (time - tick0) / period : 0;
        return wrap(angle0 + TAU * (turns - Math.floor(turns)));
    }

    /** L'angle de cette aiguille au tick {@code gameTime}, de 0 a 2 pi. */
    public float angle(Kind kind, long gameTime) {
        Hand hand = hands.get(kind);
        return angleAt(hand.angle0, hand.tick0, hand.period, gameTime);
    }

    /** Un tour de cette aiguille, en ticks. */
    public int period(Kind kind) {
        return hands.get(kind).period;
    }

    /** La petite aiguille tourne et touche. */
    public boolean shortShown() {
        return shortShown;
    }

    /** Un tour de cette aiguille en {@code period} ticks, a partir de {@code now}, depuis son angle du moment : elle ne saute pas. */
    public void setPeriod(Kind kind, int period, long now) {
        Hand hand = hands.get(kind);
        hand.angle0 = angle(kind, now);
        hand.tick0 = now;
        hand.period = Math.max(1, period);
        sync(hand, kind);
    }

    /** Pour les tests : met cette aiguille a l'angle {@code angle} (radians, comme {@link DialLayout#angleOf}) au tick {@code now}. */
    public void setAngle(Kind kind, float angle, long now) {
        Hand hand = hands.get(kind);
        hand.angle0 = wrap(angle);
        hand.tick0 = now;
        sync(hand, kind);
    }

    /** Montre la petite aiguille (elle apparait au prochain tick de combat) ou la retire. */
    public void showShort(boolean shown) {
        shortShown = shown;
        if (!shown) {
            Hand hand = hands.get(Kind.SHORT);
            if (hand.entity != null) {
                chronarch.release(hand.entity);
                hand.entity.discard();
                hand.entity = null;
            }
        }
    }

    /** La phase change ({@link Chronarch#setPhase}) : la grande aiguille prend la periode de la phase, et la petite ne tourne qu'en derniere. */
    public void phaseChanged(Chronarch.Phase phase, long now) {
        setPeriod(Kind.LONG, longPeriod(phase), now);
        showShort(phase == Chronarch.Phase.LAST);
    }

    /** L'entite qui affiche cette aiguille, si elle est dans le niveau. */
    @Nullable
    public DialHand entity(Kind kind) {
        DialHand entity = hands.get(kind).entity;
        return entity != null && !entity.isRemoved() ? entity : null;
    }

    private boolean shown(Kind kind) {
        return kind == Kind.LONG || shortShown;
    }

    /**
     * Un tick de combat, avec les joueurs vises : les aiguilles affichees (refaites si elles manquent), le tic-tac toutes les
     * {@link #TICK_EVERY} ticks, puis, apres l'eveil, le balayage. Une aiguille touche un joueur qu'elle vient de passer (entre son angle du
     * tick precedent et celui-ci, a {@link #HALF_WIDTH} bloc pres), a 1 bloc au moins du centre et pas plus loin que son bout, a portee
     * ({@link #reachable}), et dont le delai du dernier coup d'aiguille est passe ({@link #cooldown} : une fois par passage).
     */
    public void tick(ServerLevel level, List<ServerPlayer> targets) {
        long now = level.getGameTime();
        for (Kind kind : Kind.values()) {
            if (shown(kind)) {
                keepShown(level, kind);
            }
        }
        BlockPos center = chronarch.center();
        if (now % TICK_EVERY == 0) {
            Vec3 axis = DialLayout.at(center, 0, 0);
            level.playSound(null, axis.x, axis.y, axis.z, PikoSounds.CHRONARCH_TICK.get(), SoundSource.HOSTILE, TICK_VOLUME, 1f);
            nextHit.values().removeIf(time -> time <= now);
        }
        if (chronarch.awakening()) {
            return;
        }
        List<Kind> shown = new ArrayList<>(Kind.values().length);
        List<Sweep> sweeps = new ArrayList<>(Kind.values().length);
        for (Kind kind : Kind.values()) {
            if (shown(kind)) {
                shown.add(kind);
                sweeps.add(new Sweep(angle(kind, now - 1), angle(kind, now), kind.reach()));
            }
        }
        // le niveau ou l'on se tient : le dessus du disque, un bloc au-dessus de ses blocs (arenaFloorY)
        sweep(center, chronarch.arenaFloorY() + 1, targets,
                player -> stillTargeted(level, player) && now >= nextHit.getOrDefault(player.getUUID(), Long.MIN_VALUE), sweeps,
                (player, hand, theta, halfWidth) -> {
                    nextHit.put(player.getUUID(), now + cooldown(shown.get(hand), halfWidth));
                    strike(level, player, theta);
                });
    }

    /** Une aiguille qui balaie, pour {@link #sweep} : son angle au tick precedent ({@code from}) et a celui-ci ({@code to}), et sa portee. */
    public record Sweep(float from, float to, float reach) {}

    /** Ce que fait une aiguille au joueur qu'elle vient de balayer. */
    @FunctionalInterface
    public interface SweepHit {
        /**
         * L'aiguille {@code hand} (son indice dans la liste de {@link #sweep}) touche {@code player}, a l'angle {@code theta} du centre ;
         * {@code halfWidth} est la demi-largeur de l'aiguille, en radians, a sa distance.
         */
        void hit(ServerPlayer player, int hand, float theta, float halfWidth);
    }

    /**
     * Le balayage, commun aux aiguilles du Chronarque et a l'aiguille fantome du Devoreur d'etoiles. Pour chaque joueur de {@code players}
     * pret a etre touche ({@code ready} : il se bat, son delai est passe...), a portee de hauteur ({@link #reachable}, {@code standY} etant
     * le niveau ou l'on se tient) et a 1 bloc au moins de l'axe du bloc {@code center} : la premiere aiguille de {@code hands} qui vient de
     * passer sur lui (entre ses deux angles, a {@link #HALF_WIDTH} bloc pres, soit {@code 0,3 / r} radian a {@code r} blocs du centre) et
     * dont le bout l'atteint ({@code r <= reach + 0,3}) le touche : {@code hit} le recoit. Une seule aiguille par joueur et par tick.
     */
    public static void sweep(BlockPos center, int standY, List<ServerPlayer> players, Predicate<ServerPlayer> ready, List<Sweep> hands,
            SweepHit hit) {
        double poleX = center.getX() + 0.5, poleZ = center.getZ() + 0.5;
        for (ServerPlayer player : players) {
            if (!ready.test(player) || !reachable(player.getY(), standY, player.onGround())) {
                continue;
            }
            double radius = Math.sqrt((player.getX() - poleX) * (player.getX() - poleX) + (player.getZ() - poleZ) * (player.getZ() - poleZ));
            if (radius < AXIS) {
                continue;
            }
            float theta = DialLayout.angleOf(center, player.position());
            float halfWidth = (float) (HALF_WIDTH / radius);
            for (int i = 0; i < hands.size(); i++) {
                Sweep hand = hands.get(i);
                if (radius <= hand.reach() + HALF_WIDTH && swept(hand.from(), hand.to(), theta, halfWidth)) {
                    hit.hit(player, i, theta, halfWidth);
                    break;
                }
            }
        }
    }

    /**
     * Les ticks avant que les aiguilles ne retouchent un joueur que {@code kind} vient de toucher, {@code halfWidth} etant sa demi-largeur
     * en radians a sa distance du centre : {@link #HAND_COOLDOWN} au moins, et assez pour que l'aiguille ait fini de passer sur un joueur
     * immobile. Sa fenetre dure environ 2 x halfWidth / pas + 1 ticks (le pas : l'angle d'un tick) ; pres de l'axe, c'est plus de 20 ticks
     * (39 a 1 bloc en premiere phase). Une aiguille ne touche donc qu'une fois par passage.
     */
    private int cooldown(Kind kind, float halfWidth) {
        double step = TAU / period(kind);
        return Math.max(HAND_COOLDOWN, (int) Math.ceil(2 * halfWidth / step) + 2);
    }

    /**
     * Le coup d'aiguille : 10 degats (le Chronarque en est la source), et s'il porte, un recul dans le sens de l'aiguille (la tangente au
     * cercle, vers les angles qui croissent) ; le joueur est en danger (le recul peut le jeter du disque : le retour d'arene le ramene). Un
     * joueur fige perd {@link #FROZEN_SHARE} de ses PV max a la place, sans recul.
     */
    private void strike(ServerLevel level, ServerPlayer player, float theta) {
        if (player.hasEffect(PikoEffects.STASIS)) {
            if (ChronarchMoves.strikeFrozen(chronarch, player, FROZEN_SHARE)) {
                level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY(0.5), player.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
            }
            return;
        }
        if (player.hurt(chronarch.damageSources().mobAttack(chronarch), HAND_DAMAGE)) {
            // le sens de l'aiguille a l'angle theta : (cos, sin) en (x, z) ; knockback pousse a l'oppose du vecteur donne
            player.knockback(HAND_KNOCKBACK, -Math.cos(theta), -Math.sin(theta));
            player.hurtMarked = true;
            chronarch.markEndangered(player);
            level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY(0.5), player.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        }
    }

    /** L'aiguille est dans le niveau ; sinon (jamais posee, retiree, perdue avec son chunk) une neuve, au centre, a lui avant d'y entrer. */
    private void keepShown(ServerLevel level, Kind kind) {
        Hand hand = hands.get(kind);
        if (hand.entity != null && level.getEntity(hand.entity.getUUID()) == hand.entity) {
            return;
        }
        if (hand.entity != null) {
            chronarch.release(hand.entity);
            hand.entity = null;
        }
        DialHand made = PikoEntities.DIAL_HAND.get().create(level);
        if (made == null) {
            return;
        }
        Vec3 at = DialLayout.at(chronarch.center(), 0, 0);
        made.moveTo(at.x, at.y, at.z, 0, 0);
        made.bind(chronarch.getUUID());
        made.setDial(kind.length(), hand.period, hand.angle0, hand.tick0);
        chronarch.adopt(made);
        if (level.addFreshEntity(made)) {
            hand.entity = made;
        } else {
            chronarch.release(made);
        }
    }

    /** L'aiguille affichee recoit la periode et l'angle de depart (elle tourne cote client par le meme calcul). */
    private void sync(Hand hand, Kind kind) {
        if (hand.entity != null && !hand.entity.isRemoved()) {
            hand.entity.setDial(kind.length(), hand.period, hand.angle0, hand.tick0);
        }
    }

    /** La liste a jusqu'a 20 ticks : un joueur mort, parti, passe en creatif ou en spectateur depuis n'est plus touche. */
    private static boolean stillTargeted(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && player.level() == level && !player.isSpectator() && !player.isCreative();
    }

    /**
     * Vrai si l'angle {@code theta} est entre {@code from - halfWidth} et {@code to + halfWidth}, en tournant de {@code from} vers {@code to}
     * (les angles croissent), modulo 2 pi : le passage par le nord compte.
     */
    public static boolean swept(float from, float to, float theta, float halfWidth) {
        double span = floorMod(to - from);
        return floorMod(theta - (from - halfWidth)) <= span + 2.0 * halfWidth;
    }

    /**
     * Vrai si une aiguille atteint des pieds a {@code feetY}, {@code standY} etant le niveau ou l'on se tient : pas plus de
     * {@link #HOLE_DEPTH} blocs plus bas (un trou ne protege pas), pas sautee (moins de {@link #JUMP_CLEARANCE} bloc au-dessus, ou debout
     * sur un bloc pose), et pas plus de 24 blocs au-dessus (la hauteur de la garde du Cadran).
     */
    public static boolean reachable(double feetY, int standY, boolean onGround) {
        return standY - HOLE_DEPTH <= feetY && (feetY < standY + JUMP_CLEARANCE || onGround) && feetY <= standY + Chronarch.DIAL_ABOVE;
    }

    /**
     * Les angles du moment et la petite aiguille, dans la cle {@code hands} du NBT du Chronarque. Les periodes suivent la phase, sauvee a
     * part ; les entites ne le sont jamais.
     */
    void save(CompoundTag tag, long now) {
        CompoundTag saved = new CompoundTag();
        saved.putFloat("long_angle", angle(Kind.LONG, now));
        saved.putFloat("short_angle", angle(Kind.SHORT, now));
        saved.putBoolean("short_shown", shortShown);
        tag.put("hands", saved);
    }

    /**
     * Relit les angles (ils repartent de {@code now}) et la petite aiguille ; les periodes viennent de la phase relue. Sans cle (un Chronarque
     * sauve avant les aiguilles) : les deux au nord, et la petite seulement en derniere phase.
     */
    void load(CompoundTag tag, Chronarch.Phase phase, long now) {
        CompoundTag saved = tag.getCompound("hands");
        load(Kind.LONG, longPeriod(phase), saved.getFloat("long_angle"), now);
        load(Kind.SHORT, SHORT_PERIOD, saved.getFloat("short_angle"), now);
        shortShown = saved.contains("short_shown") ? saved.getBoolean("short_shown") : phase == Chronarch.Phase.LAST;
    }

    private void load(Kind kind, int period, float angle, long now) {
        Hand hand = hands.get(kind);
        hand.period = period;
        hand.angle0 = Float.isFinite(angle) ? wrap(angle) : 0;
        hand.tick0 = now;
        sync(hand, kind);
    }

    /** {@code angle} ramene de 0 a 2 pi, en float (un angle juste sous 2 pi, arrondi a 2 pi, revient a 0). */
    private static float wrap(double angle) {
        float wrapped = (float) floorMod(angle);
        return wrapped >= (float) TAU ? 0f : wrapped;
    }

    /** {@code angle} ramene de 0 (compris) a 2 pi (exclu). */
    private static double floorMod(double angle) {
        double wrapped = angle - TAU * Math.floor(angle / TAU);
        return wrapped >= TAU ? 0 : wrapped;
    }
}
