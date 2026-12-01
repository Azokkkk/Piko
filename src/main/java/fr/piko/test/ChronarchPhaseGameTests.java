package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sources;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.ChronarchTestKit.build;
import static fr.piko.test.ChronarchTestKit.clear;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.HourMarkBlock;
import fr.piko.stellaria.boss.chronarch.Chronarch;
import fr.piko.stellaria.boss.chronarch.ChronarchMoves;
import fr.piko.stellaria.boss.chronarch.ChronarchRewind;
import fr.piko.stellaria.boss.chronarch.ChronoEcho;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.chronarch.DialHands;
import fr.piko.stellaria.boss.chronarch.DialSummon;
import fr.piko.stellaria.boss.chronarch.EchoTrails;
import fr.piko.stellaria.boss.chronarch.Hourglass;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le rembobinage du Chronarque et ses phases : a 50 % des PV en premiere phase, puis a 20 % en seconde, il revient au centre et canalise
 * 200 ticks, invulnerable ; des sabliers se posent sur les socles du Cadran (un par joueur, trois au plus). Brises tous dans la meme fenetre
 * de 40 ticks (3 coups chacun, de vrais joueurs), le rembobinage rate et il est deregle (epuise) 160 ticks ; sinon il regagne les PV perdus
 * dans les 400 derniers ticks, 15 % au plus. Dans les deux cas, la phase suivante. Des la seconde phase, ses echos : toutes les 400 ticks,
 * les trajets des 100 derniers ticks des 4 joueurs les plus proches, rejoues apres 20 ticks ; 6 degats et Lenteur II, une fois par echo et
 * par joueur. Le niveau de test n'est pas Stellaria : on pose le Cadran
 * par sa fonction de pose, tres haut au-dessus du test, et chaque test qui le pose a son propre {@code batch}. Chaque test a sa propre limite
 * de temps, sous celle du jeu de tests : un test qui cale echoue en nettoyant le Cadran, le Chronarque et les chunks forces.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChronarchPhaseGameTests {
    /** L'est vu du centre : un quart de tour apres le nord. */
    private static final float EAST = Mth.HALF_PI;
    /** 5 blocs au-dessus du niveau ou l'on se tient, en l'air : sur le Cadran, mais les aiguilles passent sous lui et le balancier ne l'atteint pas. */
    private static final double AIR = 5;
    /** Un delai que rien n'atteint pendant un test : ni sonnerie ni stase d'elles-memes. */
    private static final int QUIET = 100_000;
    /** Le rembobinage part au tick qui suit le passage sous le seuil ; on lui laisse cette marge. */
    private static final int START_WITHIN = 5;

    /**
     * Le combat d'un test : le Cadran, les chunks forces autour, le Chronarque, les joueurs entres dans le niveau et les gestes annonces. Tout
     * se retire par {@link #cleanUp}, meme a moitie pose : chaque etape de mise en place nettoie elle-meme si elle echoue. {@link #each} fait
     * tourner le test a chaque tick, sous sa limite de temps.
     */
    private static final class Fight {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos center;
        final List<TestPlayer> joined = new ArrayList<>();
        /** Les gestes annonces : le geste et le temps de jeu de l'annonce. */
        final List<long[]> gestures = new ArrayList<>();
        @Nullable
        Chronarch chronarch;
        long deadline = Long.MAX_VALUE;

        Fight(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.center = ChronarchTestKit.center(helper);
        }

        /** Fait {@code step} ; s'il echoue, tout est retire avant que l'erreur ne remonte. */
        void guard(Runnable step) {
            orCleanUp(this::cleanUp, step);
        }

        /**
         * Pose le Cadran, force les chunks autour et fait descendre le Chronarque sur son socle ; il est eveille, sans sonnerie ni stase qui
         * viennent d'elles-memes, et ses gestes sont notes.
         */
        Chronarch open() {
            guard(() -> {
                build(level, center);
                forceChunks(level, center, 2, true);
                Chronarch made = DialSummon.summon(level, DialLayout.socle(center));
                chronarch = made;
                helper.assertTrue(made.isAlive(), "le Chronarque est descendu");
                listen(made);
                made.setClock(Chronarch.AWAKEN_TICKS);
                made.moves().setChimeTimer(QUIET);
                made.moves().setStasisTimer(QUIET);
            });
            return chronarch;
        }

        /** Note les gestes de ce Chronarque. */
        void listen(Chronarch boss) {
            boss.onGesture(event -> gestures.add(new long[] {event, level.getGameTime()}));
        }

        /**
         * Un vrai joueur entre dans le niveau a l'angle {@code angle}, a {@code radius} blocs du centre et {@code rise} blocs au-dessus du
         * niveau ou l'on se tient, en survie, sorti de son invulnerabilite d'arrivee, avec 1 000 PV, en l'air.
         */
        TestPlayer fighter(String name, float angle, double radius, double rise) {
            return fighter(name, spot(angle, radius, rise));
        }

        /** Un vrai joueur entre dans le niveau en {@code at}, en survie, sorti de son invulnerabilite d'arrivee, avec 1 000 PV, en l'air. */
        TestPlayer fighter(String name, Vec3 at) {
            TestPlayer[] made = new TestPlayer[1];
            guard(() -> {
                made[0] = sturdy(fighterAt(helper, name, at));
                joined.add(made[0]);
                made[0].setOnGround(false);
            });
            return made[0];
        }

        /** Le point a l'angle {@code angle} et a {@code radius} blocs du milieu du bloc central, {@code rise} blocs au-dessus du niveau ou l'on se tient. */
        Vec3 spot(float angle, double radius, double rise) {
            return DialLayout.at(center, angle, radius).add(0, rise, 0);
        }

        /** Le test tourne a chaque tick, et echoue en nettoyant tout s'il n'a pas fini {@code limit} ticks apres maintenant. */
        void each(int limit, Runnable body) {
            deadline = level.getGameTime() + limit;
            helper.onEachTick(() -> guard(() -> {
                if (level.getGameTime() > deadline) {
                    throw new GameTestAssertException("le test n'a pas fini en " + limit + " ticks");
                }
                body.run();
            }));
        }

        /** Echoue si le temps de jeu a passe {@code limit} : {@code what} n'est pas arrive a temps. */
        void before(long limit, String what) {
            if (level.getGameTime() > limit) {
                throw new GameTestAssertException(what + " : rien au tick " + limit + " (on est au tick " + level.getGameTime() + ")");
            }
        }

        /** Les sabliers du niveau autour du Cadran, encore la. */
        List<Hourglass> hourglasses() {
            return level.getEntitiesOfClass(Hourglass.class, box(), glass -> !glass.isRemoved());
        }

        /** Les echos du niveau autour du Cadran, encore la. */
        List<ChronoEcho> echoes() {
            return level.getEntitiesOfClass(ChronoEcho.class, box(), echo -> !echo.isRemoved());
        }

        /** Combien de fois ce geste a ete annonce depuis le tick {@code since} (compris). */
        int heard(byte event, long since) {
            int count = 0;
            for (long[] gesture : gestures) {
                if (gesture[0] == event && gesture[1] >= since) {
                    count++;
                }
            }
            return count;
        }

        /** Le tick de la premiere annonce de ce geste depuis le tick {@code since} (compris) ; -1 s'il n'y en a pas. */
        long firstHeard(byte event, long since) {
            for (long[] gesture : gestures) {
                if (gesture[0] == event && gesture[1] >= since) {
                    return gesture[1];
                }
            }
            return -1;
        }

        AABB box() {
            return new AABB(center).inflate(DialLayout.RADIUS + 4);
        }

        /**
         * Retire les joueurs, le Chronarque, ses aiguilles, ses sabliers et ses echos, le Cadran, et libere les chunks. Plusieurs appels ne font
         * rien de plus.
         */
        void cleanUp() {
            joined.forEach(TestPlayer::leave);
            if (chronarch != null) {
                chronarch.onGesture(null);
                chronarch.discard();
            }
            level.getEntitiesOfClass(DialHand.class, box()).forEach(Entity::discard);
            level.getEntitiesOfClass(Hourglass.class, box()).forEach(Entity::discard);
            level.getEntitiesOfClass(ChronoEcho.class, box()).forEach(Entity::discard);
            clear(level, center);
            forceChunks(level, center, 2, false);
        }
    }

    /** L'angle de l'heure {@code hour} : 30 degres par heure depuis le nord. */
    private static float hour(int hour) {
        return hour * Mth.PI / 6;
    }

    /** Vrai si {@code a} et {@code b} sont egaux a un centieme pres. */
    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    /** L'ecart entre deux angles, en radians, de 0 a pi. */
    private static float gap(float a, float b) {
        float d = Mth.positiveModulo(a - b, Mth.TWO_PI);
        return Math.min(d, Mth.TWO_PI - d);
    }

    /** Les heures dont la marque est allumee. */
    private static List<Integer> litHours(Fight fight) {
        List<Integer> hours = new ArrayList<>();
        for (int hour = 0; hour < 12; hour++) {
            BlockState mark = fight.level.getBlockState(DialLayout.hourMark(fight.center, hour));
            if (mark.is(PikoBlocks.HOUR_MARK.get()) && mark.getValue(HourMarkBlock.LIT)) {
                hours.add(hour);
            }
        }
        return hours;
    }

    /** Chaque sablier est debout sur un socle du Cadran (au milieu du bloc, sur son dessus), et deux sabliers n'ont jamais le meme. */
    private static void assertOnSockets(Fight fight, List<Hourglass> glasses) {
        List<BlockPos> sockets = DialLayout.sockets(fight.center);
        Set<BlockPos> used = new HashSet<>();
        for (Hourglass glass : glasses) {
            BlockPos under = glass.blockPosition().below();
            fight.helper.assertTrue(sockets.contains(under), "le sablier est sur un socle " + sockets + ", pas sur " + under);
            fight.helper.assertTrue(Math.abs(glass.getX() - (under.getX() + 0.5)) < 1e-6 && Math.abs(glass.getZ() - (under.getZ() + 0.5)) < 1e-6
                    && Math.abs(glass.getY() - (under.getY() + 1)) < 1e-6, "debout au milieu du socle : " + glass.position());
            fight.helper.assertTrue(used.add(under), "deux sabliers sur le meme socle " + under);
        }
    }

    // ------------------------------------------------------------------------------------------------ le calcul

    /** Un sablier par joueur vise, un au moins et trois au plus ; et les valeurs du rembobinage. */
    @GameTest(template = "empty", batch = "chronarch_rewind_math")
    public static void hourglassCountScales(GameTestHelper helper) {
        List<Integer> counts = IntStream.of(1, 2, 3, 5).map(ChronarchRewind::hourglassCount).boxed().toList();
        helper.assertTrue(counts.equals(List.of(1, 2, 3, 3)), "1, 2, 3 et 3 sabliers pour 1, 2, 3 et 5 joueurs : " + counts);
        helper.assertTrue(ChronarchRewind.hourglassCount(0) == 1, "personne a viser : un sablier quand meme");
        helper.assertTrue(ChronarchRewind.CHANNEL == 200 && ChronarchRewind.WINDOW == 40 && ChronarchRewind.HITS == 3,
                "200 ticks de canalisation, une fenetre de 40 ticks, 3 coups par sablier");
        helper.assertTrue(ChronarchRewind.HEAL_WINDOW == 400 && ChronarchRewind.HEAL_CAP == 0.15f && ChronarchRewind.DERAIL == 160,
                "le soin des 400 derniers ticks, 15 % au plus ; deregle 160 ticks");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le depart

    /**
     * A 49 % des PV en premiere phase, le Chronarque canalise, mais pas pendant son eveil. Il revient au centre (on l'en a ecarte), annonce son
     * geste, et un sablier (seul joueur) se pose sur un socle. Rien ne le blesse, ni un coup de joueur ni un degat d'effet ; /kill passe, lui :
     * il meurt, la canalisation s'arrete et le sablier disparait.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_half", timeoutTicks = 120)
    public static void rewindStartsAtHalf(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("moitie", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        int[] part = {0};
        fight.guard(() -> {
            chronarch.setClock(0);
            BlockPos home = chronarch.home();
            chronarch.moveTo(home.getX() + 6.5, home.getY(), home.getZ() + 0.5);
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(100, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                helper.assertFalse(rewind.channeling() || chronarch.isChanneling(), "pendant son eveil, il ne rembobine pas");
                if (now - mark[0] >= 10) {
                    helper.assertTrue(chronarch.awakening(), "il s'eveille encore");
                    chronarch.setClock(Chronarch.AWAKEN_TICKS);
                    part[0] = 1;
                    mark[0] = now;
                }
                return;
            }
            if (!rewind.channeling()) {
                fight.before(mark[0] + START_WITHIN, "eveille a 49 %, il rembobine");
                return;
            }
            helper.assertTrue(chronarch.isChanneling(), "la canalisation est envoyee aux clients");
            helper.assertTrue(rewind.remaining() >= ChronarchRewind.CHANNEL - 1 && rewind.remaining() <= ChronarchRewind.CHANNEL,
                    "200 ticks de canalisation : il en reste " + rewind.remaining());
            Vec3 home = Vec3.atBottomCenterOf(chronarch.home());
            helper.assertTrue(chronarch.position().distanceTo(home) < 0.01, "il est revenu au centre " + home + " : " + chronarch.position());
            helper.assertTrue(fight.heard(Chronarch.EVENT_REWIND, mark[0]) == 1, "le geste du rembobinage est annonce une fois");
            List<Hourglass> glasses = fight.hourglasses();
            helper.assertTrue(glasses.size() == ChronarchRewind.hourglassCount(1) && glasses.size() == 1,
                    "seul : un sablier, pas " + glasses.size());
            helper.assertTrue(new HashSet<>(rewind.hourglasses()).equals(new HashSet<>(glasses)) && chronarch.owns(glasses.get(0).getUUID()),
                    "le sablier est a lui");
            assertOnSockets(fight, glasses);

            float health = chronarch.getHealth();
            helper.assertFalse(chronarch.hurt(hit(helper, player), 10), "un coup de joueur ne porte pas");
            helper.assertFalse(chronarch.hurt(sources(helper).magic(), 10), "un degat d'effet non plus");
            helper.assertTrue(chronarch.getHealth() == health, "il n'a rien perdu : " + chronarch.getHealth() + " pour " + health);
            helper.assertTrue(fight.heard(Chronarch.EVENT_HURT, mark[0]) == 0, "aucun coup n'a porte");

            helper.assertTrue(chronarch.hurt(sources(helper).genericKill(), Float.MAX_VALUE), "/kill passe");
            helper.assertTrue(chronarch.isDeadOrDying(), "il est mort");
            helper.assertFalse(rewind.channeling() || chronarch.isChanneling(), "mort, il ne canalise plus");
            helper.assertTrue(glasses.get(0).isRemoved() && fight.hourglasses().isEmpty(), "mort, son sablier a disparu");
            fight.cleanUp();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ les sabliers

    /**
     * Seul, 3 coups d'un vrai joueur brisent le sablier : tous sont brises dans la fenetre, le rembobinage rate. Il est deregle 160 ticks
     * (epuise), ne regagne rien, passe en seconde phase, et sa stase revient au rythme de la seconde (400 ticks). Pendant l'epuisement, une
     * sonnerie et une stase dues et un joueur a portee du balancier ne donnent rien ; la grande aiguille tourne et touche toujours. Des la fin
     * de l'epuisement, la sonnerie due part.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_fail", timeoutTicks = 280)
    public static void breakingAllHourglassesFails(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("deregle", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        ChronarchMoves moves = chronarch.moves();
        long[] mark = {0};
        int[] part = {0};
        float[] health = {0};
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(250, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!rewind.channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                    return;
                }
                List<Hourglass> glasses = fight.hourglasses();
                helper.assertTrue(glasses.size() == 1, "seul : un sablier, pas " + glasses.size());
                Hourglass glass = glasses.get(0);
                float before = chronarch.getHealth();
                player.attack(glass);
                player.attack(glass);
                helper.assertTrue(glass.hits() == 2 && !glass.broken() && rewind.channeling(), "deux coups : pas encore brise (" + glass.hits() + ")");
                player.attack(glass);
                helper.assertFalse(rewind.channeling() || chronarch.isChanneling(), "tous les sabliers brises : le rembobinage rate");
                helper.assertTrue(chronarch.isExhausted(), "il est deregle : epuise");
                helper.assertTrue(fight.heard(Chronarch.EVENT_DERAIL, mark[0]) == 1, "le geste du deraillement est annonce");
                helper.assertTrue(chronarch.phase() == Chronarch.Phase.SECOND, "la seconde phase, pas " + chronarch.phase());
                helper.assertTrue(chronarch.getHealth() == before, "aucun PV rendu : " + chronarch.getHealth() + " pour " + before);
                helper.assertTrue(glass.isRemoved() && fight.hourglasses().isEmpty(), "le sablier est retire");
                helper.assertTrue(litHours(fight).isEmpty(), "les marques s'eteignent : " + litHours(fight));
                helper.assertTrue(moves.stasisTimer() <= ChronarchMoves.STASIS_EVERY_FAST && moves.stasisTimer() > ChronarchMoves.STASIS_EVERY_FAST - 5,
                        "la stase revient au rythme de la seconde phase, 400 ticks : " + moves.stasisTimer());
                // epuise : une sonnerie et une stase dues, le joueur a portee du balancier, juste devant la grande aiguille
                player.moveTo(fight.spot(EAST, 2, 0));
                player.setOnGround(true);
                chronarch.hands().setAngle(DialHands.Kind.LONG, EAST - 0.3f, now);
                moves.setChimeTimer(1);
                moves.setStasisTimer(1);
                health[0] = player.getHealth();
                mark[0] = now;
                part[0] = 1;
                return;
            }
            long since = now - mark[0];
            if (since < ChronarchRewind.DERAIL) {
                helper.assertTrue(chronarch.isExhausted(), "deregle 160 ticks : plus epuise apres " + since);
                helper.assertTrue(fight.heard(Chronarch.EVENT_CHIME, mark[0]) + fight.heard(Chronarch.EVENT_STASIS, mark[0])
                        + fight.heard(Chronarch.EVENT_PENDULUM, mark[0]) == 0 && !moves.chimePending() && !moves.stasisPending()
                        && !moves.pendulumPending(), "epuise : ni sonnerie, ni stase, ni balancier");
                return;
            }
            if (since == ChronarchRewind.DERAIL) {
                helper.assertFalse(chronarch.isExhausted(), "160 ticks plus tard, l'epuisement est fini");
                helper.assertTrue(player.getHealth() < health[0], "la grande aiguille a tourne et touche pendant l'epuisement : " + player.getHealth());
            }
            long chime = fight.firstHeard(Chronarch.EVENT_CHIME, mark[0]);
            if (chime < 0) {
                fight.before(mark[0] + ChronarchRewind.DERAIL + 3, "l'epuisement fini, la sonnerie due part");
                return;
            }
            helper.assertTrue(chime >= mark[0] + ChronarchRewind.DERAIL, "la sonnerie part apres l'epuisement : au tick " + (chime - mark[0]));
            fight.cleanUp();
            helper.succeed();
        });
    }

    /**
     * Trois coups d'un faux joueur et trois fleches sans tireur ne touchent pas le sablier ; la fleche d'un vrai joueur, si.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_fake", timeoutTicks = 60)
    public static void fakePlayerCannotBreakHourglass(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("archer", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(40, () -> {
            if (!rewind.channeling()) {
                fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                return;
            }
            Hourglass glass = fight.hourglasses().get(0);
            FakePlayer machine = FakePlayerFactory.getMinecraft(fight.level);
            machine.moveTo(glass.getX() + 1, glass.getY(), glass.getZ());
            for (int i = 0; i < 3; i++) {
                helper.assertFalse(glass.hurt(sources(helper).playerAttack(machine), 5), "un faux joueur ne le touche pas");
                Arrow stray = new Arrow(EntityType.ARROW, fight.level);
                stray.moveTo(glass.position());
                helper.assertFalse(glass.hurt(sources(helper).arrow(stray, null), 5), "une fleche sans tireur ne le touche pas");
            }
            helper.assertTrue(glass.hits() == 0 && !glass.broken() && rewind.channeling(), "le sablier est intact : " + glass.hits() + " coups");
            Arrow shot = new Arrow(EntityType.ARROW, fight.level);
            shot.setOwner(player);
            helper.assertTrue(glass.hurt(sources(helper).arrow(shot, player), 5) && glass.hits() == 1, "la fleche d'un vrai joueur compte");
            fight.cleanUp();
            helper.succeed();
        });
    }

    /**
     * Un joueur creatif (ou spectateur) ne brise pas un sablier : le Chronarque les epargne tous (mains, sonnerie, minuit, stase). Trois coups
     * d'un creatif, de sa main et de sa fleche : le sablier est intact et la canalisation n'est pas deregle.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_creative", timeoutTicks = 60)
    public static void creativeCannotBreakHourglass(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer admin = fight.fighter("admin_creatif", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        fight.guard(() -> {
            admin.setGameMode(GameType.CREATIVE);
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(40, () -> {
            if (!rewind.channeling()) {
                fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                return;
            }
            Hourglass glass = fight.hourglasses().get(0);
            for (int i = 0; i < 3; i++) {
                helper.assertFalse(glass.hurt(sources(helper).playerAttack(admin), 5), "un creatif ne le touche pas");
                Arrow shot = new Arrow(EntityType.ARROW, fight.level);
                shot.setOwner(admin);
                helper.assertFalse(glass.hurt(sources(helper).arrow(shot, admin), 5), "la fleche d'un creatif ne le touche pas");
            }
            helper.assertTrue(glass.hits() == 0 && !glass.broken() && rewind.channeling() && !chronarch.isExhausted(),
                    "le sablier est intact, le rembobinage continue : " + glass.hits() + " coups");
            admin.setGameMode(GameType.SPECTATOR);
            helper.assertFalse(glass.hurt(sources(helper).playerAttack(admin), 5), "un spectateur ne le touche pas non plus");
            fight.cleanUp();
            helper.succeed();
        });
    }

    /**
     * A deux joueurs, deux sabliers, sur deux socles differents. On en brise un seul : la canalisation continue ; 41 ticks plus tard, la
     * fenetre est fermee et il s'est reforme (entier, sans coup), et la canalisation continue toujours.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_reform", timeoutTicks = 100)
    public static void brokenHourglassReforms(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer one = fight.fighter("sablier_un", hour(3), 10, AIR);
        fight.fighter("sablier_deux", hour(9), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        int[] part = {0};
        Hourglass[] glasses = new Hourglass[2];
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(80, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!rewind.channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                    return;
                }
                List<Hourglass> all = fight.hourglasses();
                helper.assertTrue(all.size() == 2 && ChronarchRewind.hourglassCount(2) == 2, "deux joueurs : deux sabliers, pas " + all.size());
                assertOnSockets(fight, all);
                glasses[0] = all.get(0);
                glasses[1] = all.get(1);
                for (int i = 0; i < ChronarchRewind.HITS; i++) {
                    helper.assertTrue(glasses[0].hurt(hit(helper, one), 1), "le coup d'un vrai joueur compte");
                }
                helper.assertTrue(glasses[0].broken() && !glasses[1].broken(), "l'un est brise, l'autre non");
                helper.assertTrue(rewind.channeling(), "un seul brise : la canalisation continue");
                mark[0] = now;
                part[0] = 1;
                return;
            }
            long since = now - mark[0];
            if (since < ChronarchRewind.WINDOW) {
                helper.assertTrue(glasses[0].broken() && rewind.channeling(), "la fenetre est ouverte : il reste brise (tick " + since + ")");
            } else if (since == ChronarchRewind.WINDOW + 1) {
                helper.assertFalse(glasses[0].isRemoved(), "c'est le meme sablier, reforme sur place");
                helper.assertTrue(!glasses[0].broken() && glasses[0].hits() == 0, "la fenetre fermee, il est reforme : " + glasses[0].hits() + " coups");
                helper.assertTrue(rewind.channeling() && rewind.remaining() > 0, "la canalisation continue");
                helper.assertTrue(fight.hourglasses().size() == 2, "toujours deux sabliers");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ la fin

    /**
     * Personne ne brise les sabliers. 300 PV perdus dans les 400 ticks d'avant (un degat qui passe les plafonds) : au bout des 200 ticks, il
     * en regagne 300, et passe en seconde phase (la stase revient au rythme de la seconde). Le journal oublie ce degat 400 ticks apres. Puis,
     * remis en premiere phase, 1 000 PV perdus : il en regagne 675 (15 % de 4 500).
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_heal", timeoutTicks = 720)
    public static void unbrokenRewindHeals(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.fighter("soin", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] hitAt = {0};
        long[] mark = {0};
        int[] part = {0};
        float[] health = {0};
        fight.guard(() -> {
            helper.assertTrue(chronarch.getMaxHealth() == 4500, "seul : 4 500 PV");
            chronarch.setHealth(chronarch.getMaxHealth() * 0.5f + 200);
            helper.assertTrue(chronarch.hurt(sources(helper).genericKill(), 300), "300 PV perdus");
            hitAt[0] = fight.level.getGameTime();
            helper.assertTrue(near(chronarch.damageTaken(ChronarchRewind.HEAL_WINDOW), 300) && near(chronarch.damageTaken(1), 300),
                    "le journal tient les 300 PV perdus : " + chronarch.damageTaken(ChronarchRewind.HEAL_WINDOW));
            mark[0] = hitAt[0];
        });
        fight.each(680, () -> {
            long now = fight.level.getGameTime();
            switch (part[0]) {
                case 0, 3 -> {
                    if (!rewind.channeling()) {
                        fight.before(mark[0] + START_WITHIN, "sous la moitie, il rembobine");
                        return;
                    }
                    float expected = part[0] == 0 ? 300 : 675;
                    helper.assertTrue(near(rewind.heal(), expected), "le soin calcule : " + expected + ", pas " + rewind.heal());
                    health[0] = chronarch.getHealth();
                    mark[0] = now;
                    part[0]++;
                }
                case 1, 4 -> {
                    if (rewind.channeling()) {
                        helper.assertTrue(chronarch.getHealth() == health[0], "rien n'est rendu avant la fin : " + chronarch.getHealth());
                        return;
                    }
                    float expected = part[0] == 1 ? 300 : 675;
                    helper.assertTrue(now - mark[0] == ChronarchRewind.CHANNEL, "la canalisation a dure 200 ticks : " + (now - mark[0]));
                    helper.assertTrue(near(chronarch.getHealth(), health[0] + expected),
                            "il regagne " + expected + " PV : " + (chronarch.getHealth() - health[0]));
                    helper.assertTrue(chronarch.phase() == Chronarch.Phase.SECOND, "la seconde phase, pas " + chronarch.phase());
                    helper.assertTrue(chronarch.moves().stasisTimer() <= ChronarchMoves.STASIS_EVERY_FAST,
                            "la stase revient au rythme de la seconde phase, 400 ticks au plus : " + chronarch.moves().stasisTimer());
                    if (part[0] == 4) {
                        fight.cleanUp();
                        helper.succeed();
                        return;
                    }
                    part[0] = 2;
                }
                default -> {
                    if (chronarch.damageTaken(ChronarchRewind.HEAL_WINDOW) > 0) {
                        fight.before(hitAt[0] + ChronarchRewind.HEAL_WINDOW, "le journal oublie le degat");
                        return;
                    }
                    helper.assertTrue(now == hitAt[0] + ChronarchRewind.HEAL_WINDOW, "le journal oublie le degat 400 ticks apres : " + (now - hitAt[0]));
                    chronarch.setPhase(Chronarch.Phase.FIRST);
                    chronarch.setHealth(chronarch.getMaxHealth() * 0.5f + 500);
                    helper.assertTrue(chronarch.hurt(sources(helper).genericKill(), 1000), "1 000 PV perdus");
                    helper.assertTrue(near(chronarch.damageTaken(ChronarchRewind.HEAL_WINDOW), 1000), "le journal tient les 1 000 PV perdus");
                    mark[0] = now;
                    part[0] = 3;
                }
            }
        });
    }

    /**
     * A 19 % des PV en seconde phase, un second rembobinage ; a la fin, la derniere phase, et la petite aiguille est la. En derniere phase,
     * plus de rembobinage.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_second", timeoutTicks = 260)
    public static void secondRewindAtTwentyPercent(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.fighter("second", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        int[] part = {0};
        fight.guard(() -> {
            chronarch.setPhase(Chronarch.Phase.SECOND);
            chronarch.setHealth(chronarch.getMaxHealth() * 0.19f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(230, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!rewind.channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 19 % en seconde phase, il rembobine");
                    return;
                }
                helper.assertTrue(chronarch.phase() == Chronarch.Phase.SECOND && fight.hourglasses().size() == 1, "seconde phase, un sablier");
                mark[0] = now;
                part[0] = 1;
            } else if (part[0] == 1) {
                if (rewind.channeling()) {
                    fight.before(mark[0] + ChronarchRewind.CHANNEL + 2, "la canalisation finit");
                    return;
                }
                helper.assertTrue(chronarch.phase() == Chronarch.Phase.LAST, "la derniere phase, pas " + chronarch.phase());
                helper.assertTrue(chronarch.hands().shortShown(), "la petite aiguille tourne");
                mark[0] = now;
                part[0] = 2;
            } else if (now - mark[0] >= 3) {
                helper.assertTrue(chronarch.hands().entity(DialHands.Kind.SHORT) != null, "la petite aiguille est affichee");
                helper.assertFalse(rewind.channeling(), "en derniere phase, plus de rembobinage");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * Pendant la canalisation, une sonnerie et une stase dues n'arrivent pas, et le balancier ne se leve pas devant un joueur a portee ; a la
     * fin, leurs minuteurs repartent du debut. Les marques s'allument l'une apres l'autre, une seule a la fois, dans le sens inverse des
     * aiguilles d'une montre, une toutes les 10 ticks ; la grande aiguille tourne toujours.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_quiet", timeoutTicks = 260)
    public static void noChimeNorStasisWhileChanneling(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.fighter("calme", hour(3), 10, AIR);
        TestPlayer close = fight.fighter("calme_proche", EAST, 2, 0);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        ChronarchMoves moves = chronarch.moves();
        long[] mark = {0};
        int[] part = {0};
        long[] changed = {0};
        int[] steps = {0};
        List<Integer> shown = new ArrayList<>();
        float[] angle = {0};
        fight.guard(() -> {
            close.setOnGround(true);
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(230, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!rewind.channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                    return;
                }
                moves.setChimeTimer(1);
                moves.setStasisTimer(1);
                List<Integer> lit = litHours(fight);
                helper.assertTrue(lit.size() == 1, "au depart, une marque allumee : " + lit);
                shown.addAll(lit);
                angle[0] = chronarch.hands().angle(DialHands.Kind.LONG, now);
                mark[0] = now;
                changed[0] = now;
                part[0] = 1;
                return;
            }
            long since = now - mark[0];
            boolean quiet = fight.heard(Chronarch.EVENT_CHIME, mark[0]) + fight.heard(Chronarch.EVENT_STASIS, mark[0])
                    + fight.heard(Chronarch.EVENT_PENDULUM, mark[0]) == 0;
            if (rewind.channeling()) {
                helper.assertTrue(quiet && !moves.chimePending() && !moves.stasisPending() && !moves.pendulumPending(),
                        "pendant la canalisation : ni sonnerie, ni stase, ni balancier (tick " + since + ")");
                List<Integer> lit = litHours(fight);
                helper.assertTrue(lit.size() == 1, "une seule marque allumee a la fois : " + lit + " (tick " + since + ")");
                int last = shown.get(shown.size() - 1);
                if (lit.get(0) != last) {
                    helper.assertTrue(lit.get(0) == Math.floorMod(last - 1, 12), "la marque suivante, a rebours : " + last + " puis " + lit.get(0));
                    helper.assertTrue(now - changed[0] == ChronarchRewind.MARK_EVERY, "une marque toutes les 10 ticks : " + (now - changed[0]));
                    shown.add(lit.get(0));
                    changed[0] = now;
                    steps[0]++;
                }
                if (since == 20) {
                    float turned = gap(chronarch.hands().angle(DialHands.Kind.LONG, now), angle[0]);
                    helper.assertTrue(Math.abs(turned - 20 * Mth.TWO_PI / 400) < 0.01f, "la grande aiguille tourne toujours : " + turned);
                }
                return;
            }
            // le balancier peut se lever des le tick de la fin (le joueur proche est a portee) ; la sonnerie et la stase, non
            helper.assertTrue(fight.heard(Chronarch.EVENT_CHIME, mark[0]) + fight.heard(Chronarch.EVENT_STASIS, mark[0]) == 0,
                    "la canalisation finie, ni sonnerie ni stase ne sont parties");
            helper.assertTrue(steps[0] == ChronarchRewind.CHANNEL / ChronarchRewind.MARK_EVERY - 1, "19 pas a rebours : " + steps[0] + ", " + shown);
            helper.assertTrue(litHours(fight).isEmpty(), "les marques s'eteignent : " + litHours(fight));
            helper.assertTrue(moves.chimeTimer() > ChronarchMoves.CHIME_EVERY - 5 && moves.stasisTimer() > ChronarchMoves.STASIS_EVERY_FAST - 5
                    && moves.stasisTimer() <= ChronarchMoves.STASIS_EVERY_FAST, "les minuteurs repartent du debut : " + moves.chimeTimer() + " et "
                            + moves.stasisTimer());
            fight.cleanUp();
            helper.succeed();
        });
    }

    /** Un repos en pleine canalisation l'arrete : les sabliers sont retires, les marques s'eteignent, et un coup porte de nouveau. */
    @GameTest(template = "empty", batch = "chronarch_rewind_rest", timeoutTicks = 60)
    public static void restCancelsRewind(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("repos", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchRewind rewind = chronarch.rewind();
        long[] mark = {0};
        int[] part = {0};
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(40, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!rewind.channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                    return;
                }
                List<Hourglass> glasses = fight.hourglasses();
                helper.assertTrue(glasses.size() == 1 && !litHours(fight).isEmpty(), "un sablier, une marque allumee");
                chronarch.startRest();
                helper.assertTrue(chronarch.isResting(), "au repos");
                helper.assertFalse(rewind.channeling() || chronarch.isChanneling(), "au repos, la canalisation s'arrete");
                helper.assertTrue(rewind.remaining() == 0 && rewind.hourglasses().isEmpty(), "plus rien en cours");
                helper.assertTrue(glasses.get(0).isRemoved() && fight.hourglasses().isEmpty(), "le sablier est retire");
                helper.assertTrue(litHours(fight).isEmpty(), "les marques s'eteignent : " + litHours(fight));
                float health = chronarch.getHealth();
                helper.assertTrue(chronarch.hurt(hit(helper, player), 10) && chronarch.getHealth() < health, "un coup porte de nouveau");
                mark[0] = now;
                part[0] = 1;
            } else if (now - mark[0] >= 5) {
                helper.assertFalse(rewind.channeling(), "il ne repart pas");
                helper.assertTrue(fight.hourglasses().isEmpty() && litHours(fight).isEmpty(), "ni sablier ni marque");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * Trois joueurs, la canalisation relue : sa premiere action (avant que le Chronarque ait rafraichi ses cibles) pose trois sabliers, le
     * nombre de joueurs, et non un seul faute de cibles encore connues.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_reload_count", timeoutTicks = 120)
    public static void rewindReloadKeepsHourglassCount(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.fighter("compte_un", hour(2), 10, AIR);
        fight.fighter("compte_deux", hour(6), 10, AIR);
        fight.fighter("compte_trois", hour(10), 10, AIR);
        Chronarch chronarch = fight.open();
        long[] mark = {0};
        int[] part = {0};
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.49f);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(100, () -> {
            if (part[0] == 0) {
                if (!chronarch.rewind().channeling()) {
                    fight.before(mark[0] + START_WITHIN, "a 49 %, il rembobine");
                    return;
                }
                helper.assertTrue(fight.hourglasses().size() == 3, "trois joueurs, trois sabliers : " + fight.hourglasses().size());
                CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
                Chronarch loaded = PikoEntities.CHRONARCH.get().create(fight.level);
                loaded.load(saved);
                chronarch.discard();
                fight.chronarch = loaded;
                fight.listen(loaded);
                helper.assertTrue(fight.level.addFreshEntity(loaded), "le Chronarque relu revient dans le niveau");
                helper.assertTrue(loaded.targets().isEmpty(), "relu, il ne connait pas encore ses cibles");
                // le premier tick de la canalisation relue, avant le rafraichissement des cibles par le Chronarque
                loaded.rewind().tick(fight.level);
                int count = loaded.rewind().hourglasses().size();
                helper.assertTrue(count == ChronarchRewind.hourglassCount(3) && count == 3, "trois sabliers apres le rechargement, pas " + count);
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * On sauve en pleine canalisation (deux joueurs) et on recharge : la cle {@code rewind} garde la canalisation et le soin ; relue, la
     * canalisation repart a 200 ticks avec le meme soin. Au premier tick, deux sabliers neufs se posent, a lui ; les anciens, jamais sauves, ont
     * disparu.
     */
    @GameTest(template = "empty", batch = "chronarch_rewind_reload", timeoutTicks = 120)
    public static void rewindSurvivesReload(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.fighter("recharge_un", hour(3), 10, AIR);
        fight.fighter("recharge_deux", hour(9), 10, AIR);
        Chronarch chronarch = fight.open();
        long[] mark = {0};
        int[] part = {0};
        List<Hourglass> old = new ArrayList<>();
        Chronarch[] copy = new Chronarch[1];
        fight.guard(() -> {
            chronarch.setHealth(chronarch.getMaxHealth() * 0.5f + 100);
            helper.assertTrue(chronarch.hurt(sources(helper).genericKill(), 300), "300 PV perdus");
            mark[0] = fight.level.getGameTime();
        });
        fight.each(100, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (!chronarch.rewind().channeling()) {
                    fight.before(mark[0] + START_WITHIN, "sous la moitie, il rembobine");
                    return;
                }
                old.addAll(fight.hourglasses());
                helper.assertTrue(old.size() == 2 && near(chronarch.rewind().heal(), 300), "deux sabliers, 300 PV a rendre");
                mark[0] = now;
                part[0] = 1;
            } else if (part[0] == 1) {
                if (now - mark[0] < 50) {
                    return;
                }
                helper.assertTrue(chronarch.rewind().remaining() == ChronarchRewind.CHANNEL - 50, "150 ticks restent : " + chronarch.rewind().remaining());
                CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
                CompoundTag savedRewind = saved.getCompound("rewind");
                helper.assertTrue(savedRewind.getBoolean("channeling") && near(savedRewind.getFloat("heal"), 300), "la cle rewind : " + savedRewind);
                for (Hourglass glass : old) {
                    helper.assertFalse(glass.shouldBeSaved(), "un sablier n'est jamais sauve");
                }
                Chronarch loaded = PikoEntities.CHRONARCH.get().create(fight.level);
                loaded.load(saved);
                helper.assertTrue(loaded.rewind().channeling() && loaded.isChanneling(), "relu, il canalise");
                helper.assertTrue(loaded.rewind().remaining() == ChronarchRewind.CHANNEL, "la canalisation repart a 200 : " + loaded.rewind().remaining());
                helper.assertTrue(near(loaded.rewind().heal(), 300), "le meme soin : " + loaded.rewind().heal());
                helper.assertTrue(loaded.rewind().hourglasses().isEmpty(), "relu, pas encore de sablier : ils se posent au premier tick");
                chronarch.discard();
                fight.chronarch = loaded;
                fight.listen(loaded);
                copy[0] = loaded;
                helper.assertTrue(fight.level.addFreshEntity(loaded), "le Chronarque relu revient dans le niveau");
                mark[0] = now;
                part[0] = 2;
            } else if (now - mark[0] >= 2) {
                Chronarch loaded = copy[0];
                for (Hourglass glass : old) {
                    helper.assertTrue(glass.isRemoved() && !loaded.owns(glass.getUUID()), "les anciens sabliers ont disparu");
                }
                List<Hourglass> glasses = fight.hourglasses();
                helper.assertTrue(glasses.size() == 2 && new HashSet<>(loaded.rewind().hourglasses()).equals(new HashSet<>(glasses)),
                        "deux sabliers neufs : " + glasses.size());
                for (Hourglass glass : glasses) {
                    helper.assertTrue(loaded.owns(glass.getUUID()) && !old.contains(glass), "un sablier neuf, a lui");
                }
                assertOnSockets(fight, glasses);
                helper.assertTrue(loaded.rewind().channeling() && loaded.rewind().remaining() >= ChronarchRewind.CHANNEL - 2,
                        "la canalisation suit son cours depuis 200 : " + loaded.rewind().remaining());
                helper.assertTrue(fight.heard(Chronarch.EVENT_REWIND, mark[0]) == 1, "relu, le geste du rembobinage est annonce de nouveau");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ les echos

    /** Le pas du joueur qu'on deplace en ligne droite : 0,2 bloc par tick, plus que l'ecart permis (0,1) entre deux points voisins. */
    private static final double STEP = 0.2;

    /** Vrai si les deux trajets ont les memes points, dans le meme ordre. */
    private static boolean samePoints(List<Vec3> a, List<Vec3> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).distanceTo(b.get(i)) > 1e-6) {
                return false;
            }
        }
        return true;
    }

    /** Les UUID des joueurs dont ces echos rejouent le trajet. */
    private static Set<UUID> echoSources(List<ChronoEcho> echoes) {
        return echoes.stream().map(ChronoEcho::source).collect(Collectors.toSet());
    }

    /**
     * Les valeurs des echos ; et leur minuteur, sauve dans la cle {@code moves} : relu, il revient ; sans la cle (un Chronarque sauve avant les
     * echos), il repart a 400.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_math")
    public static void echoValuesAndSave(GameTestHelper helper) {
        helper.assertTrue(EchoTrails.TRACK == 100 && EchoTrails.EVERY == 400 && EchoTrails.DELAY == 20 && EchoTrails.MAX_ECHOES == 4,
                "100 points de trajet, toutes les 400 ticks, rejoues apres 20 ticks, 4 echos au plus");
        helper.assertTrue(EchoTrails.DAMAGE == 6f && EchoTrails.SLOW_TICKS == 60 && EchoTrails.SLOW_LEVEL == 1, "6 degats, Lenteur II pendant 60 ticks");
        // jamais dans le niveau : rien a retirer
        Chronarch chronarch = PikoEntities.CHRONARCH.get().create(helper.getLevel());
        helper.assertTrue(chronarch.moves().echoTimer() == EchoTrails.EVERY, "neuf : les echos dans 400 ticks, pas " + chronarch.moves().echoTimer());
        chronarch.moves().setEchoTimer(123);
        CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
        CompoundTag savedMoves = saved.getCompound("moves");
        helper.assertTrue(savedMoves.getInt("echo_timer") == 123, "la cle moves garde le minuteur des echos : " + savedMoves);
        Chronarch loaded = PikoEntities.CHRONARCH.get().create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(loaded.moves().echoTimer() == 123, "relu, le minuteur revient : " + loaded.moves().echoTimer());
        savedMoves.remove("echo_timer");
        Chronarch older = PikoEntities.CHRONARCH.get().create(helper.getLevel());
        older.load(saved);
        helper.assertTrue(older.moves().echoTimer() == EchoTrails.EVERY, "sans la cle, il repart a 400 : " + older.moves().echoTimer());
        helper.succeed();
    }

    /**
     * Un joueur est deplace en ligne droite vers l'est, de 0,2 bloc par tick, pendant 120 ticks : son trajet garde ses 100 dernieres positions,
     * dans l'ordre. L'echo apparait a sa position d'il y a 100 ticks (la plus ancienne gardee) et y attend 20 ticks ; 20 + 50 ticks plus tard,
     * il est a la 50e position gardee (a 0,1 pres), tourne vers l'est. Puis le Chronarque meurt : l'echo disparait, les trajets sont oublies.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_path", timeoutTicks = 260)
    public static void echoReplaysRecordedPath(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer walker = fight.fighter("echo_chemin", ChronarchTestKit.axis(fight.center).add(-12, AIR, 6));
        Chronarch chronarch = fight.open();
        EchoTrails trails = chronarch.echoes();
        List<Vec3> seen = new ArrayList<>();
        List<Vec3> path = new ArrayList<>();
        ChronoEcho[] echo = new ChronoEcho[1];
        long[] born = {0};
        fight.each(230, () -> {
            long now = fight.level.getGameTime();
            if (echo[0] == null) {
                // le Chronarque vient de garder la position du joueur ; on le deplace pour le tick suivant
                seen.add(walker.position());
                Vec3 next = walker.position().add(STEP, 0, 0);
                walker.teleportTo(next.x, next.y, next.z);
                if (seen.size() < 120) {
                    return;
                }
                List<Vec3> trail = trails.trail(walker.getUUID());
                helper.assertTrue(trail.size() == EchoTrails.TRACK, "100 positions gardees, pas " + trail.size());
                helper.assertTrue(samePoints(trail, seen.subList(seen.size() - EchoTrails.TRACK, seen.size())), "les 100 dernieres, dans l'ordre");
                trails.release(fight.level);
                List<ChronoEcho> echoes = fight.echoes();
                helper.assertTrue(echoes.size() == 1, "un joueur : un echo, pas " + echoes.size());
                echo[0] = echoes.get(0);
                helper.assertTrue(walker.getUUID().equals(echo[0].source()), "l'echo rejoue son trajet : " + echo[0].source());
                helper.assertTrue(chronarch.owns(echo[0].getUUID()), "l'echo est a lui");
                helper.assertTrue(samePoints(echo[0].path(), trail), "il rejoue les 100 positions gardees");
                Vec3 then = seen.get(seen.size() - EchoTrails.TRACK);
                helper.assertTrue(echo[0].position().distanceTo(then) < 1e-6, "il apparait a sa position d'il y a 100 ticks " + then + " : "
                        + echo[0].position());
                path.addAll(trail);
                born[0] = now;
                return;
            }
            long age = now - born[0];
            if (age <= EchoTrails.DELAY) {
                helper.assertTrue(echo[0].position().distanceTo(path.get(0)) < 1e-6, "il attend 20 ticks au premier point (tick " + age + ") : "
                        + echo[0].position());
            } else if (age == EchoTrails.DELAY + 50) {
                Vec3 fiftieth = path.get(49);
                helper.assertTrue(echo[0].position().distanceTo(fiftieth) <= 0.1, "20 + 50 ticks plus tard, a la 50e position gardee " + fiftieth
                        + " : " + echo[0].position());
                helper.assertTrue(Math.abs(Mth.wrapDegrees(echo[0].getYRot() + 90)) < 1, "tourne vers l'est, ou il va : " + echo[0].getYRot());
                helper.assertTrue(walker.getHealth() == 1000, "loin devant lui, le joueur n'est pas touche : " + walker.getHealth());
                helper.assertTrue(chronarch.hurt(sources(helper).genericKill(), Float.MAX_VALUE) && chronarch.isDeadOrDying(), "/kill : il meurt");
                helper.assertTrue(echo[0].isRemoved() && fight.echoes().isEmpty(), "mort, son echo a disparu");
                helper.assertTrue(trails.trail(walker.getUUID()).isEmpty(), "mort, les trajets sont oublies");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * Un joueur reste 50 ticks au meme point, puis s'en va vers l'est ; un second arrive sur ce point au 60e tick : trop tard pour un trajet de
     * 100 ticks, il n'a pas d'echo. L'echo du premier y apparait : pendant ses 20 ticks d'attente, il ne touche personne ; puis il rejoue les
     * ticks ou le premier y restait, sur le second : 6 degats et Lenteur II pendant 60 ticks. Une seule fois : le second reste au contact
     * une quarantaine de ticks, son invulnerabilite remise a zero a chaque tick, sans rien de plus. Le premier, loin, n'a rien.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_touch", timeoutTicks = 240)
    public static void echoTouchesOnce(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Vec3 spot = ChronarchTestKit.axis(fight.center).add(-8, AIR, -6);
        TestPlayer source = fight.fighter("echo_source", spot);
        Chronarch chronarch = fight.open();
        EchoTrails trails = chronarch.echoes();
        int still = 50;
        int[] ticks = {0};
        TestPlayer[] standing = new TestPlayer[1];
        ChronoEcho[] echo = new ChronoEcho[1];
        long[] born = {0};
        float[] health = {0};
        fight.each(200, () -> {
            long now = fight.level.getGameTime();
            if (echo[0] == null) {
                ticks[0]++;
                if (ticks[0] > still) {
                    source.teleportTo(source.getX() + 0.25, source.getY(), source.getZ());
                }
                if (ticks[0] == 60) {
                    standing[0] = fight.fighter("echo_cible", spot);
                }
                if (ticks[0] < 110) {
                    return;
                }
                List<Vec3> trail = trails.trail(source.getUUID());
                helper.assertTrue(trail.size() == EchoTrails.TRACK, "100 positions gardees, pas " + trail.size());
                helper.assertTrue(trail.get(0).distanceTo(spot) < 1e-6 && trail.get(30).distanceTo(spot) < 1e-6,
                        "le trajet commence par les ticks ou il restait sur place : " + trail.get(0) + ", " + trail.get(30));
                helper.assertTrue(trails.trail(standing[0].getUUID()).size() < EchoTrails.TRACK,
                        "arrive depuis moins de 100 ticks, pas de trajet entier : " + trails.trail(standing[0].getUUID()).size());
                trails.release(fight.level);
                List<ChronoEcho> echoes = fight.echoes();
                helper.assertTrue(echoes.size() == 1 && source.getUUID().equals(echoes.get(0).source()), "un echo, celui du premier : " + echoSources(echoes));
                echo[0] = echoes.get(0);
                health[0] = standing[0].getHealth();
                born[0] = now;
                return;
            }
            TestPlayer target = standing[0];
            long age = now - born[0];
            if (age <= EchoTrails.DELAY) {
                helper.assertTrue(target.getHealth() == health[0] && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "pendant ses 20 ticks d'attente, l'echo ne touche pas (tick " + age + ") : " + target.getHealth());
            } else if (age == EchoTrails.DELAY + 1) {
                helper.assertTrue(target.getHealth() == health[0] - EchoTrails.DAMAGE, "touche : 6 degats, il a " + target.getHealth() + " PV");
                MobEffectInstance slow = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                helper.assertTrue(slow != null && slow.getAmplifier() == EchoTrails.SLOW_LEVEL && slow.getDuration() == EchoTrails.SLOW_TICKS,
                        "Lenteur II pendant 60 ticks : " + slow);
                // on lui retire : un second contact la lui rendrait
                target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                health[0] = target.getHealth();
            } else {
                helper.assertTrue(target.getHealth() == health[0] && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "une seule fois pour cet echo (tick " + age + ") : " + target.getHealth() + " PV");
            }
            if (age > EchoTrails.DELAY && age <= EchoTrails.DELAY + 40) {
                helper.assertTrue(!echo[0].isRemoved() && echo[0].getBoundingBox().intersects(target.getBoundingBox()),
                        "l'echo est toujours sur lui (tick " + age + ") : " + echo[0].position());
            }
            // son invulnerabilite ne cache pas un second coup
            target.invulnerableTime = 0;
            if (age == EchoTrails.DELAY + 60) {
                helper.assertTrue(source.getHealth() == 1000, "le premier, loin, n'est pas touche : " + source.getHealth());
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * Six joueurs immobiles, a 3, 6, 9, 12, 15 et 18 blocs du centre, en seconde phase : au bout du minuteur, 4 echos, ceux des 4 plus proches
     * du Chronarque (a 3, 6, 9 et 12 blocs), chacun sur son joueur ; le minuteur repart a 400, et pas d'autre echo ensuite. Puis il se repose :
     * les echos disparaissent et les trajets sont oublies.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_four", timeoutTicks = 200)
    public static void atMostFourEchoes(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        List<TestPlayer> players = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            players.add(fight.fighter("echo_" + (i + 1), hour(2 * i), 3 * (i + 1), AIR));
        }
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        long[] mark = {0};
        long[] out = {-1};
        fight.guard(() -> {
            chronarch.setPhase(Chronarch.Phase.SECOND);
            moves.setEchoTimer(EchoTrails.TRACK + 10);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(160, () -> {
            long now = fight.level.getGameTime();
            List<ChronoEcho> echoes = fight.echoes();
            if (out[0] < 0) {
                if (echoes.isEmpty()) {
                    fight.before(mark[0] + EchoTrails.TRACK + 15, "au bout du minuteur, les echos sortent");
                    return;
                }
                out[0] = now;
                helper.assertTrue(echoes.size() == EchoTrails.MAX_ECHOES, "six joueurs : 4 echos, pas " + echoes.size());
                Set<UUID> expected = players.subList(0, EchoTrails.MAX_ECHOES).stream().map(Entity::getUUID).collect(Collectors.toSet());
                List<TestPlayer> byDistance = new ArrayList<>(players);
                byDistance.sort(Comparator.comparingDouble(player -> player.distanceToSqr(chronarch)));
                helper.assertTrue(byDistance.subList(0, EchoTrails.MAX_ECHOES).stream().map(Entity::getUUID).collect(Collectors.toSet()).equals(expected),
                        "les 4 plus proches du Chronarque sont ceux a 3, 6, 9 et 12 blocs");
                helper.assertTrue(echoSources(echoes).equals(expected), "les echos des 4 plus proches");
                for (ChronoEcho echo : echoes) {
                    TestPlayer player = players.stream().filter(candidate -> candidate.getUUID().equals(echo.source())).findFirst().orElseThrow();
                    helper.assertTrue(chronarch.owns(echo.getUUID()), "chaque echo est a lui");
                    helper.assertTrue(echo.position().distanceTo(player.position()) < 1e-6, "immobile, son echo apparait sur lui : " + echo.position());
                }
                helper.assertTrue(moves.echoTimer() >= EchoTrails.EVERY - 1 && moves.echoTimer() <= EchoTrails.EVERY,
                        "le minuteur repart a 400 : " + moves.echoTimer());
                return;
            }
            if (now - out[0] < 5) {
                helper.assertTrue(echoes.size() == EchoTrails.MAX_ECHOES, "pas d'autre echo : " + echoes.size());
                return;
            }
            chronarch.startRest();
            helper.assertTrue(chronarch.isResting(), "au repos");
            helper.assertTrue(echoes.stream().allMatch(Entity::isRemoved) && fight.echoes().isEmpty(), "au repos, les echos disparaissent");
            helper.assertTrue(players.stream().allMatch(player -> chronarch.echoes().trail(player.getUUID()).isEmpty()), "au repos, les trajets sont oublies");
            fight.cleanUp();
            helper.succeed();
        });
    }

    /**
     * En premiere phase, ni le minuteur des echos, du des le depart, ni un joueur au trajet entier ne donnent d'echo en 800 ticks : le minuteur
     * attend. Passe en seconde phase, l'echo sort au tick suivant.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_phase", timeoutTicks = 900)
    public static void echoesOnlyFromSecondPhase(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("echo_premiere", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        long[] mark = {0};
        fight.guard(() -> {
            moves.setEchoTimer(1);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(860, () -> {
            long since = fight.level.getGameTime() - mark[0];
            if (since < 800) {
                helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST && fight.echoes().isEmpty(), "en premiere phase, aucun echo (tick " + since + ")");
                helper.assertTrue(moves.echoTimer() == 1, "le minuteur des echos attend la seconde phase : " + moves.echoTimer());
                return;
            }
            if (since == 800) {
                helper.assertTrue(chronarch.echoes().trail(player.getUUID()).size() == EchoTrails.TRACK, "son trajet est entier");
                chronarch.setPhase(Chronarch.Phase.SECOND);
                return;
            }
            List<ChronoEcho> echoes = fight.echoes();
            if (echoes.isEmpty()) {
                fight.before(mark[0] + 803, "en seconde phase, l'echo sort");
                return;
            }
            helper.assertTrue(echoes.size() == 1 && player.getUUID().equals(echoes.get(0).source()), "son echo : " + echoSources(echoes));
            fight.cleanUp();
            helper.succeed();
        });
    }

    /**
     * Un createur et un spectateur sur le Cadran n'ont pas de trajet garde ; deux joueurs en survie, si, et les echos sont les leurs. Puis l'un
     * passe en createur et l'autre s'en va : au tick suivant, ils n'ont plus de trajet ; et l'echo de celui qui est passe en createur ne le
     * touche pas.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_creative", timeoutTicks = 200)
    public static void noEchoForCreative(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer survivor = fight.fighter("echo_survie", hour(3), 10, AIR);
        TestPlayer leaver = fight.fighter("echo_parti", hour(0), 10, AIR);
        TestPlayer creative = fight.fighter("echo_createur", hour(6), 10, AIR);
        TestPlayer spectator = fight.fighter("echo_spectateur", hour(9), 10, AIR);
        fight.guard(() -> {
            creative.setGameMode(GameType.CREATIVE);
            spectator.setGameMode(GameType.SPECTATOR);
        });
        Chronarch chronarch = fight.open();
        EchoTrails trails = chronarch.echoes();
        long[] mark = {0};
        long[] born = {-1};
        fight.guard(() -> mark[0] = fight.level.getGameTime());
        fight.each(160, () -> {
            long now = fight.level.getGameTime();
            if (born[0] < 0) {
                helper.assertTrue(trails.trail(creative.getUUID()).isEmpty() && trails.trail(spectator.getUUID()).isEmpty(),
                        "ni le createur ni le spectateur n'ont de trajet");
                if (trails.trail(survivor.getUUID()).size() < EchoTrails.TRACK) {
                    fight.before(mark[0] + EchoTrails.TRACK + 5, "le trajet du joueur en survie est entier");
                    return;
                }
                helper.assertTrue(trails.trail(leaver.getUUID()).size() == EchoTrails.TRACK, "l'autre joueur en survie aussi");
                helper.assertFalse(chronarch.targets().contains(creative) || chronarch.targets().contains(spectator), "ils ne sont pas vises");
                trails.release(fight.level);
                Set<UUID> sources = echoSources(fight.echoes());
                helper.assertTrue(sources.equals(Set.of(survivor.getUUID(), leaver.getUUID())), "deux echos, ceux des joueurs en survie : " + sources);
                survivor.setGameMode(GameType.CREATIVE);
                leaver.leave();
                born[0] = now;
                return;
            }
            long age = now - born[0];
            if (age == 1) {
                helper.assertTrue(trails.trail(survivor.getUUID()).isEmpty(), "passe en createur, il perd son trajet au tick suivant");
                helper.assertTrue(trails.trail(leaver.getUUID()).isEmpty(), "parti, il perd le sien");
            } else if (age == EchoTrails.DELAY + 5) {
                helper.assertTrue(survivor.getHealth() == 1000 && !survivor.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "en createur, son echo ne le touche pas : " + survivor.getHealth());
                helper.assertTrue(trails.trail(survivor.getUUID()).isEmpty() && trails.trail(creative.getUUID()).isEmpty()
                        && trails.trail(spectator.getUUID()).isEmpty(), "toujours aucun trajet");
                fight.cleanUp();
                helper.succeed();
            }
        });
    }

    /**
     * En seconde phase, un joueur au trajet entier et le minuteur des echos du : epuise, aucun echo, et le minuteur attend ; l'epuisement fini,
     * l'echo sort. Un rembobinage commence : l'echo disparait (ses attaques s'arretent) et les trajets restent ; pendant la canalisation, le
     * minuteur du ne donne rien.
     */
    @GameTest(template = "empty", batch = "chronarch_echo_quiet", timeoutTicks = 220)
    public static void noEchoWhileChannelingOrExhausted(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("echo_calme", hour(3), 10, AIR);
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        EchoTrails trails = chronarch.echoes();
        int exhausted = 30;
        long[] mark = {0};
        int[] part = {0};
        fight.guard(() -> {
            chronarch.setPhase(Chronarch.Phase.SECOND);
            moves.setEchoTimer(QUIET);
            mark[0] = fight.level.getGameTime();
        });
        fight.each(190, () -> {
            long now = fight.level.getGameTime();
            if (part[0] == 0) {
                if (trails.trail(player.getUUID()).size() < EchoTrails.TRACK) {
                    fight.before(mark[0] + EchoTrails.TRACK + 5, "le trajet est entier");
                    return;
                }
                chronarch.exhaust(exhausted);
                moves.setEchoTimer(1);
                mark[0] = now;
                part[0] = 1;
            } else if (part[0] == 1) {
                if (chronarch.isExhausted()) {
                    helper.assertTrue(fight.echoes().isEmpty() && moves.echoTimer() == 1, "epuise : aucun echo, le minuteur attend (tick " + (now - mark[0]) + ")");
                    return;
                }
                List<ChronoEcho> echoes = fight.echoes();
                if (echoes.isEmpty()) {
                    fight.before(mark[0] + exhausted + 3, "l'epuisement fini, l'echo sort");
                    return;
                }
                helper.assertTrue(now - mark[0] >= exhausted, "l'echo sort apres l'epuisement : au tick " + (now - mark[0]));
                chronarch.rewind().start(fight.level);
                helper.assertTrue(chronarch.rewind().channeling(), "il canalise");
                helper.assertTrue(echoes.get(0).isRemoved() && fight.echoes().isEmpty(), "le rembobinage commence : l'echo disparait");
                helper.assertTrue(trails.trail(player.getUUID()).size() == EchoTrails.TRACK, "les trajets restent");
                moves.setEchoTimer(1);
                mark[0] = now;
                part[0] = 2;
            } else {
                helper.assertTrue(chronarch.rewind().channeling() && fight.echoes().isEmpty(), "pendant la canalisation, aucun echo (tick " + (now - mark[0]) + ")");
                if (now - mark[0] >= 30) {
                    helper.assertTrue(moves.echoTimer() == 1, "le minuteur attend la fin de la canalisation : " + moves.echoTimer());
                    fight.cleanUp();
                    helper.succeed();
                }
            }
        });
    }
}
