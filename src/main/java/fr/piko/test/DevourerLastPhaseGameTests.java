package fr.piko.test;

import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sources;
import static fr.piko.test.StarDevourerTestKit.NORTH_WEST;
import static fr.piko.test.StarDevourerTestKit.SOUTH_EAST;
import static fr.piko.test.StarDevourerTestKit.cleanUp;
import static fr.piko.test.StarDevourerTestKit.deadline;
import static fr.piko.test.StarDevourerTestKit.fighter;
import static fr.piko.test.StarDevourerTestKit.well;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.AnchorPylonBlock;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.devourer.DevourerLastPhase;
import fr.piko.stellaria.boss.devourer.DevourerMemories.Memory;
import fr.piko.stellaria.boss.devourer.DevourerMoves;
import fr.piko.stellaria.boss.devourer.DevourerPull;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.VoidEater;
import fr.piko.stellaria.boss.devourer.WellSummon;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La derniere phase du Devoreur d'etoiles : les mangeurs du vide (toutes les 300 ticks, completes a {@code clamp(joueurs, 1, 4)}, qui
 * s'accrochent au dos de leur proie et doublent son attraction), la singularite (toutes les 500 ticks : un pylone s'allume, le ciel
 * s'assombrit, puis l'attraction ecrase tout sauf pres du pylone allume, puis l'epuisement), et la sauvegarde. Chaque test pose le Puits dans
 * son propre {@code batch} et le retire, meme s'il echoue ou s'il expire. Ses joueurs se tiennent sur des colonnes d'anneau 10, loin de
 * l'horizon et du bord, sauf mention ; ils sont soignes a chaque tick.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DevourerLastPhaseGameTests {
    private static final double EPSILON = 1e-9;
    /** Les deux autres colonnes d'anneau 10 : au nord-est (7, -7) et au sud-ouest (-7, 7). */
    private static final Vec3 NORTH_EAST = new Vec3(7, 0, -7);
    private static final Vec3 SOUTH_WEST = new Vec3(-7, 0, 7);

    /** Un coup d'attraction recu : le joueur, l'heure de jeu, sa force, sa distance au centre et s'il etait en l'air. */
    private record Pull(ServerPlayer player, long tick, double strength, double distance, boolean airborne) {}

    /** Une frappe recue : le joueur, l'heure de jeu, sa sorte. */
    private record Hit(ServerPlayer player, long tick, StarDevourer.Strike kind) {}

    /** Une vague de mangeurs : son heure de jeu et le nombre de mangeurs ajoutes. */
    private record Wave(long tick, int added) {}

    /** Un geste annonce aux clients : son heure de jeu et l'evenement. */
    private record Gesture(long tick, byte event) {}

    /** Le Devoreur du Puits, eveille, en derniere phase des son premier tick (30 % de ses PV). */
    private static StarDevourer summonLast(ServerLevel level, BlockPos center) {
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        devourer.setClock(StarDevourer.AWAKEN_TICKS);
        devourer.setHealth(devourer.getMaxHealth() * 0.3f);
        return devourer;
    }

    /** Chaque coup d'attraction envoye va dans {@code pulls}. */
    private static void listenPulls(ServerLevel level, BlockPos center, List<Pull> pulls) {
        DevourerPull.onPull = (player, delta) -> pulls.add(new Pull(player, level.getGameTime(), Math.hypot(delta.x, delta.z),
                WellLayout.flat(center, player.position()), !player.onGround() || player.getAbilities().flying));
    }

    /** Chaque frappe qui porte va dans {@code hits}. */
    private static void listenHits(ServerLevel level, List<Hit> hits) {
        StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, level.getGameTime(), kind));
    }

    /** Chaque geste du Devoreur va dans {@code gestures}. */
    private static void listenGestures(ServerLevel level, StarDevourer devourer, List<Gesture> gestures) {
        devourer.onGesture(event -> gestures.add(new Gesture(level.getGameTime(), event)));
    }

    private static List<Long> ticksOf(List<Gesture> gestures, byte event) {
        return gestures.stream().filter(gesture -> gesture.event() == event).map(Gesture::tick).toList();
    }

    private static List<Pull> pullsOf(List<Pull> pulls, ServerPlayer player) {
        return pulls.stream().filter(pull -> pull.player() == player).toList();
    }

    /** La force de derniere phase attendue pour ce coup : sans ancre ni ecrasement, avec ou sans mangeur. */
    private static double expected(Pull pull, boolean eater) {
        return DevourerPull.strength(pull.distance(), true, eater, false, pull.airborne(), false);
    }

    private static void close(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < EPSILON, what + " : " + expected + " attendu, pas " + actual);
    }

    /** Les mangeurs vivants autour du Puits. */
    private static List<VoidEater> eaters(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(VoidEater.class, new AABB(center).inflate(StarDevourer.ARENA_RANGE), Entity::isAlive);
    }

    /** Les aiguilles fantomes autour du Puits. */
    private static List<DialHand> ghostHands(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(DialHand.class, new AABB(center).inflate(WellLayout.RADIUS + 4), DialHand::isGhost);
    }

    /** Pose le mangeur contre le joueur : sa boite touche celle du joueur, sur le cote. */
    private static void against(VoidEater eater, ServerPlayer player, double side) {
        eater.moveTo(player.getX() + side, player.getY() + 0.5, player.getZ());
    }

    /** Le mangeur est au dos de sa proie : sa position moins son regard x 0,4, un bloc plus haut. */
    private static void assertOnBack(GameTestHelper helper, VoidEater eater, ServerPlayer player) {
        Vec3 back = player.position().subtract(player.getLookAngle().scale(0.4)).add(0, 1, 0);
        helper.assertTrue(eater.position().distanceTo(back) < 1e-6, "le mangeur est au dos du joueur, en " + back + ", pas en " + eater.position());
    }

    /** L'epee en main, puis 30 ticks du serveur (doTick) : il lit les attributs de l'objet et recharge sa force d'attaque. */
    private static void armWith(TestPlayer player, ItemStack sword) {
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        for (int i = 0; i < 30; i++) {
            player.doTick();
        }
        player.setOnGround(true);
    }

    /** Le nombre de blocs de pylone allumes dans le Puits. */
    private static int litBlocks(ServerLevel level, BlockPos center) {
        int lit = 0;
        for (BlockPos corner : WellLayout.pylons(center)) {
            for (BlockPos pos : WellLayout.pylonBlocks(corner)) {
                BlockState state = level.getBlockState(pos);
                if (state.is(PikoBlocks.ANCHOR_PYLON.get()) && state.getValue(AnchorPylonBlock.LIT)) {
                    lit++;
                }
            }
        }
        return lit;
    }

    /** Les 16 blocs du pylone {@code index} sont allumes. */
    private static boolean pylonLit(ServerLevel level, BlockPos center, int index) {
        for (BlockPos pos : WellLayout.pylonBlocks(WellLayout.pylons(center).get(index))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(PikoBlocks.ANCHOR_PYLON.get()) || !state.getValue(AnchorPylonBlock.LIT)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Le point a {@code distance} blocs de l'emprise du pylone {@code index}, droit vers l'exterieur du Puits depuis le milieu de l'emprise,
     * decale de {@code side} (au plus 1) le long du pylone, au niveau ou l'on se tient.
     */
    private static Vec3 outside(BlockPos center, int index, double distance, double side) {
        BlockPos corner = WellLayout.pylons(center).get(index);
        int[][] outward = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        double reach = 1 + distance;
        double x = corner.getX() + 1 + outward[index][0] * reach + Math.abs(outward[index][1]) * side;
        double z = corner.getZ() + 1 + outward[index][1] * reach + Math.abs(outward[index][0]) * side;
        return new Vec3(x, center.getY() + 1, z);
    }

    /** Un husk sans armure ni IA, a 10 000 PV, que rien ne repousse : la cible d'un coup qui eclate (Nova). */
    private static Mob husk(ServerLevel level, Vec3 at) {
        Mob mob = EntityType.HUSK.create(level);
        mob.setNoAi(true);
        mob.moveTo(at.x, at.y, at.z);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10_000);
        mob.setHealth(10_000);
        level.addFreshEntity(mob);
        return mob;
    }

    // ------------------------------------------------------------------------------------------------ les mangeurs

    /**
     * La premiere vague se compte apres le rafraichissement des cibles : 1, 2 et 5 joueurs donnent 1, 2 et 4 mangeurs, chacun sur une proie
     * differente, a tour de role dans l'ordre des UUID. {@code EATER_EVERY} ticks plus tard, tous vivants, la vague du minuteur n'en ajoute
     * aucun ; un mangeur tue, la vague suivante en ajoute un. Les autres attaques sont tenues a l'ecart : seul le rythme des vagues compte.
     */
    @GameTest(template = "empty7", batch = "devourer_last_waves", timeoutTicks = 800)
    public static void eatersMatchPlayers(GameTestHelper helper) {
        helper.assertTrue(DevourerLastPhase.EATER_EVERY == 300 && VoidEater.HEALTH == 30 && DevourerLastPhase.MAX_EATERS == 4,
                "toutes les 300 ticks, 30 PV, au plus 4");
        helper.assertTrue(DevourerLastPhase.eaterCount(0) == 1 && DevourerLastPhase.eaterCount(1) == 1 && DevourerLastPhase.eaterCount(2) == 2
                && DevourerLastPhase.eaterCount(4) == 4 && DevourerLastPhase.eaterCount(8) == DevourerLastPhase.MAX_EATERS, "clamp(joueurs, 1, 4)");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        List<TestPlayer> players = new ArrayList<>();
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Wave> waves = new ArrayList<>();
        long[] first = {-1};
        orCleanUp(cleanUp, () -> {
            devourer.holdAttacks(StarDevourer.Attack.SINGULARITY, StarDevourer.Attack.DEVOUR, StarDevourer.Attack.MEMORY);
            DevourerLastPhase.onWave = added -> waves.add(new Wave(level.getGameTime(), added));
            players.add(fighter(helper, center, "vague_un", SOUTH_EAST));
            devourer.lastPhase().spawnEaters();
            helper.assertTrue(eaters(level, center).size() == 1, "un joueur, un mangeur : " + eaters(level, center).size());
            devourer.lastPhase().clear(level);
            helper.assertTrue(eaters(level, center).isEmpty(), "clear retire les mangeurs");
            players.add(fighter(helper, center, "vague_deux", NORTH_WEST));
            devourer.lastPhase().spawnEaters();
            helper.assertTrue(eaters(level, center).size() == 2, "deux joueurs, deux mangeurs : " + eaters(level, center).size());
            devourer.lastPhase().clear(level);
            players.add(fighter(helper, center, "vague_trois", NORTH_EAST));
            players.add(fighter(helper, center, "vague_quatre", SOUTH_WEST));
            players.add(fighter(helper, center, "vague_cinq", new Vec3(10, 0, 0)));
            devourer.lastPhase().spawnEaters();
            List<VoidEater> four = eaters(level, center);
            helper.assertTrue(four.size() == DevourerLastPhase.MAX_EATERS, "cinq joueurs, quatre mangeurs : " + four.size());
            Set<UUID> preys = Set.copyOf(four.stream().map(VoidEater::prey).toList());
            Set<UUID> firstFour = Set.copyOf(players.stream().map(Entity::getUUID).sorted(Comparator.naturalOrder()).limit(4).toList());
            helper.assertTrue(preys.equals(firstFour), "les quatre premiers joueurs dans l'ordre des UUID, un chacun : " + preys);
            helper.assertTrue(waves.stream().map(Wave::added).toList().equals(List.of(1, 2, 4)), "les trois vagues : " + waves);
            first[0] = level.getGameTime();
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            if (waves.size() < 4) {
                return;
            }
            Wave timed = waves.get(3);
            helper.assertTrue(timed.tick() - first[0] == DevourerLastPhase.EATER_EVERY && timed.added() == 0,
                    "EATER_EVERY ticks plus tard, tous vivants, la vague n'en ajoute aucun : " + timed + " apres " + first[0]);
            List<VoidEater> alive = eaters(level, center);
            helper.assertTrue(alive.size() == DevourerLastPhase.MAX_EATERS, "quatre mangeurs vivants : " + alive.size());
            VoidEater victim = alive.get(0);
            helper.assertTrue(victim.hurt(hit(helper, players.get(0)), 100) && victim.isDeadOrDying(), "un joueur du combat le tue");
            devourer.lastPhase().spawnEaters();
            helper.assertTrue(waves.size() == 5 && waves.get(4).added() == 1, "la vague suivante en ajoute un : " + waves);
            helper.assertTrue(eaters(level, center).size() == DevourerLastPhase.MAX_EATERS, "de nouveau quatre : " + eaters(level, center).size());
            cleanUp.run();
            helper.succeed();
        }));
        deadline(helper, cleanUp, 760, () -> "la vague du minuteur attendue avant le tick 760 : " + waves);
    }

    /**
     * Un mangeur pose contre le joueur ne s'accroche pas pendant son eveil (10 ticks), puis s'accroche dans les 15 ticks apres son apparition,
     * a son dos, et le suit quand il est teleporte de 5 blocs. Accroche, l'attraction de ce joueur double ; un coup d'epee en abyssium le
     * tue, et l'attraction revient a la normale. Sa position part aux clients a chaque tick.
     */
    @GameTest(template = "empty7", batch = "devourer_last_latch", timeoutTicks = 200)
    public static void eaterLatchesAndDoublesPull(GameTestHelper helper) {
        helper.assertTrue(VoidEater.WAKE_TICKS == 10 && VoidEater.SPEED == 0.3, "10 ticks d'eveil, 0,3 bloc par tick");
        helper.assertTrue(PikoEntities.VOID_EATER.get().updateInterval() == 1,
                "sa position part aux clients a chaque tick, comme l'aiguille et l'echo : il suit le dos de sa proie ; pas toutes les "
                        + PikoEntities.VOID_EATER.get().updateInterval());
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "mangeur_accroche", SOUTH_EAST);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            armWith(player, ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM));
            listenPulls(level, center, pulls);
        });
        VoidEater[] eater = {null};
        long[] spawned = {-1}, latched = {-1}, moved = {-1}, killed = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long now = level.getGameTime();
            if (eater[0] == null) {
                if (helper.getTick() < 2) {
                    return;
                }
                helper.assertTrue(devourer.phase() == StarDevourer.Phase.LAST && devourer.targets().contains(player), "derniere phase, joueur vise");
                eater[0] = VoidEater.spawn(level, devourer, player);
                helper.assertTrue(eater[0] != null && player.getUUID().equals(eater[0].prey()), "le mangeur nait, le joueur pour proie");
                against(eater[0], player, 0.6);
                spawned[0] = now;
                return;
            }
            VoidEater bound = eater[0];
            long age = now - spawned[0];
            if (latched[0] < 0) {
                if (age <= VoidEater.WAKE_TICKS) {
                    helper.assertFalse(bound.latched() || devourer.lastPhase().latched(player.getUUID()), "pas d'accroche pendant l'eveil, " + age + " ticks apres");
                    return;
                }
                if (!bound.latched()) {
                    helper.assertTrue(age < 15, "accroche attendue dans les 15 ticks apres l'apparition");
                    return;
                }
                helper.assertTrue(devourer.lastPhase().latched(player.getUUID()), "le Devoreur le sait tenu");
                assertOnBack(helper, bound, player);
                latched[0] = now;
                return;
            }
            if (moved[0] < 0) {
                if (now >= latched[0] + 3) {
                    player.moveTo(player.position().add(-5, 0, 0));
                    moved[0] = now;
                }
                return;
            }
            if (killed[0] < 0) {
                if (now == moved[0] + 1) {
                    assertOnBack(helper, bound, player);
                }
                if (now < moved[0] + 3) {
                    return;
                }
                player.attack(bound);
                helper.assertTrue(bound.isDeadOrDying(), "un coup d'epee en abyssium le tue : " + bound.getHealth() + " PV");
                helper.assertFalse(devourer.lastPhase().latched(player.getUUID()), "plus personne ne le tient");
                killed[0] = now;
                return;
            }
            if (now < killed[0] + 5) {
                return;
            }
            cleanUp.run();
            List<Pull> mine = pullsOf(pulls, player);
            for (Pull pull : mine) {
                boolean held = pull.tick() > latched[0] && pull.tick() <= killed[0];
                close(helper, pull.strength(), expected(pull, held), (held ? "accroche, double" : "libre, normale") + " au tick " + pull.tick());
            }
            helper.assertTrue(mine.stream().anyMatch(pull -> pull.tick() > latched[0] && pull.tick() <= killed[0]), "des coups pendant l'accroche");
            helper.assertTrue(mine.stream().anyMatch(pull -> pull.tick() > killed[0]), "des coups apres sa mort");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 150, () -> "le mangeur aurait du s'accrocher et mourir avant le tick 150");
    }

    /** Deux mangeurs accroches au meme joueur ne doublent son attraction qu'une fois. */
    @GameTest(template = "empty7", batch = "devourer_last_double", timeoutTicks = 120)
    public static void twoEatersDoubleOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "mangeur_deux_fois", SOUTH_EAST);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> listenPulls(level, center, pulls));
        List<VoidEater> pair = new ArrayList<>();
        long[] spawned = {-1}, latched = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long now = level.getGameTime();
            if (pair.isEmpty()) {
                if (helper.getTick() >= 2) {
                    for (double side : new double[] {0.6, -0.6}) {
                        VoidEater eater = VoidEater.spawn(level, devourer, player);
                        helper.assertTrue(eater != null, "le mangeur nait");
                        against(eater, player, side);
                        pair.add(eater);
                    }
                    spawned[0] = now;
                }
                return;
            }
            if (latched[0] < 0) {
                if (pair.stream().allMatch(VoidEater::latched)) {
                    latched[0] = now;
                } else {
                    helper.assertTrue(now - spawned[0] < 15, "les deux accroches dans les 15 ticks");
                }
                return;
            }
            if (now < latched[0] + 10) {
                return;
            }
            cleanUp.run();
            List<Pull> held = pullsOf(pulls, player).stream().filter(pull -> pull.tick() > latched[0]).toList();
            helper.assertTrue(held.size() >= 10, "dix coups pendant la double accroche : " + held.size());
            for (Pull pull : held) {
                close(helper, pull.strength(), expected(pull, true), "x 2, pas x 4, au tick " + pull.tick());
                close(helper, expected(pull, true), 2 * expected(pull, false), "le mangeur double");
            }
            helper.succeed();
        }));
        deadline(helper, cleanUp, 100, () -> "les deux mangeurs auraient du s'accrocher avant le tick 100");
    }

    /**
     * Le joueur que tient un mangeur se deconnecte : le mangeur se decroche, sans erreur, et chasse l'autre joueur jusqu'a s'y accrocher. Sans
     * plus aucun joueur, il revient flotter pres de la gueule, a 6 blocs ou moins du Devoreur.
     */
    @GameTest(template = "empty7", batch = "devourer_last_prey_leaves", timeoutTicks = 400)
    public static void eaterSurvivesPreyLeaving(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer leaving = fighter(helper, center, "proie_partie", SOUTH_EAST);
        TestPlayer other = fighter(helper, center, "proie_suivante", NORTH_WEST);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, List.of(leaving, other), devourer);
        VoidEater[] eater = {null};
        long[] firstLeft = {-1}, secondLeft = {-1};
        int[] home = {0};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            leaving.setHealth(leaving.getMaxHealth());
            other.setHealth(other.getMaxHealth());
            long now = level.getGameTime();
            if (eater[0] == null) {
                if (helper.getTick() >= 2) {
                    eater[0] = VoidEater.spawn(level, devourer, leaving);
                    helper.assertTrue(eater[0] != null, "le mangeur nait");
                    against(eater[0], leaving, 0.6);
                }
                return;
            }
            VoidEater bound = eater[0];
            helper.assertTrue(bound.isAlive(), "le mangeur survit");
            if (firstLeft[0] < 0) {
                if (bound.latched()) {
                    leaving.leave();
                    firstLeft[0] = now;
                }
                return;
            }
            if (now == firstLeft[0] + 1) {
                helper.assertFalse(bound.latched(), "il se decroche");
                helper.assertTrue(other.getUUID().equals(bound.prey()), "et chasse l'autre joueur : " + bound.prey());
                return;
            }
            if (secondLeft[0] < 0) {
                if (bound.latched()) {
                    helper.assertTrue(other.getUUID().equals(bound.prey()), "accroche a l'autre joueur");
                    assertOnBack(helper, bound, other);
                    other.leave();
                    secondLeft[0] = now;
                }
                return;
            }
            if (now == secondLeft[0] + 1) {
                helper.assertTrue(!bound.latched() && bound.prey() == null, "plus de proie");
                return;
            }
            home[0] = bound.distanceTo(devourer) <= 6 ? home[0] + 1 : 0;
            if (home[0] < 20) {
                return;
            }
            cleanUp.run();
            helper.succeed();
        }));
        deadline(helper, cleanUp, 380, () -> "le mangeur aurait du revenir flotter pres de la gueule avant le tick 380 : "
                + (eater[0] == null ? "pas de mangeur" : eater[0].position() + ", a " + eater[0].distanceTo(devourer) + " blocs du Devoreur"));
    }

    /** La proie teleportee : a 200 blocs le long de x, loin hors de l'arene (48 blocs). */
    private static final double TELEPORT = 200;

    /**
     * Un mangeur accroche, puis sa proie teleportee a 200 blocs, juste apres un rafraichissement des cibles (elle reste dans la liste
     * jusqu'au suivant) : au tick d'apres, le mangeur s'est decroche, sans la suivre ni la chasser, et elle ne recoit plus aucun coup
     * d'attraction. Deux fois : en derniere phase, puis pendant l'ecrasement de la singularite (le joueur revenu, un nouveau mangeur
     * accroche).
     */
    @GameTest(template = "empty7", batch = "devourer_last_teleport", timeoutTicks = 400)
    public static void eaterLetsTeleportedPreyGo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "proie_teleportee", SOUTH_EAST);
        StarDevourer devourer = summonLast(level, center);
        List<VoidEater> spawned = new ArrayList<>();
        Runnable kit = cleanUp(helper, center, List.of(player), devourer);
        // un mangeur parti avec sa proie serait hors de la zone que parcourt le nettoyage commun
        Runnable cleanUp = () -> {
            kit.run();
            spawned.forEach(Entity::discard);
        };
        List<Pull> pulls = new ArrayList<>();
        orCleanUp(cleanUp, () -> listenPulls(level, center, pulls));
        Vec3 column = player.position();
        boolean[] crushing = {false};
        long[] born = {-1}, latched = {-1}, away = {-1};
        Vec3[] before = {null};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long now = level.getGameTime();
            String round = crushing[0] ? "pendant l'ecrasement" : "en derniere phase";
            if (born[0] < 0) {
                // le mangeur ne tient qu'une proie de la liste des cibles
                if (helper.getTick() < 2 || !devourer.targets().contains(player)) {
                    return;
                }
                VoidEater eater = VoidEater.spawn(level, devourer, player);
                helper.assertTrue(eater != null, "le mangeur nait");
                against(eater, player, 0.6);
                spawned.add(eater);
                born[0] = now;
                return;
            }
            VoidEater eater = spawned.get(spawned.size() - 1);
            if (latched[0] < 0) {
                if (eater.latched()) {
                    latched[0] = now;
                } else {
                    helper.assertTrue(now - born[0] < 15, "accroche attendue dans les 15 ticks, " + round);
                }
                return;
            }
            if (away[0] < 0) {
                // au second tour, pendant l'ecrasement ; juste apres un rafraichissement des cibles : le joueur reste 14 ticks de plus dans la liste
                boolean ready = !crushing[0] || devourer.lastPhase().crushing() && devourer.crushes(player);
                if (!ready || devourer.tickCount % StarDevourer.TARGET_EVERY > 5) {
                    return;
                }
                helper.assertTrue(eater.latched() && devourer.eaterOn(player), "accroche avant le saut, " + round);
                before[0] = eater.position();
                player.moveTo(column.add(TELEPORT, 0, 0));
                away[0] = now;
                return;
            }
            if (now == away[0] + 1) {
                helper.assertTrue(devourer.targets().contains(player), "encore dans la liste des cibles : seule l'arene, revue a chaque tick, l'epargne");
                helper.assertFalse(eater.latched() || devourer.eaterOn(player), "le mangeur se decroche, " + round);
                helper.assertTrue(eater.prey() == null, "il ne la chasse plus, personne d'autre n'est dans l'arene : " + eater.prey());
                double moved = eater.position().distanceTo(before[0]);
                helper.assertTrue(moved <= VoidEater.SPEED + 1e-6, "il ne la suit pas : " + moved + " blocs en un tick, " + round);
                return;
            }
            if (now < away[0] + 3) {
                return;
            }
            List<Pull> far = pullsOf(pulls, player).stream().filter(pull -> pull.tick() > away[0]).toList();
            helper.assertTrue(far.isEmpty(), "hors de l'arene, aucun coup d'attraction " + round + " : " + far);
            if (!crushing[0]) {
                // le second tour : le joueur revient sur sa colonne, la singularite part, et un nouveau mangeur le prend
                player.moveTo(column);
                eater.discard();
                devourer.lastPhase().startSingularity();
                crushing[0] = true;
                born[0] = -1;
                latched[0] = -1;
                away[0] = -1;
                return;
            }
            cleanUp.run();
            helper.succeed();
        }));
        deadline(helper, cleanUp, 380, () -> "les deux sauts auraient du finir avant le tick 380 (ecrasement : " + crushing[0] + ")");
    }

    /** Aucun mangeur ni aucune singularite en 1 200 ticks de seconde phase. */
    @GameTest(template = "empty7", batch = "devourer_last_only_last", timeoutTicks = 1300)
    public static void eatersOnlyInLastPhase(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "mangeur_seconde", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Wave> waves = new ArrayList<>();
        List<Gesture> gestures = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            devourer.setHealth(devourer.getMaxHealth() * 0.5f);
            DevourerLastPhase.onWave = added -> waves.add(new Wave(level.getGameTime(), added));
            listenGestures(level, devourer, gestures);
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            if (helper.getTick() < 1) {
                return;
            }
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.SECOND, "seconde phase : " + devourer.phase());
            helper.assertTrue(eaters(level, center).isEmpty() && waves.isEmpty(), "aucun mangeur en seconde phase au tick " + helper.getTick());
            helper.assertTrue(!devourer.lastPhase().busy() && devourer.lastPhase().litPylon() == -1 && litBlocks(level, center) == 0,
                    "aucune singularite en seconde phase au tick " + helper.getTick());
            helper.assertTrue(ticksOf(gestures, StarDevourer.EVENT_SINGULARITY).isEmpty(), "aucun geste de singularite");
            if (helper.getTick() < 1200) {
                return;
            }
            cleanUp.run();
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1280, () -> "1 200 ticks de seconde phase attendus avant le tick 1280");
    }

    /**
     * Le mangeur ne prend de degats que d'un joueur que son Devoreur vise : le coup d'un creatif, d'un faux joueur ou d'un zombie ne lui fait
     * rien ; l'eclat Nova d'un joueur du combat le touche, et son coup le tue.
     */
    @GameTest(template = "empty7", batch = "devourer_last_eater_hurt", timeoutTicks = 200)
    public static void eaterHurtOnlyByFighters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer fighter = fighter(helper, center, "mangeur_combattant", SOUTH_EAST);
        TestPlayer creative = fighter(helper, center, "mangeur_createur", NORTH_WEST);
        StarDevourer devourer = summonLast(level, center);
        Mob[] husk = {null};
        Runnable fieldCleanUp = cleanUp(helper, center, List.of(fighter, creative), devourer);
        Runnable cleanUp = () -> {
            if (husk[0] != null) {
                husk[0].discard();
            }
            fieldCleanUp.run();
        };
        orCleanUp(cleanUp, () -> {
            creative.setGameMode(GameType.CREATIVE);
            ItemStack sword = ToolStats.create(PikoItems.SWORD.get(), ToolTier.ABYSSIUM);
            Relics.set(sword, Relic.NOVA);
            armWith(fighter, sword);
        });
        VoidEater[] eater = {null};
        long[] spawned = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            fighter.setHealth(fighter.getMaxHealth());
            long now = level.getGameTime();
            if (eater[0] == null) {
                if (helper.getTick() >= 2) {
                    eater[0] = VoidEater.spawn(level, devourer, fighter);
                    helper.assertTrue(eater[0] != null, "le mangeur nait");
                    against(eater[0], fighter, 0.6);
                    spawned[0] = now;
                }
                return;
            }
            VoidEater bound = eater[0];
            if (!bound.latched()) {
                helper.assertTrue(now - spawned[0] < 15, "accroche attendue dans les 15 ticks");
                return;
            }
            float full = bound.getMaxHealth();
            helper.assertTrue(bound.getHealth() == full && full == VoidEater.HEALTH, "30 PV : " + bound.getHealth());
            helper.assertFalse(bound.hurt(hit(helper, creative), 100), "le coup d'un creatif ne porte pas");
            FakePlayer machine = FakePlayerFactory.getMinecraft(level);
            machine.moveTo(fighter.getX(), fighter.getY(), fighter.getZ());
            helper.assertFalse(bound.hurt(hit(helper, machine), 100), "le coup d'un faux joueur ne porte pas");
            Zombie zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(fighter.getX(), fighter.getY(), fighter.getZ());
            helper.assertFalse(bound.hurt(sources(helper).mobAttack(zombie), 100), "le coup d'un zombie ne porte pas");
            helper.assertTrue(bound.getHealth() == full, "toujours 30 PV : " + bound.getHealth());
            // Nova : le joueur frappe un husk devant lui, et l'eclat touche les monstres a 3 blocs du husk, dont le mangeur sur son dos
            husk[0] = husk(level, fighter.position().add(fighter.getLookAngle().scale(1.5)));
            fighter.attack(husk[0]);
            helper.assertTrue(husk[0].getHealth() < 10_000, "le husk est touche");
            helper.assertTrue(bound.isAlive() && bound.getHealth() < full, "l'eclat Nova d'un joueur du combat le touche : " + bound.getHealth());
            // l'eclat l'a rendu invulnerable 10 ticks (Minecraft) : le coup suivant attendrait, on l'en sort
            bound.invulnerableTime = 0;
            helper.assertTrue(bound.hurt(hit(helper, fighter), 100) && bound.isDeadOrDying(), "le coup d'un joueur du combat le tue");
            cleanUp.run();
            helper.succeed();
        }));
        deadline(helper, cleanUp, 100, () -> "le mangeur aurait du s'accrocher avant le tick 100");
    }

    // ------------------------------------------------------------------------------------------------ la singularite

    /**
     * {@code startSingularity()} : un seul pylone s'allume, le ciel s'assombrit, {@code EVENT_SINGULARITY}. 80 ticks plus tard, l'ecrasement :
     * a 2 blocs de l'emprise du pylone allume, l'attraction normale, meme si le pylone a ete casse pendant l'annonce (le refuge se mesure sur
     * la geometrie) ; a 6 blocs, 0,475, et 0,2375 avec l'ancre. 80 ticks plus tard encore : les pylones eteints, le ciel rendu, l'epuisement
     * pendant 160 ticks (montre aux clients), {@code EVENT_EXHAUST}.
     */
    @GameTest(template = "empty7", batch = "devourer_last_singularity", timeoutTicks = 400)
    public static void singularityLightsOnePylonThenCrushes(GameTestHelper helper) {
        helper.assertTrue(DevourerLastPhase.SINGULARITY_EVERY == 500 && DevourerLastPhase.SINGULARITY_WARNING == 80
                && DevourerLastPhase.SINGULARITY_TICKS == 80 && DevourerLastPhase.SINGULARITY_EXHAUST == 60, "500, 80, 80 et 60 ticks");
        helper.assertTrue(DevourerPull.SINGULARITY == 0.475 && DevourerPull.REFUGE == 2.5, "0,475, refuge a 2,5 blocs");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer sheltered = fighter(helper, center, "singularite_abri", SOUTH_EAST);
        TestPlayer exposed = fighter(helper, center, "singularite_decouvert", NORTH_WEST);
        TestPlayer anchored = fighter(helper, center, "singularite_ancre", NORTH_EAST);
        List<TestPlayer> players = List.of(sheltered, exposed, anchored);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Pull> pulls = new ArrayList<>();
        List<Gesture> gestures = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            anchored.getInventory().add(new ItemStack(PikoItems.ETERNITY_ANCHOR.get()));
            listenPulls(level, center, pulls);
            listenGestures(level, devourer, gestures);
        });
        int warning = DevourerLastPhase.SINGULARITY_WARNING;
        int end = warning + DevourerLastPhase.SINGULARITY_TICKS;
        long[] start = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            long now = level.getGameTime();
            if (start[0] < 0) {
                if (helper.getTick() < 2) {
                    return;
                }
                helper.assertTrue(devourer.phase() == StarDevourer.Phase.LAST && !devourer.lastPhase().busy() && litBlocks(level, center) == 0,
                        "derniere phase, rien d'allume");
                devourer.lastPhase().startSingularity();
                start[0] = now;
                int lit = devourer.lastPhase().litPylon();
                helper.assertTrue(devourer.lastPhase().busy() && lit >= 0 && lit < 4, "la singularite commence, pylone " + lit);
                helper.assertTrue(pylonLit(level, center, lit) && litBlocks(level, center) == 16, "un seul pylone allume : " + litBlocks(level, center));
                helper.assertTrue(devourer.barDarkens(), "le ciel s'assombrit");
                helper.assertTrue(ticksOf(gestures, StarDevourer.EVENT_SINGULARITY).equals(List.of(now)), "EVENT_SINGULARITY : " + gestures);
                helper.assertFalse(devourer.lastPhase().crushing(), "l'annonce n'ecrase pas");
                BlockPos corner = WellLayout.pylons(center).get(lit);
                Vec3[] spots = {outside(center, lit, 2, 0), outside(center, lit, 6, 0), outside(center, lit, 6, 0.5)};
                double[] reach = {2, 6, 6};
                for (int i = 0; i < spots.length; i++) {
                    close(helper, WellLayout.distanceToPylon(corner, spots[i]), reach[i], "la distance a l'emprise");
                    players.get(i).moveTo(spots[i]);
                }
                return;
            }
            long age = now - start[0];
            int lit = devourer.lastPhase().litPylon();
            if (age < warning) {
                helper.assertTrue(devourer.lastPhase().busy() && !devourer.lastPhase().crushing(), "l'annonce, " + age + " ticks apres");
                if (age == warning / 2) {
                    // casse en creatif pendant l'annonce : le refuge reste, il se mesure sur la geometrie
                    WellLayout.pylonBlocks(WellLayout.pylons(center).get(lit)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
                }
                return;
            }
            if (age < end) {
                helper.assertTrue(devourer.lastPhase().crushing(), "l'ecrasement, " + age + " ticks apres");
                return;
            }
            if (age == end) {
                helper.assertTrue(!devourer.lastPhase().busy() && lit == -1 && litBlocks(level, center) == 0, "les pylones eteints");
                helper.assertFalse(devourer.barDarkens(), "le ciel rendu");
                helper.assertTrue(devourer.isExhausted() && devourer.looksExhausted(), "epuise, et les clients le voient");
                helper.assertTrue(ticksOf(gestures, StarDevourer.EVENT_EXHAUST).equals(List.of(now)), "EVENT_EXHAUST : " + gestures);
                return;
            }
            if (age < end + DevourerLastPhase.SINGULARITY_EXHAUST) {
                helper.assertTrue(devourer.isExhausted(), "epuise, " + (age - end) + " ticks apres la fin");
                return;
            }
            helper.assertTrue(!devourer.isExhausted() && !devourer.looksExhausted(), DevourerLastPhase.SINGULARITY_EXHAUST + " ticks d'epuisement, pas plus");
            cleanUp.run();
            for (int i = 0; i < players.size(); i++) {
                List<Pull> crushed = pullsOf(pulls, players.get(i)).stream()
                        .filter(pull -> pull.tick() >= start[0] + warning && pull.tick() < start[0] + end).toList();
                helper.assertTrue(crushed.size() == DevourerLastPhase.SINGULARITY_TICKS, players.get(i).getGameProfile().getName()
                        + " : un coup par tick d'ecrasement, pas " + crushed.size());
                for (Pull pull : crushed) {
                    double wanted = switch (i) {
                        case 0 -> expected(pull, false);
                        case 1 -> DevourerPull.SINGULARITY;
                        default -> DevourerPull.SINGULARITY * DevourerPull.ANCHOR_FACTOR;
                    };
                    close(helper, pull.strength(), wanted, players.get(i).getGameProfile().getName() + " au tick " + pull.tick());
                }
            }
            helper.assertTrue(pullsOf(pulls, exposed).stream().filter(pull -> pull.tick() > start[0] && pull.tick() < start[0] + warning)
                    .allMatch(pull -> Math.abs(pull.strength() - expected(pull, false)) < EPSILON), "l'annonce n'ecrase personne");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 380, () -> "la singularite et son epuisement auraient du finir avant le tick 380");
    }

    /** Cinq singularites de suite, avec un hasard fixe : jamais deux fois de suite le meme pylone. */
    @GameTest(template = "empty7", batch = "devourer_last_pylons", timeoutTicks = 900)
    public static void singularityNeverRepeatsPylon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "singularite_pylones", SOUTH_EAST);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        orCleanUp(cleanUp, () -> devourer.getRandom().setSeed(20261128L));
        List<Integer> picks = new ArrayList<>();
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            if (helper.getTick() < 2 || devourer.lastPhase().busy()) {
                return;
            }
            if (picks.size() < 5) {
                devourer.lastPhase().startSingularity();
                int lit = devourer.lastPhase().litPylon();
                helper.assertTrue(lit >= 0 && lit < 4 && pylonLit(level, center, lit) && litBlocks(level, center) == 16, "un pylone allume : " + lit);
                picks.add(lit);
                return;
            }
            cleanUp.run();
            for (int i = 1; i < picks.size(); i++) {
                helper.assertTrue(!picks.get(i).equals(picks.get(i - 1)), "jamais deux fois de suite le meme pylone : " + picks);
            }
            helper.succeed();
        }));
        deadline(helper, cleanUp, 880, () -> "cinq singularites attendues avant le tick 880 : " + picks);
    }

    // ------------------------------------------------------------------------------------------------ l'epuisement et l'attente

    /**
     * Pendant 120 ticks d'epuisement, ni devoration, ni vague de mangeurs, ni singularite ne commence, alors que les trois etaient dues dans
     * ce temps ; l'horizon et le bord frappent encore. Apres, la singularite repart. Avant l'epuisement, ses attaques ne partent que a la
     * main (une vague, puis une devoration finie avant l'epuisement) ; elles repartent d'elles-memes a son debut.
     */
    @GameTest(template = "empty7", batch = "devourer_last_exhaustion", timeoutTicks = 1250)
    public static void nothingNewDuringExhaustion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer fighter = fighter(helper, center, "epuise_combattant", SOUTH_EAST);
        TestPlayer horizon = fighter(helper, center, "epuise_horizon", new Vec3(-2, 0, 0));
        TestPlayer edge = fighter(helper, center, "epuise_bord", new Vec3(20, 0, 0));
        List<TestPlayer> players = List.of(fighter, horizon, edge);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        List<Wave> waves = new ArrayList<>();
        List<Gesture> gestures = new ArrayList<>();
        long begin = level.getGameTime();
        orCleanUp(cleanUp, () -> {
            devourer.holdAttacks(StarDevourer.Attack.values());
            listenHits(level, hits);
            listenGestures(level, devourer, gestures);
            DevourerLastPhase.onWave = added -> waves.add(new Wave(level.getGameTime(), added));
        });
        int spawnAt = 200, devourAt = 420, exhaustAt = 450;
        int window = 120;
        long[] from = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            long now = level.getGameTime();
            if (helper.getTick() == spawnAt) {
                devourer.lastPhase().spawnEaters();
            }
            if (helper.getTick() == devourAt) {
                devourer.moves().devour();
                helper.assertTrue(devourer.moves().busy(), "la devoration part");
            }
            if (helper.getTick() == exhaustAt) {
                helper.assertFalse(devourer.attackBusy(), "rien en cours au debut de l'epuisement");
                devourer.exhaust(window);
                devourer.holdAttacks();
                from[0] = now;
            }
            if (from[0] < 0) {
                return;
            }
            if (now < from[0] + window) {
                helper.assertTrue(devourer.isExhausted(), "epuise");
                return;
            }
            List<Long> singularities = ticksOf(gestures, StarDevourer.EVENT_SINGULARITY);
            if (singularities.isEmpty()) {
                return;
            }
            cleanUp.run();
            long to = from[0] + window;
            List<Long> devours = ticksOf(gestures, StarDevourer.EVENT_DEVOUR);
            helper.assertTrue(devours.stream().noneMatch(tick -> tick > from[0] && tick < to), "aucune devoration ne commence : " + devours);
            helper.assertTrue(waves.stream().noneMatch(wave -> wave.tick() > from[0] && wave.tick() < to), "aucune vague : " + waves);
            helper.assertTrue(singularities.get(0) >= to, "la singularite attend la fin de l'epuisement : " + singularities + ", fin " + to);
            // les trois etaient dues dans ce temps
            long lastDevour = devours.stream().filter(tick -> tick <= from[0]).max(Long::compare).orElse(-1L);
            long devourDue = lastDevour + DevourerMoves.DEVOUR_EVERY_FAST;
            long waveDue = waves.get(0).tick() + DevourerLastPhase.EATER_EVERY;
            long singularityDue = begin + DevourerLastPhase.SINGULARITY_EVERY;
            for (long due : new long[] {devourDue, waveDue, singularityDue}) {
                helper.assertTrue(due > from[0] && due < to, "devoration, vague et singularite dues dans l'epuisement : " + devourDue + ", " + waveDue
                        + ", " + singularityDue + " entre " + from[0] + " et " + to);
            }
            helper.assertTrue(hits.stream().anyMatch(hit -> hit.player() == horizon && hit.kind() == StarDevourer.Strike.HORIZON
                    && hit.tick() > from[0] && hit.tick() < to), "l'horizon frappe encore");
            helper.assertTrue(hits.stream().anyMatch(hit -> hit.player() == edge && hit.kind() == StarDevourer.Strike.EDGE
                    && hit.tick() > from[0] && hit.tick() < to), "le bord frappe encore");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1230, () -> "la singularite d'apres l'epuisement attendue avant le tick 1230 : " + gestures.size() + " gestes");
    }

    /**
     * En 2 000 ticks de derniere phase, la devoration et la singularite ne se chevauchent jamais : une devoration lancee 10 ticks avant
     * l'heure de la singularite la fait attendre sa fin, puis le repit ({@code CHAIN_GAP}). Jusque-la, seule la singularite part d'elle-meme ;
     * ensuite, toutes.
     */
    @GameTest(template = "empty7", batch = "devourer_last_wait", timeoutTicks = 2100)
    public static void lastPhaseAttacksWait(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer first = fighter(helper, center, "attente_un", SOUTH_EAST);
        TestPlayer second = fighter(helper, center, "attente_deux", NORTH_WEST);
        List<TestPlayer> players = List.of(first, second);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Gesture> gestures = new ArrayList<>();
        long begin = level.getGameTime();
        orCleanUp(cleanUp, () -> {
            devourer.holdAttacks(StarDevourer.Attack.WAVE, StarDevourer.Attack.DEVOUR, StarDevourer.Attack.MEMORY);
            listenGestures(level, devourer, gestures);
        });
        int forcedAt = DevourerLastPhase.SINGULARITY_EVERY - 10;
        long[] forced = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            helper.assertFalse(devourer.moves().busy() && devourer.lastPhase().busy(), "devoration et singularite ensemble au tick " + helper.getTick());
            if (helper.getTick() == forcedAt) {
                helper.assertFalse(devourer.attackBusy(), "rien en cours");
                devourer.moves().devour();
                helper.assertTrue(devourer.moves().busy(), "la devoration part");
                devourer.holdAttacks();
                forced[0] = level.getGameTime();
            }
            if (helper.getTick() < 2000) {
                return;
            }
            cleanUp.run();
            List<Long> singularities = ticksOf(gestures, StarDevourer.EVENT_SINGULARITY);
            helper.assertTrue(!singularities.isEmpty(), "au moins une singularite en 2 000 ticks");
            long due = begin + DevourerLastPhase.SINGULARITY_EVERY;
            helper.assertTrue(due > forced[0] && due < forced[0] + DevourerMoves.DEVOUR_WARNING, "la singularite etait due pendant la devoration");
            helper.assertTrue(singularities.get(0) >= forced[0] + DevourerMoves.DEVOUR_WARNING + StarDevourer.CHAIN_GAP,
                    "elle attend la fin de la devoration et le repit : " + singularities + ", devoration a " + forced[0]);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 2080, () -> "2 000 ticks de derniere phase attendus avant le tick 2080");
    }

    /**
     * Une vague due pendant une devoration attend sa fin et le repit : la devoration lancee 10 ticks avant l'heure de la vague, la vague part
     * {@code CHAIN_GAP} ticks apres le rayon (au tick {@code DEVOUR_WARNING} de la devoration), pas {@code EATER_EVERY} ticks plus tard. Les
     * autres attaques sont tenues a l'ecart.
     */
    @GameTest(template = "empty7", batch = "devourer_last_wave_devour", timeoutTicks = 700)
    public static void waveWaitsForDevouring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "vague_devoration", SOUTH_EAST);
        List<TestPlayer> players = List.of(player);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Wave> waves = new ArrayList<>();
        long[] first = {-1};
        long[] forced = {-1};
        orCleanUp(cleanUp, () -> {
            devourer.holdAttacks(StarDevourer.Attack.SINGULARITY, StarDevourer.Attack.DEVOUR, StarDevourer.Attack.MEMORY);
            DevourerLastPhase.onWave = added -> waves.add(new Wave(level.getGameTime(), added));
            devourer.lastPhase().spawnEaters();
            first[0] = level.getGameTime();
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long now = level.getGameTime();
            long due = first[0] + DevourerLastPhase.EATER_EVERY;
            if (forced[0] < 0) {
                if (now < due - 10) {
                    return;
                }
                helper.assertTrue(waves.size() == 1, "seule la vague du debut : " + waves);
                helper.assertFalse(devourer.attackBusy(), "rien en cours");
                devourer.moves().devour();
                helper.assertTrue(devourer.moves().busy(), "la devoration part");
                forced[0] = now;
                return;
            }
            long free = forced[0] + DevourerMoves.DEVOUR_WARNING + StarDevourer.CHAIN_GAP;
            if (now < free) {
                helper.assertTrue(waves.size() == 1, "la vague due au tick " + due + " attend la fin de la devoration : " + waves);
                return;
            }
            cleanUp.run();
            helper.assertTrue(due > forced[0] && due < forced[0] + DevourerMoves.DEVOUR_WARNING, "la vague etait due pendant la devoration");
            helper.assertTrue(waves.size() == 2 && waves.get(1).tick() == free,
                    "la vague part apres le repit, " + free + ", pas EATER_EVERY ticks plus tard : " + waves);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 680, () -> "la vague retardee attendue avant le tick 680 : " + waves);
    }

    /**
     * Une vague due pendant une singularite attend sa fin, puis la fin de l'epuisement qui la suit : la singularite lancee 40 ticks avant
     * l'heure de la vague, la vague part au premier tick ou le Devoreur n'est plus epuise (le repit est passe pendant l'epuisement), pas
     * {@code EATER_EVERY} ticks plus tard. Les autres attaques sont tenues a l'ecart.
     */
    @GameTest(template = "empty7", batch = "devourer_last_wave_singularity", timeoutTicks = 1000)
    public static void waveWaitsForSingularityAndExhaustion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "vague_singularite", SOUTH_EAST);
        List<TestPlayer> players = List.of(player);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Wave> waves = new ArrayList<>();
        List<Gesture> gestures = new ArrayList<>();
        long[] first = {-1};
        long[] started = {-1};
        orCleanUp(cleanUp, () -> {
            devourer.holdAttacks(StarDevourer.Attack.SINGULARITY, StarDevourer.Attack.DEVOUR, StarDevourer.Attack.MEMORY);
            helper.assertTrue(StarDevourer.CHAIN_GAP < DevourerLastPhase.SINGULARITY_EXHAUST, "le repit passe pendant l'epuisement");
            listenGestures(level, devourer, gestures);
            DevourerLastPhase.onWave = added -> waves.add(new Wave(level.getGameTime(), added));
            devourer.lastPhase().spawnEaters();
            first[0] = level.getGameTime();
        });
        int end = DevourerLastPhase.SINGULARITY_WARNING + DevourerLastPhase.SINGULARITY_TICKS;
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long now = level.getGameTime();
            long due = first[0] + DevourerLastPhase.EATER_EVERY;
            if (started[0] < 0) {
                if (now < due - 40) {
                    return;
                }
                helper.assertTrue(waves.size() == 1, "seule la vague du debut : " + waves);
                helper.assertFalse(devourer.attackBusy(), "rien en cours");
                devourer.lastPhase().startSingularity();
                helper.assertTrue(devourer.lastPhase().busy(), "la singularite part");
                started[0] = now;
                return;
            }
            List<Long> exhausts = ticksOf(gestures, StarDevourer.EVENT_EXHAUST);
            long rested = exhausts.isEmpty() ? Long.MAX_VALUE : exhausts.get(0) + DevourerLastPhase.SINGULARITY_EXHAUST;
            if (now < rested) {
                helper.assertTrue(waves.size() == 1, "la vague due au tick " + due + " attend la singularite puis l'epuisement : " + waves);
                return;
            }
            cleanUp.run();
            helper.assertTrue(due > started[0] && due < started[0] + end, "la vague etait due pendant la singularite");
            helper.assertTrue(exhausts.equals(List.of(started[0] + end)), "l'epuisement suit la singularite : " + exhausts);
            helper.assertTrue(waves.size() == 2 && waves.get(1).tick() == rested,
                    "la vague part au premier tick sans epuisement, " + rested + ", pas EATER_EVERY ticks plus tard : " + waves);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 960, () -> "la vague retardee attendue avant le tick 960 : " + waves);
    }

    // ------------------------------------------------------------------------------------------------ la sauvegarde et le menage

    /**
     * En pleine singularite, avec deux mangeurs et une aiguille fantome, on sauve puis recharge le Devoreur. On retrouve ses PV, sa phase, son
     * point d'attache, son horloge (donc le rayon sur), le repos et l'epuisement. Un tick plus tard, plus de mangeur ni d'aiguille, aucun
     * pylone allume, le ciel clair ; la singularite suivante vient apres un {@code SINGULARITY_EVERY} complet.
     */
    @GameTest(template = "empty7", batch = "devourer_last_save", timeoutTicks = 1200)
    public static void devourerSurvivesSaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer first = fighter(helper, center, "sauve_un", SOUTH_EAST);
        TestPlayer second = fighter(helper, center, "sauve_deux", NORTH_WEST);
        List<TestPlayer> players = List.of(first, second);
        StarDevourer[] devourers = {summonLast(level, center), null};
        Runnable cleanUp = cleanUp(helper, center, players, devourers);
        List<Long> singularities = new ArrayList<>();
        long[] loadedAt = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            long now = level.getGameTime();
            StarDevourer saved = devourers[0];
            if (helper.getTick() < 2) {
                return;
            }
            if (helper.getTick() == 2) {
                saved.lastPhase().spawnEaters();
                saved.memories().start(Memory.HAND);
                saved.lastPhase().startSingularity();
                saved.exhaust(40);
                helper.assertTrue(eaters(level, center).size() == 2 && ghostHands(level, center).size() == 1, "deux mangeurs et l'aiguille");
                helper.assertTrue(saved.lastPhase().busy() && litBlocks(level, center) == 16 && saved.barDarkens(), "la singularite commence");
                return;
            }
            if (loadedAt[0] < 0) {
                if (helper.getTick() < 6) {
                    return;
                }
                helper.assertTrue(saved.lastPhase().busy() && eaters(level, center).size() == 2 && ghostHands(level, center).size() == 1,
                        "en pleine singularite, deux mangeurs, l'aiguille");
                float health = saved.getHealth();
                StarDevourer.Phase phase = saved.phase();
                BlockPos home = saved.home();
                int clock = saved.clock();
                boolean resting = saved.isResting();
                helper.assertTrue(saved.isExhausted(), "epuise avant la sauvegarde");
                CompoundTag tag = saved.saveWithoutId(new CompoundTag());
                saved.discard();
                StarDevourer loaded = PikoEntities.STAR_DEVOURER.get().create(level);
                loaded.load(tag);
                helper.assertTrue(level.addFreshEntity(loaded), "le Devoreur relu entre dans le niveau");
                devourers[1] = loaded;
                loadedAt[0] = now;
                helper.assertTrue(loaded.getUUID().equals(saved.getUUID()), "le meme UUID");
                helper.assertTrue(loaded.getHealth() == health && loaded.phase() == phase && phase == StarDevourer.Phase.LAST, "PV et phase gardes");
                helper.assertTrue(loaded.home().equals(home) && loaded.clock() == clock, "point d'attache et horloge gardes");
                helper.assertTrue(loaded.isResting() == resting && loaded.isExhausted(), "repos et epuisement gardes");
                helper.assertTrue(!loaded.lastPhase().busy() && loaded.lastPhase().litPylon() == -1, "la singularite n'est pas sauvee");
                loaded.onGesture(event -> {
                    if (event == StarDevourer.EVENT_SINGULARITY) {
                        singularities.add(level.getGameTime());
                    }
                });
                return;
            }
            StarDevourer loaded = devourers[1];
            if (now == loadedAt[0] + 1) {
                helper.assertTrue(eaters(level, center).isEmpty(), "plus de mangeur : " + eaters(level, center).size());
                helper.assertTrue(ghostHands(level, center).isEmpty(), "plus d'aiguille");
                helper.assertTrue(litBlocks(level, center) == 0, "aucun pylone allume : " + litBlocks(level, center));
                helper.assertFalse(loaded.barDarkens(), "le ciel est clair");
                return;
            }
            if (singularities.isEmpty()) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(singularities.get(0) >= loadedAt[0] + DevourerLastPhase.SINGULARITY_EVERY,
                    "la singularite suivante apres un SINGULARITY_EVERY complet : " + singularities + ", relu a " + loadedAt[0]);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1180, () -> "la singularite d'apres le chargement attendue avant le tick 1180 : " + singularities);
    }

    /**
     * Un mangeur que son Devoreur ne compte plus disparait au tick suivant ; au repos, tous disparaissent ; un mangeur dont le Devoreur est
     * retire disparait au tick suivant.
     */
    @GameTest(template = "empty7", batch = "devourer_last_stale", timeoutTicks = 100)
    public static void staleEatersVanish(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer first = fighter(helper, center, "perime_un", SOUTH_EAST);
        TestPlayer second = fighter(helper, center, "perime_deux", NORTH_WEST);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, List.of(first, second), devourer);
        List<VoidEater> spawned = new ArrayList<>();
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long tick = helper.getTick();
            if (tick == 2) {
                devourer.lastPhase().spawnEaters();
                spawned.addAll(eaters(level, center));
                helper.assertTrue(spawned.size() == 2, "deux mangeurs : " + spawned.size());
                devourer.release(spawned.get(0));
            } else if (tick == 3) {
                helper.assertTrue(spawned.get(0).isRemoved(), "le mangeur relache disparait au tick suivant");
                helper.assertFalse(spawned.get(1).isRemoved(), "l'autre reste");
                devourer.startRest();
                helper.assertTrue(devourer.isResting() && spawned.get(1).isRemoved() && eaters(level, center).isEmpty(), "au repos, tous disparaissent");
            } else if (tick == 4) {
                VoidEater orphan = VoidEater.spawn(level, devourer, first);
                helper.assertTrue(orphan != null, "un mangeur nait");
                spawned.add(orphan);
            } else if (tick == 5) {
                helper.assertTrue(spawned.get(2).isAlive(), "il est encore a son Devoreur");
                devourer.discard();
            } else if (tick == 6) {
                helper.assertTrue(spawned.get(2).isRemoved(), "son Devoreur retire, il disparait au tick suivant");
                cleanUp.run();
                helper.succeed();
            }
        }));
        deadline(helper, cleanUp, 60, () -> "le menage aurait du finir avant le tick 60");
    }

    /**
     * Un creatif et un spectateur sur le Puits pendant 2 000 ticks de derniere phase : aucun mangeur ne les vise, aucune devoration ne les
     * vise, ni l'attraction ni l'ecrasement ne leur envoient rien, rien ne les frappe. Le joueur en survie, lui, a ses mangeurs, ses
     * devorations et son ecrasement.
     */
    @GameTest(template = "empty7", batch = "devourer_last_spares", timeoutTicks = 2100)
    public static void devourerSparesCreativeAndSpectators(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer fighter = fighter(helper, center, "epargne_survie", SOUTH_EAST);
        TestPlayer creative = fighter(helper, center, "epargne_creatif", NORTH_WEST);
        TestPlayer spectator = fighter(helper, center, "epargne_spectateur", SOUTH_WEST);
        List<TestPlayer> players = List.of(fighter, creative, spectator);
        StarDevourer devourer = summonLast(level, center);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Pull> pulls = new ArrayList<>();
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            creative.setGameMode(GameType.CREATIVE);
            spectator.setGameMode(GameType.SPECTATOR);
            listenPulls(level, center, pulls);
            listenHits(level, hits);
        });
        Set<UUID> spared = Set.of(creative.getUUID(), spectator.getUUID());
        boolean[] eaten = {false};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            for (VoidEater eater : eaters(level, center)) {
                helper.assertFalse(eater.prey() != null && spared.contains(eater.prey()), "un mangeur vise un creatif ou un spectateur");
                eaten[0] |= fighter.getUUID().equals(eater.prey());
            }
            UUID devoured = devourer.moves().devourTarget();
            helper.assertFalse(devoured != null && spared.contains(devoured), "une devoration vise un creatif ou un spectateur");
            if (helper.getTick() < 2000) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(pulls.stream().noneMatch(pull -> spared.contains(pull.player().getUUID())), "aucune attraction pour eux");
            helper.assertTrue(hits.stream().noneMatch(hit -> spared.contains(hit.player().getUUID())), "aucune frappe pour eux");
            helper.assertTrue(eaten[0], "le joueur en survie a ses mangeurs");
            helper.assertTrue(hits.stream().anyMatch(hit -> hit.player() == fighter && hit.kind() == StarDevourer.Strike.DEVOUR), "et ses devorations");
            helper.assertTrue(pullsOf(pulls, fighter).stream().anyMatch(pull -> Math.abs(pull.strength() - DevourerPull.SINGULARITY) < EPSILON),
                    "et son ecrasement");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 2080, () -> "2 000 ticks de derniere phase attendus avant le tick 2080");
    }
}
