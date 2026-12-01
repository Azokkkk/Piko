package fr.piko.test;

import static fr.piko.test.BossTestKit.cleanUpAtTimeout;
import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.StarDevourerTestKit.SOUTH_EAST;
import static fr.piko.test.StarDevourerTestKit.axis;
import static fr.piko.test.StarDevourerTestKit.build;
import static fr.piko.test.StarDevourerTestKit.center;
import static fr.piko.test.StarDevourerTestKit.cleanUp;
import static fr.piko.test.StarDevourerTestKit.fighter;
import static fr.piko.test.StarDevourerTestKit.well;

import fr.piko.Piko;
import fr.piko.network.StarPullPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.HorizonStoneBlock;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.devourer.DevourerMemories;
import fr.piko.stellaria.boss.devourer.DevourerPull;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.WellErosion;
import fr.piko.stellaria.boss.devourer.WellSummon;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le champ du Devoreur d'etoiles : l'attraction (sa force, le plafond cote client, les durees de traversee simulees), l'horizon et le bord
 * ronge (le rayon sur lu sur l'horloge de combat, l'anneau qui craque puis est ronge, les limites des zones lues sur la colonne du joueur, le
 * retour a l'intact au repos et a la mort, la relecture apres un chargement), et les joueurs qui ne se battent pas. Le Puits est pose tres
 * haut au-dessus du test ; chaque test qui le pose a son propre {@code batch} et le retire, meme s'il echoue. Les joueurs de test n'ont pas
 * de client : les coups d'attraction envoyes sont lus par l'ecouteur {@link DevourerPull#onPull}, et les frappes par
 * {@link StarDevourer#onStrike}.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DevourerFieldGameTests {
    private static final double EPSILON = 1e-9;
    /** La friction au sol de Minecraft : un bloc ordinaire (0,6) fois la traine (0,91). */
    private static final double GROUND_FRICTION = 0.6 * 0.91;
    /** L'elan d'un joueur au sol, par tick : en marchant (sa vitesse, 0,1), en sprintant (0,13). */
    private static final double WALK = 0.1;
    private static final double SPRINT = 0.13;

    /** Une frappe recue par un joueur : son heure de jeu, sa sorte et le degat du coup (avant l'armure). */
    private record Hit(ServerPlayer player, long tick, StarDevourer.Strike kind, float amount) {}

    /** Un coup d'attraction envoye a un joueur : son heure de jeu, l'horloge du Devoreur et le vecteur. */
    private record Pull(ServerPlayer player, long tick, int clock, Vec3 delta) {}

    /** Ou en est un joueur simule : le tick ou il arrive a 3,5 blocs du centre (-1 s'il n'y arrive pas), et sa distance au dernier tick. */
    private record Crossing(int ticks, double distance) {}

    private static void close(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < EPSILON, what + " : " + expected + " attendu, pas " + actual);
    }

    private static List<Hit> of(List<Hit> hits, ServerPlayer player) {
        return hits.stream().filter(hit -> hit.player() == player).toList();
    }

    /** L'etat de la pierre d'horizon en ({@code dx}, {@code dy}, {@code dz}) du centre, ou -1 si ce n'en est pas une. */
    private static int erode(ServerLevel level, BlockPos center, int dx, int dy, int dz) {
        BlockState state = level.getBlockState(center.offset(dx, dy, dz));
        return state.is(PikoBlocks.HORIZON_STONE.get()) ? state.getValue(HorizonStoneBlock.ERODE) : -1;
    }

    /** Toutes les pierres de l'anneau {@code ring} (le dessus, et l'epaisseur jusqu'a l'anneau 17) sont dans l'etat {@code erode}. */
    private static void assertRing(GameTestHelper helper, BlockPos center, int ring, int erode, String what) {
        ServerLevel level = helper.getLevel();
        for (int dx = -WellLayout.RADIUS; dx <= WellLayout.RADIUS; dx++) {
            for (int dz = -WellLayout.RADIUS; dz <= WellLayout.RADIUS; dz++) {
                if (WellLayout.ring(dx, dz) != ring) {
                    continue;
                }
                int top = erode(level, center, dx, 0, dz);
                helper.assertTrue(top == erode, what + " : la pierre (" + dx + ", " + dz + ") de l'anneau " + ring + " est a " + top + ", pas " + erode);
                if (ring <= 17) {
                    int under = erode(level, center, dx, -1, dz);
                    helper.assertTrue(under == erode, what + " : l'epaisseur (" + dx + ", " + dz + ") de l'anneau " + ring + " est a " + under + ", pas " + erode);
                }
            }
        }
    }

    /** Les anneaux de {@code from} a {@code to} sont dans l'etat {@code erode}. */
    private static void assertRings(GameTestHelper helper, BlockPos center, int from, int to, int erode, String what) {
        for (int ring = from; ring <= to; ring++) {
            assertRing(helper, center, ring, erode, what);
        }
    }

    /** Remet a la main tout l'anneau {@code ring} dans l'etat {@code erode}. */
    private static void setRing(ServerLevel level, BlockPos center, int ring, int erode) {
        for (int dx = -WellLayout.RADIUS; dx <= WellLayout.RADIUS; dx++) {
            for (int dz = -WellLayout.RADIUS; dz <= WellLayout.RADIUS; dz++) {
                if (WellLayout.ring(dx, dz) != ring) {
                    continue;
                }
                for (int dy = -1; dy <= 0; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(PikoBlocks.HORIZON_STONE.get())) {
                        level.setBlock(pos, state.setValue(HorizonStoneBlock.ERODE, erode), 2);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ l'attraction

    /**
     * La force de l'attraction : 0,045 a 12 blocs et au-dela, jusqu'a 0,0675 a 3,5 blocs et en deca ; x 1,4 en derniere phase, x 2 avec un
     * mangeur (x 2,8 les deux), x 0,5 avec l'ancre, x 0,25 en l'air ; sous l'ecrasement, 0,475 a la place de la base, de la phase et du
     * mangeur (0,2375 avec l'ancre). Le coup d'un tick est horizontal, vers le milieu du bloc central, nul a moins d'un bloc.
     */
    @GameTest(template = "empty", batch = "devourer_pull_table")
    public static void pullStrengthTable(GameTestHelper helper) {
        helper.assertTrue(DevourerPull.BASE == 0.045 && DevourerPull.NEAR == 3.5 && DevourerPull.FAR == 12.0 && DevourerPull.NEAR_FACTOR == 1.5
                && DevourerPull.STOP == 1.0, "base 0,045, de 12 a 3,5 blocs jusqu'a x 1,5, nulle a moins d'un bloc");
        helper.assertTrue(DevourerPull.AIR_FACTOR == 0.25 && DevourerPull.LAST_FACTOR == 1.4 && DevourerPull.EATER_FACTOR == 2
                && DevourerPull.ANCHOR_FACTOR == 0.5 && DevourerPull.SINGULARITY == 0.475 && DevourerPull.REFUGE == 2.5,
                "x 0,25 en l'air, x 1,4 en derniere phase, x 2 avec un mangeur, x 0,5 avec l'ancre, 0,475 sous l'ecrasement, refuge a 2,5 blocs");
        close(helper, DevourerPull.strength(12, false, false, false, false, false), DevourerPull.BASE, "a 12 blocs");
        close(helper, DevourerPull.strength(3.5, false, false, false, false, false), 1.5 * DevourerPull.BASE, "a 3,5 blocs");
        close(helper, DevourerPull.strength(20, false, false, false, false, false), DevourerPull.BASE, "a 20 blocs");
        close(helper, DevourerPull.strength(7.75, false, false, false, false, false), 1.25 * DevourerPull.BASE, "a mi-chemin, 7,75 blocs");
        close(helper, DevourerPull.strength(1.5, false, false, false, false, false), 1.5 * DevourerPull.BASE, "sous 3,5 blocs, elle ne monte plus");

        double base = DevourerPull.strength(10, false, false, false, false, false);
        close(helper, DevourerPull.strength(10, true, false, false, false, false), 1.4 * base, "derniere phase");
        close(helper, DevourerPull.strength(10, false, true, false, false, false), 2 * base, "un mangeur");
        close(helper, DevourerPull.strength(10, true, true, false, false, false), 2.8 * base, "derniere phase et mangeur");
        close(helper, DevourerPull.strength(10, false, false, true, false, false), 0.5 * base, "l'ancre");
        close(helper, DevourerPull.strength(10, false, false, false, true, false), 0.25 * base, "en l'air");
        close(helper, DevourerPull.strength(10, true, true, true, true, false), 2.8 * 0.5 * 0.25 * base, "tout a la fois");

        close(helper, DevourerPull.strength(10, false, false, false, false, true), 0.475, "ecrasement");
        close(helper, DevourerPull.strength(10, true, true, false, false, true), 0.475, "ecrasement en derniere phase, avec un mangeur");
        close(helper, DevourerPull.strength(18, false, false, false, false, true), 0.475, "ecrasement au bord");
        close(helper, DevourerPull.strength(10, false, false, true, false, true), 0.2375, "ecrasement avec l'ancre");
        close(helper, DevourerPull.strength(10, true, true, true, false, true), 0.2375, "ecrasement avec l'ancre, en derniere phase");
        close(helper, DevourerPull.strength(10, false, false, false, true, true), 0.475 * 0.25, "ecrasement en l'air");

        BlockPos center = new BlockPos(10, 64, 10);
        helper.assertTrue(DevourerPull.delta(center, new Vec3(10.5 + 0.9, 70, 10.5), 0.475).equals(Vec3.ZERO), "nul a 0,9 bloc du centre");
        helper.assertTrue(DevourerPull.delta(center, new Vec3(10.5 + 0.6, 64, 10.5 - 0.6), 0.475).equals(Vec3.ZERO), "nul a 0,85 bloc en diagonale");
        Vec3 delta = DevourerPull.delta(center, new Vec3(10.5 + 6, 80, 10.5 + 8), 0.05);
        helper.assertTrue(delta.y == 0, "horizontal : " + delta);
        close(helper, delta.length(), 0.05, "de la force donnee");
        close(helper, delta.x, -0.6 * 0.05, "vers le milieu du bloc central, en x");
        close(helper, delta.z, -0.8 * 0.05, "vers le milieu du bloc central, en z");
        helper.succeed();
    }

    /**
     * Cote client, le plafond de la vitesse horizontale est le plus grand de 0,3, de la vitesse d'avant et du coup lui-meme : le coup de
     * l'Etoile (0,08) ne change pas, et la singularite (0,475) passe en entier.
     */
    @GameTest(template = "empty", batch = "devourer_pull_cap")
    public static void pullCapKeepsStarAndAllowsSingularity(GameTestHelper helper) {
        Vec3 star = StarPullPayload.apply(Vec3.ZERO, 0.08, 0);
        close(helper, star.x, 0.08, "le coup de l'Etoile, depuis l'arret");
        helper.assertTrue(star.y == 0 && star.z == 0, "rien d'autre : " + star);
        Vec3 fast = StarPullPayload.apply(new Vec3(0.3, 0, 0), 0.08, 0);
        close(helper, fast.horizontalDistance(), 0.3, "l'Etoile, deja a 0,3 : plafonnee comme avant");
        Vec3 crushed = StarPullPayload.apply(Vec3.ZERO, 0.475, 0);
        close(helper, crushed.x, 0.475, "la singularite, depuis l'arret : en entier");
        Vec3 pushed = StarPullPayload.apply(new Vec3(0.2, 0.42, 0), 0.475, 0);
        close(helper, pushed.x, 0.475, "la singularite sur un joueur lance : plafonnee a son coup");
        helper.assertTrue(pushed.y == 0.42, "y intact : " + pushed);
        helper.succeed();
    }

    /**
     * Un joueur au sol a 10 blocs du centre, sur le Puits : rien pendant les 60 ticks d'eveil ; ensuite, un coup par tick, horizontal, vers
     * le centre, de la force a 10 blocs (au sol, premiere phase) ; avec l'ancre en case 30, deux fois moins.
     */
    @GameTest(template = "empty7", batch = "devourer_pull_reach", timeoutTicks = 140)
    public static void pullReachesPlayersOnTheWell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = sturdy(fighterAt(helper, "devoreur_attire", axis(center).add(10, 0, 0)));
        // le serveur croit ce que le client dit de ses pieds : un joueur de test, sans client, ne se pose pas tout seul
        player.setOnGround(true);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.clock() == 0, "il s'eveille, l'horloge a zero");
            helper.assertTrue(Math.abs(WellLayout.flat(center, player.position()) - 10) < EPSILON, "a 10 blocs du centre");
            DevourerPull.onPull = (pulled, delta) -> pulls.add(new Pull(pulled, level.getGameTime(), devourer.clock(), delta));
        });
        double free = DevourerPull.strength(10, false, false, false, false, false);
        double anchored = DevourerPull.strength(10, false, false, true, false, false);
        int[] anchoredFrom = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            int clock = devourer.clock();
            // l'horloge compte les ticks passes : le premier tick hors de l'eveil est celui ou elle vaut 60
            if (clock <= StarDevourer.AWAKEN_TICKS) {
                helper.assertTrue(pulls.isEmpty(), "rien pendant l'eveil (horloge a " + clock + ") : " + pulls);
                return;
            }
            if (anchoredFrom[0] < 0 && clock >= StarDevourer.AWAKEN_TICKS + 5) {
                helper.assertTrue(pulls.size() == clock - StarDevourer.AWAKEN_TICKS, "un coup par tick : " + pulls.size() + " en "
                        + (clock - StarDevourer.AWAKEN_TICKS) + " ticks");
                for (Pull pull : pulls) {
                    helper.assertTrue(pull.player() == player && pull.clock() >= StarDevourer.AWAKEN_TICKS, "au joueur, apres l'eveil : " + pull);
                    helper.assertTrue(pull.delta().y == 0 && pull.delta().x < 0 && Math.abs(pull.delta().z) < EPSILON,
                            "horizontal, vers le centre (a l'ouest du joueur) : " + pull.delta());
                    helper.assertTrue(Math.abs(pull.delta().length() - free) < 1e-6, "de la force a 10 blocs, " + free + ", pas " + pull.delta().length());
                }
                player.getInventory().setItem(30, new ItemStack(PikoItems.ETERNITY_ANCHOR.get()));
                anchoredFrom[0] = pulls.size();
            } else if (anchoredFrom[0] >= 0 && clock >= StarDevourer.AWAKEN_TICKS + 10) {
                List<Pull> after = List.copyOf(pulls.subList(anchoredFrom[0], pulls.size()));
                cleanUp.run();
                helper.assertTrue(after.size() == 5, "un coup par tick avec l'ancre aussi : " + after.size());
                close(helper, anchored, free / 2, "l'ancre divise la force par deux");
                for (Pull pull : after) {
                    helper.assertTrue(Math.abs(pull.delta().length() - anchored) < 1e-6, "avec l'ancre en case 30, " + anchored + ", pas " + pull.delta().length());
                }
                helper.succeed();
            }
        }));
        cleanUpAtTimeout(helper, 140, cleanUp);
    }

    /**
     * Un joueur au sol sur l'axe est du Puits, qui avance droit vers l'exterieur de {@code push} par tick, simule comme Minecraft : a chaque
     * tick, le coup de l'attraction s'ajoute a sa vitesse ({@link StarPullPayload#apply}, comme son client), puis son elan, il avance, et la
     * friction au sol ralentit ce qui reste. Il part arrete, a {@code start} blocs du centre.
     */
    private static Crossing walk(double start, double push, int ticks, boolean last, boolean eater, boolean anchor, boolean crushing) {
        BlockPos center = BlockPos.ZERO;
        Vec3 pos = new Vec3(0.5 + start, 0, 0.5);
        Vec3 velocity = Vec3.ZERO;
        for (int tick = 1; tick <= ticks; tick++) {
            double strength = DevourerPull.strength(WellLayout.flat(center, pos), last, eater, anchor, false, crushing);
            Vec3 delta = DevourerPull.delta(center, pos, strength);
            velocity = StarPullPayload.apply(velocity, delta.x, delta.z).add(push, 0, 0);
            pos = pos.add(velocity);
            velocity = velocity.multiply(GROUND_FRICTION, 1, GROUND_FRICTION);
            if (WellLayout.flat(center, pos) <= DevourerPull.NEAR) {
                return new Crossing(tick, WellLayout.flat(center, pos));
            }
        }
        return new Crossing(-1, WellLayout.flat(center, pos));
    }

    /**
     * Les durees de la spec, simulees avec la friction de Minecraft et un joueur qui marche contre (0,1 par tick), du bord (18 blocs) a
     * l'horizon (3,5) : l'ecrasement le traverse en 35 a 45 ticks, 65 a 90 avec l'ancre. La base, la derniere phase avec l'ancre et la
     * derniere phase sans mangeur ne le tirent pas, meme a 3,5 blocs ou elles sont le plus fortes. La derniere phase avec un mangeur, sans
     * l'ancre, le tire s'il marche, mais il tient a 12 blocs en sprintant (0,13).
     */
    @GameTest(template = "empty", batch = "devourer_pull_crossing")
    public static void crossingTimesMatchTheSpec(GameTestHelper helper) {
        Crossing crushed = walk(18, WALK, 400, false, false, false, true);
        Crossing anchored = walk(18, WALK, 400, false, false, true, true);
        Crossing base = walk(DevourerPull.NEAR, WALK, 100, false, false, false, false);
        Crossing lastAnchored = walk(DevourerPull.NEAR, WALK, 100, true, false, true, false);
        Crossing last = walk(DevourerPull.NEAR, WALK, 100, true, false, false, false);
        Crossing eaten = walk(18, WALK, 1200, true, true, false, false);
        Crossing sprint = walk(12, SPRINT, 400, true, true, false, false);
        Piko.LOGGER.info("Traversees du Puits simulees : ecrasement {} ticks, avec l'ancre {} ; depuis 3,5 blocs en 100 ticks : base {}, "
                        + "derniere phase et ancre {}, derniere phase {} ; mangeur en marchant {} ticks ; mangeur en sprintant depuis 12 blocs : {} en 400 ticks",
                crushed.ticks(), anchored.ticks(), base.distance(), lastAnchored.distance(), last.distance(), eaten.ticks(), sprint.distance());
        helper.assertTrue(crushed.ticks() >= 35 && crushed.ticks() <= 45, "l'ecrasement traverse en 35 a 45 ticks, pas " + crushed.ticks());
        helper.assertTrue(anchored.ticks() >= 65 && anchored.ticks() <= 90, "avec l'ancre, en 65 a 90 ticks, pas " + anchored.ticks());
        for (Crossing away : List.of(base, lastAnchored, last)) {
            helper.assertTrue(away.ticks() == -1 && away.distance() > DevourerPull.NEAR + 1,
                    "la base, la derniere phase avec l'ancre et la derniere phase sans mangeur ne le tirent pas : " + base + ", " + lastAnchored + ", " + last);
        }
        helper.assertTrue(eaten.ticks() > 0, "avec un mangeur, en derniere phase, sans l'ancre, il est tire en marchant : " + eaten);
        helper.assertTrue(sprint.ticks() == -1 && sprint.distance() >= 12, "en sprintant, il tient a 12 blocs : " + sprint);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ le bord ronge et l'horizon

    /**
     * Le rayon sur perd un anneau toutes les {@code EVERY} (800) ticks de combat, de 18 a 8 ; l'anneau qui va etre ronge craque
     * {@code WARNING} (60) ticks avant. En jeu, les pierres suivent l'horloge : un tick apres {@code EVERY - WARNING - 1}, l'anneau 18
     * craque ; un tick apres {@code EVERY - 1}, il est ronge et l'anneau 17 intact.
     */
    @GameTest(template = "empty7", batch = "devourer_edge_minute", timeoutTicks = 40)
    public static void edgeErodesOneRingPerMinute(GameTestHelper helper) {
        helper.assertTrue(WellErosion.EVERY == 800 && WellErosion.WARNING == 60 && WellErosion.STRIKE_EVERY == 20,
                "un anneau par 800 ticks, annonce 60 ticks avant, une frappe par 20 ticks");
        helper.assertTrue(WellErosion.START_SAFE == WellLayout.RADIUS && WellErosion.START_SAFE == 18
                && WellErosion.MIN_SAFE == WellLayout.MIN_SAFE && WellErosion.MIN_SAFE == 8, "de 18 (le rayon du Puits) a 8 (son dernier rayon sur)");
        helper.assertTrue(WellErosion.HORIZON_SHARE == 0.40f && WellErosion.EDGE_SHARE == 0.10f, "l'horizon 40 % d'astre, le bord 10 % d'astre");
        int every = WellErosion.EVERY, crack = WellErosion.EVERY - WellErosion.WARNING;
        int[][] safe = {{0, 18}, {every - 1, 18}, {every, 17}, {10 * every, 8}, {99999, 8}};
        for (int[] pair : safe) {
            helper.assertTrue(WellErosion.safeAt(pair[0]) == pair[1], "rayon sur a " + pair[0] + " ticks : " + pair[1] + ", pas " + WellErosion.safeAt(pair[0]));
        }
        int[][] cracking = {{crack - 1, 0}, {crack, 18}, {every - 1, 18}, {every, 0}, {every + crack, 17}, {10 * every + crack, 0}};
        for (int[] pair : cracking) {
            helper.assertTrue(WellErosion.crackingAt(pair[0]) == pair[1],
                    "anneau qui craque a " + pair[0] + " ticks : " + pair[1] + ", pas " + WellErosion.crackingAt(pair[0]));
        }

        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(), devourer);
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            assertRings(helper, center, 4, 18, HorizonStoneBlock.INTACT, "au debut du combat");
            devourer.setClock(crack - 1);
        }));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.clock() == crack, "un tick a passe : " + devourer.clock());
            assertRing(helper, center, 18, HorizonStoneBlock.CRACKING, "a " + crack + " ticks, l'anneau 18 craque");
            assertRings(helper, center, 4, 17, HorizonStoneBlock.INTACT, "a " + crack + " ticks, les autres sont intacts");
            assertRings(helper, center, 0, WellLayout.HORIZON_RADIUS, HorizonStoneBlock.ERODED, "l'horizon reste ronge");
            devourer.setClock(every - 1);
        }));
        helper.runAfterDelay(4, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.clock() == every, "un tick a passe : " + devourer.clock());
            assertRing(helper, center, 18, HorizonStoneBlock.ERODED, "a " + every + " ticks, l'anneau 18 est ronge");
            assertRings(helper, center, 4, 17, HorizonStoneBlock.INTACT, "a " + every + " ticks, l'anneau 17 et les autres sont intacts");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Les limites du bord, au rayon sur 17, lues sur la colonne du joueur (le bloc sous ses pieds, qu'il y ait un bloc ou non) : a 17,4 du
     * milieu du bloc central sur l'axe (colonne 17), rien ; a 17,6 (colonne 18), 10 % d'astre dans les 20 ticks ; en diagonale, a 17,6 mais dans
     * la colonne (12, 12), d'anneau 17, rien ; debout sur une pierre a 20 blocs, en vol 10 blocs au-dessus a 19 blocs, ou au coin exterieur
     * de l'anneau 18 (18,4), frappe. Ce qu'on voit ronge est ce qui frappe.
     */
    @GameTest(template = "empty7", batch = "devourer_edge_limits", timeoutTicks = 60)
    public static void edgeLimits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        // posee avant l'invocation : pendant le combat, l'arene est gardee
        level.setBlock(center.offset(20, 0, 0), Blocks.STONE.defaultBlockState(), 3);
        forceChunks(level, center, 2, true);
        Vec3 axis = axis(center);
        double diagonal = 17.6 / Math.sqrt(2);
        TestPlayer safeAxis = sturdy(fighterAt(helper, "bord_17_4", axis.add(17.4, 0, 0)));
        TestPlayer edgeAxis = sturdy(fighterAt(helper, "bord_17_6", axis.add(0, 0, -17.6)));
        TestPlayer safeDiagonal = sturdy(fighterAt(helper, "bord_diagonale", axis.add(diagonal, 0, diagonal)));
        TestPlayer onStone = sturdy(fighterAt(helper, "bord_pierre", axis.add(20, 0, 0)));
        TestPlayer flying = sturdy(fighterAt(helper, "bord_vol", axis.add(0, 10, 19)));
        TestPlayer corner = sturdy(fighterAt(helper, "bord_coin", axis.add(-18.4, 0, 0)));
        List<TestPlayer> spared = List.of(safeAxis, safeDiagonal);
        List<TestPlayer> struck = List.of(edgeAxis, onStone, flying, corner);
        List<TestPlayer> players = List.of(safeAxis, edgeAxis, safeDiagonal, onStone, flying, corner);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        long[] start = {0};
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(WellErosion.ringAt(center, safeAxis.position()) == 17 && Math.abs(WellLayout.flat(center, safeAxis.position()) - 17.4) < EPSILON,
                    "a 17,4 sur l'axe : colonne d'anneau 17");
            helper.assertTrue(WellErosion.ringAt(center, edgeAxis.position()) == 18 && Math.abs(WellLayout.flat(center, edgeAxis.position()) - 17.6) < EPSILON,
                    "a 17,6 sur l'axe : colonne d'anneau 18");
            helper.assertTrue(WellErosion.ringAt(center, safeDiagonal.position()) == 17 && Math.abs(WellLayout.flat(center, safeDiagonal.position()) - 17.6) < EPSILON
                            && safeDiagonal.getBlockX() - center.getX() == 12 && safeDiagonal.getBlockZ() - center.getZ() == 12,
                    "a 17,6 en diagonale : la colonne (12, 12), d'anneau 17");
            helper.assertTrue(WellErosion.ringAt(center, onStone.position()) == 20 && level.getBlockState(onStone.blockPosition().below()).is(Blocks.STONE),
                    "debout sur la pierre, colonne d'anneau 20");
            helper.assertTrue(WellErosion.ringAt(center, flying.position()) == 19 && flying.getY() == center.getY() + 11, "en vol, 10 blocs au-dessus, anneau 19");
            helper.assertTrue(WellErosion.ringAt(center, corner.position()) == 18 && Math.abs(WellLayout.flat(center, corner.position()) - 18.4) < EPSILON,
                    "au coin exterieur de l'anneau 18");
            devourer.setClock(WellErosion.EVERY);
            start[0] = level.getGameTime();
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
        });
        helper.runAfterDelay(25, () -> {
            int[] under = {erode(level, center, 17, 0, 0), erode(level, center, 12, 0, 12), erode(level, center, 0, 0, -18), erode(level, center, -18, 0, 0)};
            cleanUp.run();
            helper.assertTrue(under[0] == HorizonStoneBlock.INTACT && under[1] == HorizonStoneBlock.INTACT,
                    "sous les joueurs epargnes, la pierre est intacte : " + under[0] + ", " + under[1]);
            helper.assertTrue(under[2] == HorizonStoneBlock.ERODED && under[3] == HorizonStoneBlock.ERODED,
                    "sous les joueurs frappes de l'anneau 18, elle est rongee : " + under[2] + ", " + under[3]);
            for (TestPlayer player : spared) {
                helper.assertTrue(of(hits, player).isEmpty(), player.getGameProfile().getName() + " n'est pas frappe : " + of(hits, player));
            }
            for (TestPlayer player : struck) {
                String name = player.getGameProfile().getName();
                List<Hit> mine = of(hits, player);
                helper.assertTrue(!mine.isEmpty() && mine.get(0).tick() - start[0] <= 20, name + " est frappe dans les 20 ticks : " + mine);
                for (Hit hit : mine) {
                    helper.assertTrue(hit.kind() == StarDevourer.Strike.EDGE, name + " prend le bord, pas " + hit.kind());
                    helper.assertTrue(Math.abs(hit.amount() - 0.10f * player.getMaxHealth()) < 0.01f, name + " prend 10 % d'astre, pas " + hit.amount());
                }
            }
            helper.succeed();
        });
    }

    /**
     * Les limites de l'horizon (colonnes d'anneau 3 ou moins, au-dessus du disque) : a 3,4 du centre sur l'axe (colonne 3), 40 % d'astre, puis
     * encore 20 ticks plus tard ; a 3,6 (colonne 4), rien ; 20 blocs au-dessus du disque, a 2 blocs, 40 % d'astre aussi.
     */
    @GameTest(template = "empty7", batch = "devourer_horizon_limits", timeoutTicks = 60)
    public static void horizonLimits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        Vec3 axis = axis(center);
        TestPlayer onDisk = sturdy(fighterAt(helper, "horizon_3_4", axis.add(3.4, 0, 0)));
        TestPlayer outside = sturdy(fighterAt(helper, "horizon_3_6", axis.add(0, 0, -3.6)));
        TestPlayer above = sturdy(fighterAt(helper, "horizon_haut", axis.add(0, 20, 2)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(onDisk, outside, above), devourer);
        List<Hit> hits = new ArrayList<>();
        long[] start = {0};
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(WellErosion.ringAt(center, onDisk.position()) == 3 && WellErosion.inHorizon(center, onDisk.position()),
                    "a 3,4 : colonne d'anneau 3, dans l'horizon");
            helper.assertTrue(WellErosion.ringAt(center, outside.position()) == 4 && !WellErosion.inHorizon(center, outside.position()),
                    "a 3,6 : colonne d'anneau 4, hors de l'horizon");
            helper.assertTrue(WellErosion.ringAt(center, above.position()) == 2 && WellErosion.inHorizon(center, above.position()),
                    "20 blocs au-dessus, a 2 blocs : dans l'horizon");
            helper.assertFalse(WellErosion.inHorizon(center, new Vec3(center.getX() + 0.5, center.getY(), center.getZ() + 0.5)),
                    "pas sous le dessus du disque");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            start[0] = level.getGameTime();
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
        });
        helper.runAfterDelay(25, () -> {
            cleanUp.run();
            List<Hit> disk = of(hits, onDisk).stream().filter(hit -> hit.kind() == StarDevourer.Strike.HORIZON).toList();
            helper.assertTrue(disk.size() == 2, "a 3,4, deux frappes en 25 ticks : " + disk);
            helper.assertTrue(disk.get(0).tick() - start[0] <= 2, "la premiere des l'entree dans la zone : " + (disk.get(0).tick() - start[0]) + " ticks");
            helper.assertTrue(disk.get(1).tick() - disk.get(0).tick() == WellErosion.STRIKE_EVERY, "puis 20 ticks plus tard : " + disk);
            helper.assertTrue(of(hits, outside).isEmpty(), "a 3,6, rien : " + of(hits, outside));
            List<Hit> high = of(hits, above);
            helper.assertTrue(!high.isEmpty() && high.stream().allMatch(hit -> hit.kind() == StarDevourer.Strike.HORIZON),
                    "20 blocs au-dessus, l'horizon frappe : " + high);
            for (Hit hit : List.of(disk.get(0), disk.get(1), high.get(0))) {
                helper.assertTrue(Math.abs(hit.amount() - 0.40f * hit.player().getMaxHealth()) < 0.01f, "40 % d'astre, pas " + hit.amount());
            }
            helper.succeed();
        });
    }

    /**
     * A 4 x EVERY ticks (3 200), les anneaux 15 a 18 sont ronges ; le repos remet tout intact (sauf l'horizon) et l'horloge a zero. Reveille, ronge de
     * nouveau, puis tue : tout redevient intact.
     */
    @GameTest(template = "empty7", batch = "devourer_edge_restore", timeoutTicks = 40)
    public static void erosionRestoredOnRestAndDeath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(), devourer);
        int eroded = 4 * WellErosion.EVERY;
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> devourer.setClock(eroded)));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            assertRings(helper, center, 15, 18, HorizonStoneBlock.ERODED, "a " + eroded + " ticks, les anneaux 15 a 18 sont ronges");
            assertRings(helper, center, 4, 14, HorizonStoneBlock.INTACT, "a " + eroded + " ticks, l'anneau 14 et en deca sont intacts");
            devourer.startRest();
            helper.assertTrue(devourer.isResting() && devourer.clock() == 0, "au repos, l'horloge a zero : " + devourer.clock());
            assertRings(helper, center, 4, 18, HorizonStoneBlock.INTACT, "le repos remet tout intact");
            assertRings(helper, center, 0, WellLayout.HORIZON_RADIUS, HorizonStoneBlock.ERODED, "sauf l'horizon");
            // un coup d'un vrai joueur le reveille
            helper.assertTrue(devourer.hurt(hit(helper, near(helper, devourer, "devoreur_reveil", 4)), 1), "le coup porte");
            helper.assertFalse(devourer.isResting(), "le coup le reveille");
            devourer.setClock(eroded);
        }));
        helper.runAfterDelay(4, () -> orCleanUp(cleanUp, () -> {
            assertRings(helper, center, 15, 18, HorizonStoneBlock.ERODED, "reveille, les anneaux 15 a 18 sont de nouveau ronges");
            devourer.kill();
            helper.assertTrue(devourer.isDeadOrDying(), "il meurt");
            assertRings(helper, center, 4, 18, HorizonStoneBlock.INTACT, "la mort remet tout intact");
            assertRings(helper, center, 0, WellLayout.HORIZON_RADIUS, HorizonStoneBlock.ERODED, "sauf l'horizon");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Sauve a 3 x EVERY + 10 ticks (2 410), recharge dans un Devoreur neuf : l'horloge est la meme, le rayon sur vaut 15 ; un anneau 17
     * remis a la main a l'etat intact est ronge des le premier tick (les anneaux sont reecrits apres un chargement, pas seulement quand le
     * rayon sur change).
     */
    @GameTest(template = "empty7", batch = "devourer_edge_reload", timeoutTicks = 40)
    public static void erosionSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        StarDevourer fresh = PikoEntities.STAR_DEVOURER.get().create(level);
        Runnable cleanUp = cleanUp(helper, center, List.of(), devourer, fresh);
        int saved = 3 * WellErosion.EVERY + 10;
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> devourer.setClock(saved - 1)));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.clock() == saved, "a " + saved + " ticks : " + devourer.clock());
            assertRings(helper, center, 16, 18, HorizonStoneBlock.ERODED, "a " + saved + " ticks, les anneaux 16 a 18 sont ronges");
            CompoundTag tag = devourer.saveWithoutId(new CompoundTag());
            devourer.discard();
            // l'etat d'un troncon sauve avant le dernier changement, par exemple
            setRing(level, center, 17, HorizonStoneBlock.INTACT);
            assertRing(helper, center, 17, HorizonStoneBlock.INTACT, "l'anneau 17 remis a la main");
            fresh.load(tag);
            fresh.setUUID(UUID.randomUUID());
            helper.assertTrue(fresh.clock() == saved, "l'horloge relue : " + fresh.clock());
            helper.assertTrue(WellErosion.safeAt(fresh.clock()) == 15, "le rayon sur vaut 15, pas " + WellErosion.safeAt(fresh.clock()));
            helper.assertTrue(fresh.center().equals(center), "le meme Puits : " + fresh.center());
            helper.assertTrue(level.addFreshEntity(fresh), "le Devoreur recharge entre dans le niveau");
        }));
        helper.runAfterDelay(4, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(fresh.clock() == saved + 1, "il a tique une fois : " + fresh.clock());
            assertRings(helper, center, 16, 18, HorizonStoneBlock.ERODED, "au premier tick, l'anneau 17 est de nouveau ronge, avec 16 et 18");
            assertRings(helper, center, 4, 15, HorizonStoneBlock.INTACT, "l'anneau 15, sur, est intact");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un joueur en creatif a 2 blocs (dans l'horizon) et un spectateur a 20 blocs (au-dela du bord) ne recoivent ni coup d'attraction ni
     * frappe, la ou un temoin en survie, a 2 blocs, recoit les deux. Un joueur qui passe en creatif entre deux rafraichissements des cibles
     * (il est encore dans la liste) ne recoit plus rien des le tick suivant : chaque coup reverifie qu'il se bat.
     */
    @GameTest(template = "empty7", batch = "devourer_field_spares", timeoutTicks = 80)
    public static void fieldSparesCreativeAndSpectators(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        Vec3 axis = axis(center);
        TestPlayer creative = sturdy(fighterAt(helper, "champ_creatif", axis.add(2, 0, 0)));
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer spectator = sturdy(fighterAt(helper, "champ_spectateur", axis.add(20, 0, 0)));
        spectator.setGameMode(GameType.SPECTATOR);
        TestPlayer witness = sturdy(fighterAt(helper, "champ_temoin", axis.add(-2, 0, 0)));
        TestPlayer convert = sturdy(fighterAt(helper, "champ_converti", axis.add(0, 0, -20)));
        List<TestPlayer> players = List.of(creative, spectator, witness, convert);
        players.forEach(player -> player.setOnGround(true));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(WellErosion.inHorizon(center, creative.position()) && WellErosion.inHorizon(center, witness.position()),
                    "le creatif et le temoin sont dans l'horizon");
            helper.assertTrue(WellErosion.beyond(center, spectator.position(), WellErosion.START_SAFE)
                    && WellErosion.beyond(center, convert.position(), WellErosion.START_SAFE), "le spectateur et le converti sont au-dela du bord");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind, player.lastHurt));
            DevourerPull.onPull = (player, delta) -> pulls.add(new Pull(player, level.getGameTime(), devourer.clock(), delta));
        });
        long[] switched = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long now = level.getGameTime();
            boolean struck = hits.stream().anyMatch(hit -> hit.player() == convert) && pulls.stream().anyMatch(pull -> pull.player() == convert);
            // la liste des cibles se rafraichit quand le compte de ticks du Devoreur est un multiple de 20 : on change de mode juste apres
            if (switched[0] < 0 && struck && devourer.targets().contains(convert) && devourer.tickCount % StarDevourer.TARGET_EVERY <= 5) {
                convert.setGameMode(GameType.CREATIVE);
                switched[0] = now;
            } else if (switched[0] >= 0 && now >= switched[0] + 5) {
                boolean stillListed = devourer.targets().contains(convert);
                List<Hit> convertHits = hits.stream().filter(hit -> hit.player() == convert && hit.tick() > switched[0]).toList();
                List<Pull> convertPulls = pulls.stream().filter(pull -> pull.player() == convert && pull.tick() > switched[0]).toList();
                cleanUp.run();
                helper.assertTrue(stillListed, "le converti est encore dans la liste des cibles : seule la reverification l'epargne");
                helper.assertTrue(convertHits.isEmpty() && convertPulls.isEmpty(), "passe en creatif, il ne recoit plus rien : " + convertHits + ", " + convertPulls);
                for (TestPlayer spared : List.of(creative, spectator)) {
                    String name = spared.getGameProfile().getName();
                    helper.assertTrue(of(hits, spared).isEmpty(), name + " n'est pas frappe : " + of(hits, spared));
                    helper.assertTrue(pulls.stream().noneMatch(pull -> pull.player() == spared), name + " n'est pas tire");
                }
                helper.assertTrue(of(hits, witness).stream().anyMatch(hit -> hit.kind() == StarDevourer.Strike.HORIZON), "le temoin est frappe : " + of(hits, witness));
                helper.assertTrue(pulls.stream().anyMatch(pull -> pull.player() == witness), "le temoin est tire");
                helper.succeed();
            }
        }));
        cleanUpAtTimeout(helper, 80, cleanUp);
    }

    /** Le joueur teleporte de {@link #teleportedPlayerIsLeftAlone} : a 200 blocs le long de x, loin hors de l'arene (48 blocs). */
    private static final double TELEPORT = 200;

    /**
     * Un joueur teleporte a 200 blocs juste apres un rafraichissement des cibles (il reste dans la liste jusqu'au suivant) ne recoit plus
     * rien des le tick suivant : ni coup d'attraction, ni frappe du bord (a 200 blocs, sa colonne est bien au-dela du rayon sur), et une
     * devoration ou un souvenir (la plongee, qui vise une cible) qui commence alors ne le choisit pas. Revenu dans l'arene, la devoration le
     * vise de nouveau. Les fautes sont toutes dites ensemble.
     */
    @GameTest(template = "empty7", batch = "devourer_field_teleport", timeoutTicks = 100)
    public static void teleportedPlayerIsLeftAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "champ_teleporte", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(!WellErosion.beyond(center, player.position(), WellErosion.START_SAFE)
                    && !WellErosion.inHorizon(center, player.position()), "le joueur part d'une colonne sure : ni bord ni horizon");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (struck, kind) -> hits.add(new Hit(struck, level.getGameTime(), kind, struck.lastHurt));
            DevourerPull.onPull = (pulled, delta) -> pulls.add(new Pull(pulled, level.getGameTime(), devourer.clock(), delta));
        });
        Vec3 column = player.position();
        long[] away = {-1};
        UUID[] devoured = {null}, dived = {null};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long now = level.getGameTime();
            if (away[0] < 0) {
                // tire au moins une fois (il est bien une cible), puis teleporte juste apres un rafraichissement des cibles
                if (pulls.stream().anyMatch(pull -> pull.player() == player) && devourer.targets().contains(player)
                        && devourer.tickCount % StarDevourer.TARGET_EVERY <= 5) {
                    player.moveTo(column.add(TELEPORT, 0, 0));
                    away[0] = now;
                }
                return;
            }
            if (now == away[0] + 1) {
                // une devoration et un souvenir qui commencent dans la fenetre, alors qu'il est encore dans la liste
                devourer.moves().devour();
                devoured[0] = devourer.moves().devourTarget();
                devourer.memories().start(DevourerMemories.Memory.DIVE);
                dived[0] = devourer.memories().diveTarget();
                return;
            }
            if (now < away[0] + 4) {
                return;
            }
            boolean stillListed = devourer.targets().contains(player);
            List<Hit> awayHits = hits.stream().filter(hit -> hit.player() == player && hit.tick() > away[0]).toList();
            List<Pull> awayPulls = pulls.stream().filter(pull -> pull.player() == player && pull.tick() > away[0]).toList();
            // revenu dans l'arene, il est de nouveau choisi (s'il n'est pas deja vise)
            player.moveTo(column);
            devourer.moves().devour();
            UUID back = devourer.moves().devourTarget();
            cleanUp.run();
            helper.assertTrue(stillListed, "encore dans la liste des cibles : seule l'arene l'epargne");
            List<String> faults = new ArrayList<>();
            if (!awayHits.isEmpty()) {
                faults.add("frappe hors de l'arene : " + awayHits);
            }
            if (!awayPulls.isEmpty()) {
                faults.add("tire hors de l'arene : " + awayPulls.size() + " coups");
            }
            if (player.getUUID().equals(devoured[0])) {
                faults.add("la devoration le choisit hors de l'arene");
            }
            if (player.getUUID().equals(dived[0])) {
                faults.add("la plongee le choisit hors de l'arene");
            }
            helper.assertTrue(faults.isEmpty(), String.join(" ; ", faults));
            helper.assertTrue(player.getUUID().equals(back), "revenu dans l'arene, la devoration le vise : " + back);
            helper.succeed();
        }));
        cleanUpAtTimeout(helper, 100, cleanUp);
    }
}
