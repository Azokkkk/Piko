package fr.piko.test;

import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.StarDevourerTestKit.NORTH_WEST;
import static fr.piko.test.StarDevourerTestKit.SOUTH_EAST;
import static fr.piko.test.StarDevourerTestKit.axis;
import static fr.piko.test.StarDevourerTestKit.cleanUp;
import static fr.piko.test.StarDevourerTestKit.deadline;
import static fr.piko.test.StarDevourerTestKit.fighter;
import static fr.piko.test.StarDevourerTestKit.well;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.devourer.DevourerMemories;
import fr.piko.stellaria.boss.devourer.DevourerMemories.Memory;
import fr.piko.stellaria.boss.devourer.DevourerMoves;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.WellErosion;
import fr.piko.stellaria.boss.devourer.WellSummon;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les souvenirs du Devoreur d'etoiles : des la seconde phase, toutes les 100 ticks (140 en derniere phase), a tour de role, les lances de
 * l'Archonte, la plongee du Leviathan, la supernova de l'Etoile et l'aiguille fantome du Chronarque ; jamais pendant une devoration, ni
 * l'inverse, et la suivante due part apres un repit de 20 ticks ; jamais sur un creatif. Chaque test pose le Puits dans son propre
 * {@code batch} et le retire, meme s'il echoue ou s'il expire. Ses joueurs se tiennent sur des colonnes d'anneau 10, loin de l'horizon et
 * du bord, sauf mention ; ceux qui encaissent tout un cycle sont soignes a chaque tick.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DevourerMemoryGameTests {
    /** Une frappe recue : le joueur, son heure de jeu, sa sorte et le degat du coup (avant l'armure). */
    private record Hit(ServerPlayer player, long tick, StarDevourer.Strike kind, float amount) {}

    /** Un souvenir commence : lequel, a quelle heure de jeu, dans quelle phase. */
    private record Played(Memory memory, long tick, StarDevourer.Phase phase) {}

    /** Un geste annonce aux clients : son heure de jeu et l'evenement. */
    private record Gesture(long tick, byte event) {}

    /** Le Devoreur, eveille, ecoute : chaque frappe qui porte va dans {@code hits}. */
    private static void listen(StarDevourer devourer, List<Hit> hits) {
        devourer.setClock(StarDevourer.AWAKEN_TICKS);
        StarDevourer.onStrike = (player, kind) -> hits.add(new Hit(player, player.level().getGameTime(), kind, player.lastHurt));
    }

    private static List<Hit> hits(List<Hit> hits, ServerPlayer player, StarDevourer.Strike kind) {
        return hits.stream().filter(hit -> hit.player() == player && hit.kind() == kind).toList();
    }

    /** Le coup vaut {@code share} des PV max du joueur. */
    private static boolean share(Hit hit, float share) {
        return Math.abs(hit.amount() - share * hit.player().getMaxHealth()) < 0.01f;
    }

    /** L'aiguille fantome qui est dans le niveau, s'il y en a une seule. */
    @Nullable
    private static DialHand ghostHand(ServerLevel level, BlockPos center) {
        List<DialHand> hands = level.getEntitiesOfClass(DialHand.class, new AABB(center).inflate(WellLayout.RADIUS + 4), DialHand::isGhost);
        return hands.size() == 1 ? hands.get(0) : null;
    }

    /** L'ecart entre deux angles, en radians, de 0 a pi. */
    private static float gap(float a, float b) {
        float d = Mth.positiveModulo(a - b, Mth.TWO_PI);
        return Math.min(d, Mth.TWO_PI - d);
    }

    // ------------------------------------------------------------------------------------------------ le rythme

    /**
     * En seconde phase, les souvenirs viennent a tour de role : les lances, la plongee, la supernova, l'aiguille, puis de nouveau les lances,
     * toutes les {@code EVERY} ticks ; un souvenir plus long que {@code EVERY - CHAIN_GAP} (la supernova, l'aiguille) fait attendre le
     * suivant jusqu'a {@code CHAIN_GAP} ticks apres sa fin. Chacun s'annonce par le geste {@code EVENT_MEMORY} plus son indice. La devoration
     * est tenue a l'ecart : seul le rythme des souvenirs compte ici.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_turns", timeoutTicks = 1320)
    public static void memoriesTakeTurns(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.EVERY == 100 && Memory.values().length == 4, "toutes les 100 ticks, quatre souvenirs");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "souvenir_tour", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Played> played = new ArrayList<>();
        List<Gesture> gestures = new ArrayList<>();
        List<Long> ends = new ArrayList<>();
        boolean[] busy = {false};
        orCleanUp(cleanUp, () -> {
            listen(devourer, hits);
            devourer.setHealth(devourer.getMaxHealth() * 0.5f);
            // la devoration tenue a l'ecart
            devourer.holdAttacks(StarDevourer.Attack.DEVOUR);
            helper.assertTrue(devourer.memories().next() == Memory.LANCES, "les lances d'abord");
            DevourerMemories.onMemory = memory -> played.add(new Played(memory, level.getGameTime(), devourer.phase()));
            devourer.onGesture(event -> {
                if (event >= StarDevourer.EVENT_MEMORY && event < StarDevourer.EVENT_MEMORY + Memory.values().length) {
                    gestures.add(new Gesture(level.getGameTime(), event));
                }
            });
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            boolean now = devourer.memories().busy();
            if (busy[0] && !now) {
                ends.add(level.getGameTime());
            }
            busy[0] = now;
            if (played.size() < 5) {
                return;
            }
            cleanUp.run();
            List<Memory> order = played.stream().map(Played::memory).toList();
            helper.assertTrue(order.equals(List.of(Memory.LANCES, Memory.DIVE, Memory.SUPERNOVA, Memory.HAND, Memory.LANCES)),
                    "a tour de role : " + order);
            helper.assertTrue(ends.size() >= 4, "quatre souvenirs finis : " + ends);
            for (int i = 1; i < played.size(); i++) {
                long length = ends.get(i - 1) - played.get(i - 1).tick();
                long wanted = Math.max(DevourerMemories.EVERY, length + StarDevourer.CHAIN_GAP);
                helper.assertTrue(played.get(i).tick() - played.get(i - 1).tick() == wanted, "le souvenir " + i + " " + wanted
                        + " ticks apres le precedent (EVERY, ou CHAIN_GAP apres sa fin) : " + played + ", fins " + ends);
            }
            helper.assertTrue(ends.get(2) - played.get(2).tick() == DevourerMemories.NOVA_CHARGE
                    && ends.get(3) - played.get(3).tick() == DevourerMemories.HAND_WARNING + DevourerMemories.HAND_PERIOD,
                    "la supernova et l'aiguille durent plus que EVERY - CHAIN_GAP : " + played + ", fins " + ends);
            helper.assertTrue(played.stream().allMatch(p -> p.phase() == StarDevourer.Phase.SECOND), "tous en seconde phase : " + played);
            List<Gesture> expected = played.stream().map(p -> new Gesture(p.tick(), (byte) (StarDevourer.EVENT_MEMORY + p.memory().ordinal()))).toList();
            helper.assertTrue(gestures.equals(expected), "chacun s'annonce par EVENT_MEMORY + son indice, au tick ou il commence : " + gestures);
            helper.assertTrue(hits.stream().anyMatch(hit -> hit.kind() == StarDevourer.Strike.LANCE)
                    && hits.stream().anyMatch(hit -> hit.kind() == StarDevourer.Strike.SUPERNOVA), "les souvenirs ont frappe : " + hits);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1300, () -> "cinq souvenirs attendus avant le tick 1300 : " + played + ", fins " + ends);
    }

    /**
     * Aucun souvenir en 600 ticks de premiere phase. Sous 33 % de vie, les souvenirs ne s'arretent plus : l'aiguille, lancee en seconde
     * phase, va a son terme en derniere phase et frappe encore ; puis le tour continue (les lances, la plongee, la supernova, l'aiguille),
     * toutes les {@code EVERY_LAST} ticks. Les autres attaques sont tenues a l'ecart : seul le rythme des souvenirs compte ici.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_phases", timeoutTicks = 1300)
    public static void memoriesKeepGoingInLastPhase(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.EVERY_LAST == 140 && DevourerMemories.every(StarDevourer.Phase.LAST) == DevourerMemories.EVERY_LAST
                && DevourerMemories.every(StarDevourer.Phase.SECOND) == DevourerMemories.EVERY, "toutes les 140 ticks en derniere phase");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "souvenir_phases", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Played> played = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            listen(devourer, hits);
            devourer.holdAttacks(StarDevourer.Attack.DEVOUR, StarDevourer.Attack.WAVE, StarDevourer.Attack.SINGULARITY);
            DevourerMemories.onMemory = memory -> played.add(new Played(memory, level.getGameTime(), devourer.phase()));
        });
        int firstTicks = 600;
        long[] handFrom = {-1};
        int handTicks = DevourerMemories.HAND_WARNING + DevourerMemories.HAND_PERIOD;
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            long tick = helper.getTick();
            if (tick <= firstTicks) {
                helper.assertTrue(devourer.phase() == StarDevourer.Phase.FIRST, "premiere phase au tick " + tick);
                helper.assertTrue(played.isEmpty(), "aucun souvenir en premiere phase : " + played);
                if (tick == firstTicks) {
                    devourer.setHealth(devourer.getMaxHealth() * 0.5f);
                }
                return;
            }
            long now = level.getGameTime();
            if (handFrom[0] < 0) {
                helper.assertTrue(devourer.phase() == StarDevourer.Phase.SECOND, "seconde phase : " + devourer.phase());
                helper.assertTrue(played.isEmpty() && !devourer.attackBusy(), "rien en cours");
                devourer.memories().start(Memory.HAND);
                handFrom[0] = now;
                helper.assertTrue(devourer.memories().busy() && ghostHand(level, center) != null, "l'aiguille est lancee en seconde phase");
                devourer.setHealth(devourer.getMaxHealth() * 0.3f);
                return;
            }
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.LAST, "derniere phase : " + devourer.phase());
            long age = now - handFrom[0];
            if (age < handTicks) {
                helper.assertTrue(devourer.memories().busy() && ghostHand(level, center) != null, "l'aiguille va a son terme, " + age + " ticks apres");
            } else if (age < handTicks + StarDevourer.CHAIN_GAP) {
                helper.assertFalse(devourer.memories().busy(), "l'aiguille a fini, " + age + " ticks apres");
                helper.assertTrue(ghostHand(level, center) == null, "et elle est partie");
            }
            if (now < handFrom[0] + 600) {
                return;
            }
            cleanUp.run();
            List<Memory> order = played.stream().map(Played::memory).toList();
            helper.assertTrue(order.equals(List.of(Memory.HAND, Memory.LANCES, Memory.DIVE, Memory.SUPERNOVA, Memory.HAND)),
                    "le tour continue en derniere phase : " + played);
            for (int i = 1; i < played.size(); i++) {
                helper.assertTrue(played.get(i).phase() == StarDevourer.Phase.LAST, "en derniere phase : " + played);
                helper.assertTrue(played.get(i).tick() - played.get(i - 1).tick() == DevourerMemories.EVERY_LAST,
                        "EVERY_LAST ticks entre deux souvenirs : " + played);
            }
            List<Hit> swept = hits(hits, player, StarDevourer.Strike.HAND);
            helper.assertTrue(!swept.isEmpty() && swept.get(0).tick() >= handFrom[0] + DevourerMemories.HAND_WARNING
                    && swept.get(0).tick() < handFrom[0] + handTicks, "la premiere aiguille a encore frappe en derniere phase : " + swept);
            for (StarDevourer.Strike kind : List.of(StarDevourer.Strike.LANCE, StarDevourer.Strike.DIVE, StarDevourer.Strike.SUPERNOVA)) {
                helper.assertFalse(hits(hits, player, kind).isEmpty(), "les souvenirs de la derniere phase frappent : " + kind + ", " + hits);
            }
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1280, () -> "600 ticks de premiere phase puis 600 de derniere attendus avant le tick 1280 : " + played);
    }

    // ------------------------------------------------------------------------------------------------ les lances

    /**
     * Les lances : deux vagues de cercles, une a l'annonce et une 20 ticks plus tard, sous chaque cible. Un joueur qui ne bouge pas prend
     * deux coups LANCE (15 % de ses PV max chacun), 30 et 50 ticks apres l'annonce ; un joueur qui fait 2 blocs de cote apres l'apparition de
     * chaque cercle n'en prend aucun.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_lances", timeoutTicks = 120)
    public static void lancesStrikeInCircles(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.LANCE_RADIUS == 1.5 && DevourerMemories.LANCE_WARNING == 30 && DevourerMemories.LANCE_GAP == 20
                && DevourerMemories.LANCE_SHARE == 0.25f, "les valeurs des lances");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer still = fighter(helper, center, "lances_immobile", SOUTH_EAST);
        TestPlayer dodger = fighter(helper, center, "lances_esquive", NORTH_WEST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(still, dodger), devourer);
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> listen(devourer, hits));
        long[] start = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            if (start[0] < 0) {
                if (helper.getTick() >= 2) {
                    helper.assertTrue(devourer.targets().size() == 2, "les deux joueurs sont vises : " + devourer.targets());
                    devourer.memories().start(Memory.LANCES);
                    start[0] = level.getGameTime();
                    helper.assertTrue(devourer.memories().busy(), "les lances sont en cours");
                }
                return;
            }
            long age = level.getGameTime() - start[0];
            if (age == 1 || age == DevourerMemories.LANCE_GAP + 1) {
                // apres l'apparition de chaque cercle, il fait 2 blocs de cote (toujours dans le meme sens)
                dodger.moveTo(dodger.position().add(2, 0, 0));
            }
            if (age <= DevourerMemories.LANCE_GAP + DevourerMemories.LANCE_WARNING) {
                return;
            }
            cleanUp.run();
            List<Hit> struck = hits(hits, still, StarDevourer.Strike.LANCE);
            helper.assertTrue(struck.size() == 2, "deux coups de lance sur le joueur immobile : " + struck);
            helper.assertTrue(struck.get(0).tick() == start[0] + DevourerMemories.LANCE_WARNING
                    && struck.get(1).tick() == start[0] + DevourerMemories.LANCE_GAP + DevourerMemories.LANCE_WARNING,
                    "a 30 et a 50 ticks : " + struck.stream().map(hit -> hit.tick() - start[0]).toList());
            helper.assertTrue(struck.stream().allMatch(hit -> share(hit, DevourerMemories.LANCE_SHARE)), "LANCE_SHARE des PV max chacun : " + struck);
            helper.assertTrue(hits(hits, dodger, StarDevourer.Strike.LANCE).isEmpty(), "2 blocs de cote, hors du cercle : rien");
            helper.assertFalse(devourer.memories().busy(), "les lances sont finies");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 110, () -> "les lances auraient du finir avant le tick 110 : " + hits);
    }

    // ------------------------------------------------------------------------------------------------ la plongee

    /**
     * La plongee : une ligne de 40 blocs en travers du Puits, par le centre et par une cible tiree au hasard. Deux joueurs symetriques par
     * rapport a l'axe est, a 10 blocs du centre : la ligne passe par l'un, l'autre en est a 3 blocs. Pendant les 30 ticks d'annonce, rien ;
     * puis le serpent passe : celui de la ligne prend DIVE (25 % de ses PV max) une seule fois, et un recul perpendiculaire a la ligne d'au
     * moins 1 bloc ; l'autre n'a rien.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_dive", timeoutTicks = 120)
    public static void diveFollowsItsLine(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.DIVE_WARNING == 30 && DevourerMemories.DIVE_SPEED == 2.0 && DevourerMemories.DIVE_WIDTH == 1.5
                && DevourerMemories.DIVE_LENGTH == 40 && DevourerMemories.DIVE_SHARE == 0.40f && DevourerMemories.DIVE_KNOCKBACK == 1.2,
                "les valeurs de la plongee");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        // l'angle entre eux, vu du centre, est 2 x half : chacun est a 10 x sin(2 x half) = 3 blocs de la ligne qui passe par l'autre
        double half = Math.asin(0.3) / 2;
        TestPlayer north = fighter(helper, center, "plongee_nord", new Vec3(10 * Math.cos(half), 0, -10 * Math.sin(half)));
        TestPlayer south = fighter(helper, center, "plongee_sud", new Vec3(10 * Math.cos(half), 0, 10 * Math.sin(half)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(north, south), devourer);
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> listen(devourer, hits));
        long[] start = {-1};
        TestPlayer[] onLine = new TestPlayer[1];
        TestPlayer[] aside = new TestPlayer[1];
        Vec3[] knock = new Vec3[1];
        int crossing = (int) Math.ceil(DevourerMemories.DIVE_LENGTH / DevourerMemories.DIVE_SPEED);
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            if (start[0] < 0) {
                if (helper.getTick() >= 2) {
                    helper.assertTrue(devourer.targets().size() == 2, "les deux joueurs sont vises : " + devourer.targets());
                    devourer.memories().start(Memory.DIVE);
                    start[0] = level.getGameTime();
                    UUID target = devourer.memories().diveTarget();
                    helper.assertTrue(target != null && (target.equals(north.getUUID()) || target.equals(south.getUUID())),
                            "la ligne passe par l'un d'eux : " + target);
                    onLine[0] = target.equals(north.getUUID()) ? north : south;
                    aside[0] = onLine[0] == north ? south : north;
                    Vec3 axis = axis(center);
                    Vec3 along = onLine[0].position().subtract(axis).multiply(1, 0, 1).normalize();
                    Vec3 offset = aside[0].position().subtract(axis);
                    double distance = Math.abs(offset.x * along.z - offset.z * along.x);
                    helper.assertTrue(Math.abs(distance - 3) < 0.01, "l'autre est a 3 blocs de la ligne : " + distance);
                }
                return;
            }
            long age = level.getGameTime() - start[0];
            if (age < DevourerMemories.DIVE_WARNING) {
                helper.assertTrue(hits.isEmpty(), "rien pendant l'annonce (" + age + " ticks) : " + hits);
            }
            if (knock[0] == null && !hits(hits, onLine[0], StarDevourer.Strike.DIVE).isEmpty()) {
                knock[0] = onLine[0].getDeltaMovement();
            }
            if (age <= DevourerMemories.DIVE_WARNING + crossing) {
                return;
            }
            cleanUp.run();
            List<Hit> struck = hits(hits, onLine[0], StarDevourer.Strike.DIVE);
            helper.assertTrue(struck.size() == 1, "le joueur de la ligne est touche une seule fois : " + struck);
            Hit hit = struck.get(0);
            helper.assertTrue(share(hit, DevourerMemories.DIVE_SHARE), "DIVE_SHARE de ses PV max : " + hit.amount());
            helper.assertTrue(hit.tick() >= start[0] + DevourerMemories.DIVE_WARNING && hit.tick() < start[0] + DevourerMemories.DIVE_WARNING + crossing,
                    "quand le serpent passe, apres l'annonce : " + (hit.tick() - start[0]) + " ticks");
            Vec3 along = onLine[0].position().subtract(axis(center)).multiply(1, 0, 1).normalize();
            double across = Math.abs(knock[0].x * along.z - knock[0].z * along.x);
            helper.assertTrue(across >= 1, "repousse d'au moins 1 bloc en travers de la ligne : " + knock[0]);
            helper.assertTrue(hits(hits, aside[0], StarDevourer.Strike.DIVE).isEmpty(), "a 3 blocs de la ligne : rien");
            helper.assertFalse(devourer.memories().busy(), "la plongee est finie");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 110, () -> "la plongee aurait du finir avant le tick 110 : " + hits);
    }

    // ------------------------------------------------------------------------------------------------ la supernova

    /**
     * La supernova : 100 ticks de charge sans rien, puis SUPERNOVA (70 % des PV max) a qui la gueule voit. Le joueur a decouvert est frappe ;
     * celui qui se cache derriere le pylone est ne l'est pas ; celui qui se cache derriere un mur de pierre pose avant l'invocation l'est.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_nova", timeoutTicks = 160)
    public static void memoryNovaSparesPylonShelter(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.NOVA_CHARGE == 100 && DevourerMemories.NOVA_SHARE == 0.90f, "les valeurs de la supernova");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        // le mur de pierre, sur la diagonale sud-est, entre la gueule et la colonne (7, 7), pose avant l'invocation
        for (int dx = 4; dx <= 5; dx++) {
            for (int dz = 4; dz <= 5; dz++) {
                for (int dy = 1; dy <= 6; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        TestPlayer open = fighter(helper, center, "nova_decouvert", NORTH_WEST);
        TestPlayer walled = fighter(helper, center, "nova_mur", SOUTH_EAST);
        // derriere le pylone est (son emprise : x de 6 a 8, z de 0 a 2), sur la colonne (10, 1)
        TestPlayer hidden = fighter(helper, center, "nova_pylone", new Vec3(10, 0, 0.5));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(open, walled, hidden), devourer);
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            Vec3 maw = devourer.maw();
            Optional<BlockPos> pylon = BossCover.coverOnSight(level, maw, hidden.getEyePosition());
            helper.assertTrue(pylon.isPresent() && level.getBlockState(pylon.get()).is(PikoBlocks.ANCHOR_PYLON.get()),
                    "un pylone est entre la gueule et les yeux du cache : " + pylon);
            helper.assertTrue(BossCover.coverOnSight(level, maw, walled.getEyePosition()).isEmpty(), "rien ne couvre le joueur du mur");
            helper.assertTrue(level.getBlockState(center.offset(4, 3, 4)).is(Blocks.STONE), "le mur de pierre est toujours la apres l'invocation");
            helper.assertTrue(BossCover.coverOnSight(level, maw, open.getEyePosition()).isEmpty(), "rien ne couvre le joueur a decouvert");
            listen(devourer, hits);
        });
        long[] start = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            if (start[0] < 0) {
                if (helper.getTick() >= 2) {
                    helper.assertTrue(devourer.targets().size() == 3, "les trois joueurs sont vises : " + devourer.targets());
                    devourer.memories().start(Memory.SUPERNOVA);
                    start[0] = level.getGameTime();
                }
                return;
            }
            long age = level.getGameTime() - start[0];
            if (age < DevourerMemories.NOVA_CHARGE) {
                helper.assertTrue(hits.isEmpty(), "rien pendant la charge (" + age + " ticks) : " + hits);
                return;
            }
            cleanUp.run();
            for (TestPlayer struck : List.of(open, walled)) {
                List<Hit> novas = hits(hits, struck, StarDevourer.Strike.SUPERNOVA);
                helper.assertTrue(novas.size() == 1 && share(novas.get(0), DevourerMemories.NOVA_SHARE)
                        && novas.get(0).tick() == start[0] + DevourerMemories.NOVA_CHARGE, struck.getGameProfile().getName()
                        + " : NOVA_SHARE de ses PV max apres NOVA_CHARGE ticks de charge : " + novas);
            }
            helper.assertTrue(hits(hits, hidden, StarDevourer.Strike.SUPERNOVA).isEmpty(), "le pylone abrite : " + hits);
            helper.assertFalse(devourer.memories().busy(), "la supernova est finie");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 150, () -> "la supernova aurait du eclater avant le tick 150 : " + hits);
    }

    // ------------------------------------------------------------------------------------------------ l'aiguille fantome

    /**
     * L'aiguille fantome, au centre, longue de 19,5 blocs : pendant ses 30 ticks d'annonce, elle ne bouge pas et ne touche personne, pas
     * meme le joueur debout sur sa ligne. Puis elle fait un tour en 120 ticks : chaque joueur au sol qu'elle balaie prend HAND (15 % de ses
     * PV max) une seule fois, celui de sa ligne compris, et celui du coin exterieur de l'anneau 18 (18,4) ; le joueur en l'air, 1 bloc
     * au-dessus du sol, la saute. Apres son tour, elle est partie.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_hand", timeoutTicks = 240)
    public static void ghostHandIsJumped(GameTestHelper helper) {
        helper.assertTrue(DevourerMemories.HAND_WARNING == 30 && DevourerMemories.HAND_PERIOD == 90 && DevourerMemories.HAND_REACH == 19.5f
                && DevourerMemories.HAND_SHARE == 0.25f, "les valeurs de l'aiguille");
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        // places autour de l'aiguille une fois qu'elle est la (son angle de depart est tire au hasard)
        TestPlayer onLine = fighter(helper, center, "aiguille_ligne", SOUTH_EAST);
        TestPlayer ground = fighter(helper, center, "aiguille_sol", NORTH_WEST);
        TestPlayer air = fighter(helper, center, "aiguille_air", new Vec3(0, 0, 10));
        TestPlayer corner = fighter(helper, center, "aiguille_coin", new Vec3(-18.4, 0, 0));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        List<TestPlayer> players = List.of(onLine, ground, air, corner);
        Runnable cleanUp = cleanUp(helper, center, players, devourer);
        List<Hit> hits = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(WellErosion.ringAt(center, corner.position()) == 18 && Math.abs(WellLayout.flat(center, corner.position()) - 18.4) < 1e-6,
                    "au coin exterieur de l'anneau 18");
            listen(devourer, hits);
        });
        long[] start = {-1};
        float[] angle0 = {0};
        DialHand[] hand = new DialHand[1];
        int turnEnd = DevourerMemories.HAND_WARNING + DevourerMemories.HAND_PERIOD;
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long now = level.getGameTime();
            if (start[0] < 0) {
                if (helper.getTick() >= 2) {
                    helper.assertTrue(devourer.targets().size() == 4, "les quatre joueurs sont vises : " + devourer.targets());
                    devourer.memories().start(Memory.HAND);
                    start[0] = now;
                    hand[0] = ghostHand(level, center);
                    helper.assertTrue(hand[0] != null, "une aiguille fantome est dans le niveau");
                    helper.assertTrue(hand[0].length() == DevourerMemories.HAND_REACH && hand[0].period() == 0, "19,5 blocs, immobile");
                    helper.assertTrue(hand[0].position().distanceTo(DialLayout.at(center, 0, 0)) < 1e-6, "au centre, au niveau ou l'on se tient");
                    angle0[0] = hand[0].angleAt(now);
                    onLine.moveTo(DialLayout.at(center, angle0[0], 10));
                    ground.moveTo(DialLayout.at(center, angle0[0] + Mth.PI, 10));
                    air.moveTo(DialLayout.at(center, angle0[0] + Mth.HALF_PI, 10).add(0, 1, 0));
                    air.setOnGround(false);
                }
                return;
            }
            long age = now - start[0];
            if (age < DevourerMemories.HAND_WARNING) {
                helper.assertTrue(hand[0].period() == 0 && gap(hand[0].angleAt(now), angle0[0]) < 1e-6,
                        "elle ne bouge pas pendant l'annonce (" + age + " ticks) : " + hand[0].angleAt(now));
                helper.assertTrue(hits.isEmpty(), "elle ne touche personne pendant l'annonce, meme sur sa ligne : " + hits);
                return;
            }
            if (age < turnEnd) {
                helper.assertTrue(!hand[0].isRemoved() && hand[0].period() == DevourerMemories.HAND_PERIOD, "elle tourne, un tour en HAND_PERIOD ticks");
                return;
            }
            if (age == turnEnd) {
                return;
            }
            cleanUp.run();
            for (TestPlayer swept : List.of(onLine, ground, corner)) {
                List<Hit> struck = hits(hits, swept, StarDevourer.Strike.HAND);
                helper.assertTrue(struck.size() == 1 && share(struck.get(0), DevourerMemories.HAND_SHARE),
                        swept.getGameProfile().getName() + " : un coup de HAND_SHARE pendant le tour : " + struck);
                helper.assertTrue(struck.get(0).tick() >= start[0] + DevourerMemories.HAND_WARNING, "apres l'annonce : " + struck);
            }
            helper.assertTrue(hits(hits, air, StarDevourer.Strike.HAND).isEmpty(), "1 bloc en l'air, il l'a sautee : " + hits);
            helper.assertTrue(hand[0].isRemoved(), "apres son tour, l'aiguille est partie");
            helper.assertFalse(devourer.memories().busy(), "l'aiguille est finie");
            helper.succeed();
        }));
        deadline(helper, cleanUp, 220, () -> "le tour de l'aiguille aurait du finir avant le tick 220 : " + hits);
    }

    /**
     * L'aiguille fantome est au Devoreur : elle n'est jamais sauvee ; il la rend ({@code release}), elle disparait au tick suivant et le
     * souvenir s'arrete ; une autre disparait au tick suivant le retrait du Devoreur.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_hand_owner", timeoutTicks = 40)
    public static void ghostHandBelongsToDevourer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(), devourer);
        DialHand[] first = new DialHand[1];
        DialHand[] second = new DialHand[1];
        orCleanUp(cleanUp, () -> devourer.setClock(StarDevourer.AWAKEN_TICKS));
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            devourer.memories().start(Memory.HAND);
            first[0] = ghostHand(level, center);
            helper.assertTrue(first[0] != null && level.getEntity(first[0].getUUID()) == first[0], "l'aiguille fantome est dans le niveau");
            helper.assertTrue(first[0].isGhost() && devourer.owns(first[0].getUUID()), "fantome, et a lui");
            helper.assertFalse(first[0].shouldBeSaved(), "elle n'est jamais sauvee");
            devourer.release(first[0]);
        }));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> helper.assertTrue(first[0].isRemoved(), "rendue, elle a disparu au tick suivant")));
        helper.runAfterDelay(5, () -> orCleanUp(cleanUp, () -> {
            helper.assertFalse(devourer.memories().busy(), "sans son aiguille, le souvenir s'arrete");
            devourer.memories().start(Memory.HAND);
            second[0] = ghostHand(level, center);
            helper.assertTrue(second[0] != null && second[0] != first[0] && devourer.owns(second[0].getUUID()), "une autre, a lui");
            devourer.discard();
        }));
        helper.runAfterDelay(6, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(second[0].isRemoved(), "son Devoreur retire, l'aiguille a disparu au tick suivant");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Au repos puis a sa mort, l'aiguille fantome du souvenir en cours est retiree sur-le-champ, et le souvenir s'arrete. */
    @GameTest(template = "empty7", batch = "devourer_memory_hand_end", timeoutTicks = 40)
    public static void ghostHandGoesAtRestAndDeath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(), devourer);
        orCleanUp(cleanUp, () -> devourer.setClock(StarDevourer.AWAKEN_TICKS));
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            devourer.memories().start(Memory.HAND);
            DialHand hand = ghostHand(level, center);
            helper.assertTrue(hand != null && devourer.memories().busy(), "l'aiguille fantome est levee");
            devourer.startRest();
            helper.assertTrue(devourer.isResting(), "il est au repos");
            helper.assertTrue(hand.isRemoved(), "au repos, l'aiguille est retiree sur-le-champ");
            helper.assertFalse(devourer.memories().busy(), "au repos, le souvenir s'arrete");
        }));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            devourer.memories().start(Memory.HAND);
            DialHand hand = ghostHand(level, center);
            helper.assertTrue(hand != null && devourer.memories().busy(), "une autre aiguille fantome est levee");
            devourer.kill();
            helper.assertTrue(devourer.isDeadOrDying(), "il meurt");
            helper.assertTrue(hand.isRemoved(), "a sa mort, l'aiguille est retiree sur-le-champ");
            helper.assertFalse(devourer.memories().busy(), "a sa mort, le souvenir s'arrete");
            cleanUp.run();
            helper.succeed();
        }));
    }

    // ------------------------------------------------------------------------------------------------ les attentes

    /**
     * En 1 200 ticks de seconde phase, aucune devoration ne commence pendant un souvenir, ni l'inverse, et les deux ne sont jamais en cours
     * ensemble. Les rythmes de 100 et 120 ticks se croisent : un souvenir attend la fin d'une devoration, et une devoration celle d'un
     * souvenir.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_overlap", timeoutTicks = 1300)
    public static void memoryAndDevourNeverOverlap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "souvenir_devore", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Long> memories = new ArrayList<>();
        List<Long> devours = new ArrayList<>();
        List<String> clashes = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            listen(devourer, hits);
            devourer.setHealth(devourer.getMaxHealth() * 0.5f);
            // les ecouteurs notent sans lever d'erreur : ils sont appeles pendant le tick du Devoreur
            DevourerMemories.onMemory = memory -> {
                memories.add(level.getGameTime());
                if (devourer.moves().busy()) {
                    clashes.add(memory + " commence pendant une devoration, au tick " + level.getGameTime());
                }
            };
            devourer.onGesture(event -> {
                if (event == StarDevourer.EVENT_DEVOUR) {
                    devours.add(level.getGameTime());
                    if (devourer.memories().busy()) {
                        clashes.add("une devoration commence pendant un souvenir, au tick " + level.getGameTime());
                    }
                }
            });
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.SECOND || helper.getTick() == 0, "seconde phase");
            if (devourer.moves().busy() && devourer.memories().busy()) {
                clashes.add("les deux en cours au tick " + level.getGameTime());
            }
            if (helper.getTick() < 1200) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(clashes.isEmpty(), "jamais ensemble : " + clashes);
            helper.assertTrue(memories.size() >= 4 && devours.size() >= 3, "des souvenirs " + memories + " et des devorations " + devours);
            boolean memoryWaited = false;
            for (int i = 1; i < memories.size(); i++) {
                memoryWaited |= memories.get(i) - memories.get(i - 1) > DevourerMemories.EVERY;
            }
            boolean devourWaited = false;
            for (int i = 1; i < devours.size(); i++) {
                devourWaited |= devours.get(i) - devours.get(i - 1) > DevourerMoves.DEVOUR_EVERY;
            }
            helper.assertTrue(memoryWaited, "un souvenir a attendu la fin d'une devoration : " + memories + ", devorations " + devours);
            helper.assertTrue(devourWaited, "une devoration a attendu la fin d'un souvenir : " + devours + ", souvenirs " + memories);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 1280, () -> "1 200 ticks de seconde phase attendus avant le tick 1280 : " + clashes);
    }

    /** Une attaque commence : son heure de jeu et ce qu'elle est (la devoration, ou le souvenir). */
    private record Attack(long tick, String what) {}

    /**
     * L'enchainement : l'aiguille fantome lancee a la main au tick 20 dure {@code HAND_WARNING + HAND_PERIOD} ticks ; a sa fin, la devoration
     * et le souvenir suivant sont dus tous les deux. L'un part {@code CHAIN_GAP} ticks apres la fin (au plus un de plus), jamais avant ; a
     * sa fin, l'autre, toujours du, part de meme : ils viennent a tour de role, la devoration d'abord (elle n'a pas encore joue).
     */
    @GameTest(template = "empty7", batch = "devourer_chain", timeoutTicks = 400)
    public static void attacksChainWithinAGap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer player = fighter(helper, center, "enchainement", SOUTH_EAST);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(player), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Attack> attacks = new ArrayList<>();
        List<Long> ends = new ArrayList<>();
        orCleanUp(cleanUp, () -> {
            listen(devourer, hits);
            devourer.setHealth(devourer.getMaxHealth() * 0.5f);
            devourer.onGesture(event -> {
                if (event == StarDevourer.EVENT_DEVOUR) {
                    attacks.add(new Attack(level.getGameTime(), "devoration"));
                } else if (event >= StarDevourer.EVENT_MEMORY && event < StarDevourer.EVENT_MEMORY + Memory.values().length) {
                    attacks.add(new Attack(level.getGameTime(), Memory.values()[event - StarDevourer.EVENT_MEMORY].name()));
                }
            });
        });
        int forcedAt = 20;
        boolean[] busy = {false};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            player.setHealth(player.getMaxHealth());
            if (helper.getTick() < forcedAt) {
                helper.assertTrue(attacks.isEmpty(), "rien avant l'aiguille : " + attacks);
                return;
            }
            if (helper.getTick() == forcedAt) {
                devourer.memories().start(Memory.HAND);
                helper.assertTrue(devourer.memories().busy(), "l'aiguille est lancee");
            }
            // la fin d'une attaque : la garde, prise au tick d'avant, est libre
            boolean now = devourer.attackBusy();
            if (busy[0] && !now) {
                ends.add(level.getGameTime());
            }
            busy[0] = now;
            if (attacks.size() < 3) {
                return;
            }
            cleanUp.run();
            helper.assertTrue(attacks.get(0).what().equals(Memory.HAND.name()), "d'abord l'aiguille : " + attacks);
            helper.assertTrue(ends.size() >= 2, "deux fins : " + ends + ", attaques " + attacks);
            for (int i = 0; i < 2; i++) {
                long gap = attacks.get(i + 1).tick() - ends.get(i);
                helper.assertTrue(gap >= StarDevourer.CHAIN_GAP && gap <= StarDevourer.CHAIN_GAP + 1,
                        "l'attaque due part " + StarDevourer.CHAIN_GAP + " ticks apres la fin de la precedente, pas " + gap + " : " + attacks
                                + ", fins " + ends);
            }
            helper.assertTrue(attacks.get(1).what().equals("devoration") && attacks.get(2).what().equals(Memory.LANCES.name()),
                    "a tour de role : la devoration, puis le souvenir suivant : " + attacks);
            helper.succeed();
        }));
        deadline(helper, cleanUp, 380, () -> "trois attaques attendues avant le tick 380 : " + attacks + ", fins " + ends);
    }

    /**
     * Un creatif tout pres d'un joueur en survie, seul vise : dans son cercle, sur la ligne de la plongee (qui passe par le joueur en survie et
     * le centre), a decouvert pour la supernova, et sur le passage de l'aiguille. Il ne perd rien et n'est jamais frappe ; le joueur en survie
     * l'est par chaque souvenir.
     */
    @GameTest(template = "empty7", batch = "devourer_memory_creative", timeoutTicks = 420)
    public static void memorySparesCreative(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = well(helper);
        TestPlayer fighter = fighter(helper, center, "souvenir_survie", NORTH_WEST);
        // sur la meme diagonale, 0,85 bloc plus loin : dans le cercle, sur la ligne, a decouvert
        TestPlayer creative = fighter(helper, center, "souvenir_creatif", new Vec3(-7.6, 0, -7.6));
        creative.setGameMode(GameType.CREATIVE);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = cleanUp(helper, center, List.of(fighter, creative), devourer);
        List<Hit> hits = new ArrayList<>();
        List<Memory> played = new ArrayList<>();
        float health = creative.getHealth();
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(BossCover.coverOnSight(level, devourer.maw(), creative.getEyePosition()).isEmpty(), "le creatif est a decouvert");
            listen(devourer, hits);
            DevourerMemories.onMemory = played::add;
        });
        List<Memory> all = List.of(Memory.values());
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            fighter.setHealth(fighter.getMaxHealth());
            if (helper.getTick() < 2 || devourer.memories().busy()) {
                return;
            }
            if (played.size() < all.size()) {
                helper.assertTrue(devourer.targets().equals(List.of(fighter)), "seul le joueur en survie est vise : " + devourer.targets());
                devourer.memories().start(all.get(played.size()));
                return;
            }
            cleanUp.run();
            helper.assertTrue(played.equals(all), "les quatre souvenirs ont joue : " + played);
            helper.assertTrue(hits.stream().noneMatch(hit -> hit.player() == creative), "le creatif n'est jamais frappe : " + hits);
            helper.assertTrue(creative.getHealth() == health, "il ne perd rien : " + creative.getHealth());
            for (StarDevourer.Strike kind : List.of(StarDevourer.Strike.LANCE, StarDevourer.Strike.DIVE, StarDevourer.Strike.SUPERNOVA,
                    StarDevourer.Strike.HAND)) {
                helper.assertFalse(hits(hits, fighter, kind).isEmpty(), "le joueur en survie, a cote, est frappe par " + kind + " : " + hits);
            }
            helper.succeed();
        }));
        deadline(helper, cleanUp, 400, () -> "les quatre souvenirs auraient du finir avant le tick 400 : " + played);
    }
}
