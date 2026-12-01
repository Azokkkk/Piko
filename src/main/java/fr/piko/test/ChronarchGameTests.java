package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.ChronarchTestKit.axis;
import static fr.piko.test.ChronarchTestKit.build;
import static fr.piko.test.ChronarchTestKit.center;
import static fr.piko.test.ChronarchTestKit.chronarch;
import static fr.piko.test.ChronarchTestKit.clear;
import static fr.piko.test.ChronarchTestKit.flat;

import fr.piko.Piko;
import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.HourMarkBlock;
import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.stellaria.boss.ArenaGuard;
import fr.piko.stellaria.boss.chronarch.Chronarch;
import fr.piko.stellaria.boss.chronarch.ChronarchRewind;
import fr.piko.stellaria.boss.chronarch.DialSummon;
import fr.piko.stellaria.boss.chronarch.StarWinderItem;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le Chronarque : ses valeurs, le remontoir des astres qui l'invoque sur le socle du Cadran, sa marche, l'arene gardee, l'horloge de
 * minuit et sa barre, le repos, sa recompense (le trophee, la relique Contretemps) et son progres. Le niveau de test n'est pas Stellaria :
 * on pose le Cadran par sa fonction de pose, tres haut au-dessus du test, et on dit {@code inStellaria} au remontoir. Chaque test a son
 * propre {@code batch}.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChronarchGameTests {
    /**
     * 4 500 PV, armure 18, resiste au feu, sans gravite ni collision, 1,6 x 3,5 ; ses points d'attache, ses constantes, ses gestes ; sa phase
     * et son horloge, sauvees ; ses aides, jamais sauvees ; un coup qui porte s'annonce aux clients.
     */
    @GameTest(template = "empty7", batch = "chronarch_stats")
    public static void chronarchHasItsStats(GameTestHelper helper) {
        Chronarch chronarch = chronarch(helper);
        List<Byte> heard = new ArrayList<>();
        chronarch.onGesture(heard::add);
        try {
            helper.assertTrue(chronarch.getMaxHealth() == 4500 && chronarch.getHealth() == 4500,
                    "4 500 PV, pas " + chronarch.getHealth() + " sur " + chronarch.getMaxHealth());
            helper.assertTrue(chronarch.getArmorValue() == 18, "armure 18, pas " + chronarch.getArmorValue());
            helper.assertTrue(chronarch.getAttributeValue(Attributes.FOLLOW_RANGE) == 48, "portee de suivi 48");
            helper.assertTrue(chronarch.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "insensible au recul");
            helper.assertTrue(chronarch.fireImmune(), "il resiste au feu");
            helper.assertTrue(chronarch.isNoGravity() && chronarch.noPhysics, "sans gravite ni collision");
            helper.assertFalse(chronarch.isPushable(), "rien ne le pousse");
            helper.assertTrue(chronarch.getBbWidth() == 2.6f && chronarch.getBbHeight() == 2.2f && chronarch.getEyeHeight() == 0.65f,
                    "2,6 x 2,2 blocs, les yeux a 0,65 : " + chronarch.getBbWidth() + " x " + chronarch.getBbHeight() + ", "
                            + chronarch.getEyeHeight());
            BlockPos home = chronarch.home();
            helper.assertTrue(chronarch.center().equals(home.below()), "le centre est le bloc sous son point d'attache");
            helper.assertTrue(chronarch.arenaFloorY() == chronarch.center().getY(), "le sol de l'arene est le dessus du disque : " + chronarch.arenaFloorY());
            helper.assertTrue(chronarch.returnPoint().equals(DialLayout.returnPoint(chronarch.center())), "le point de retour est celui du Cadran");
            helper.assertTrue(Chronarch.ARENA_RADIUS == 20 && Chronarch.WALK_RADIUS == 18 && Chronarch.WALK_SPEED == 0.18 && Chronarch.REWARD_XP == 1500,
                    "rayon 20, marche a 18 blocs et 0,18 bloc par tick, 1 500 XP");
            helper.assertTrue(Chronarch.AWAKEN_TICKS == 40 && Chronarch.MIDNIGHT == 18_000 && Chronarch.MIDNIGHT_EVERY == 60
                    && Chronarch.MIDNIGHT_SHARE == 0.25f, "eveil 40 ticks, minuit a 18 000, toutes les 60 ticks, 25 %");
            helper.assertTrue(chronarch.music() == PikoSounds.MUSIC_CHRONARCH, "sa musique");
            helper.assertTrue(chronarch.rewardTable().equals(PikoBossRewards.CHRONARCH), "sa table de recompense");
            helper.assertTrue(ArenaGuard.guarded(helper.getLevel(), home.offset(5, 0, 0)), "il garde son arene");
            helper.assertTrue(List.of(Chronarch.EVENT_AWAKEN, Chronarch.EVENT_PENDULUM, Chronarch.EVENT_CHIME, Chronarch.EVENT_STASIS,
                            Chronarch.EVENT_REWIND, Chronarch.EVENT_DERAIL, Chronarch.EVENT_HURT)
                    .equals(List.of((byte) 70, (byte) 71, (byte) 72, (byte) 73, (byte) 74, (byte) 75, (byte) 76)), "les gestes de 70 a 76");

            helper.assertTrue(Chronarch.phaseFor(1f) == Chronarch.Phase.FIRST && Chronarch.phaseFor(0.51f) == Chronarch.Phase.FIRST,
                    "au-dessus de 50 % : premiere phase");
            helper.assertTrue(Chronarch.phaseFor(0.5f) == Chronarch.Phase.SECOND && Chronarch.phaseFor(0.21f) == Chronarch.Phase.SECOND,
                    "de 50 a 20 % : seconde phase");
            helper.assertTrue(Chronarch.phaseFor(0.2f) == Chronarch.Phase.LAST && Chronarch.phaseFor(0f) == Chronarch.Phase.LAST,
                    "20 % et moins : derniere phase");
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST, "il commence en premiere phase, pas " + chronarch.phase());
            helper.assertTrue(chronarch.clock() == 0, "son horloge part de zero, pas " + chronarch.clock());

            Entity aid = EntityType.MARKER.create(helper.getLevel());
            helper.assertFalse(chronarch.owns(aid.getUUID()), "une entite inconnue n'est pas a lui");
            chronarch.adopt(aid);
            helper.assertTrue(chronarch.owns(aid.getUUID()), "l'aide adoptee est a lui");

            chronarch.setPhase(Chronarch.Phase.LAST);
            chronarch.setClock(1234);
            CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
            helper.assertTrue("last".equals(saved.getString("phase")), "la phase est sauvee en minuscules : " + saved.getString("phase"));
            helper.assertTrue(saved.getInt("clock") == 1234, "l'horloge est sauvee : " + saved.getInt("clock"));
            Chronarch copy = PikoEntities.CHRONARCH.get().create(helper.getLevel());
            copy.load(saved);
            helper.assertTrue(copy.phase() == Chronarch.Phase.LAST && copy.clock() == 1234, "phase et horloge relues : " + copy.phase() + ", " + copy.clock());
            helper.assertTrue(copy.home().equals(home), "le point d'attache est relu");
            helper.assertFalse(copy.owns(aid.getUUID()), "les aides ne sont jamais sauvees");
            chronarch.release(aid);
            helper.assertFalse(chronarch.owns(aid.getUUID()), "l'aide rendue n'est plus a lui");

            helper.assertTrue(chronarch.hurt(hit(helper, near(helper, chronarch, "chronarque_coup", 3)), 10), "le coup porte");
            helper.assertTrue(heard.contains(Chronarch.EVENT_HURT), "un coup qui porte s'annonce aux clients : " + heard);
        } finally {
            chronarch.discard();
        }
        helper.succeed();
    }

    /**
     * Les gestes 70 a 76 lancent leur animation : l'eveil, le balancier, la sonnerie, la stase, le rembobinage, le dereglement et le coup
     * recu. Le balancier, la sonnerie et la stase se remplacent ; le rembobinage arrete les gestes ; le dereglement arrete le rembobinage ;
     * le coup recu s'ajoute. Les durees du rembobinage et du dereglement sont celles de la canalisation et de l'epuisement.
     */
    @GameTest(template = "empty7", batch = "chronarch_gestures")
    public static void chronarchGesturesStartTheirAnimations(GameTestHelper helper) {
        Chronarch chronarch = PikoEntities.CHRONARCH.get().create(helper.getLevel());
        helper.assertTrue(chronarch != null, "un Chronarque se cree");
        List<AnimationState> all = List.of(chronarch.awakenAnimation, chronarch.pendulumAnimation, chronarch.chimeAnimation,
                chronarch.stasisAnimation, chronarch.rewindAnimation, chronarch.derailAnimation, chronarch.hurtAnimation);
        helper.assertTrue(all.stream().noneMatch(AnimationState::isStarted), "aucune animation au depart");
        byte[] events = {Chronarch.EVENT_AWAKEN, Chronarch.EVENT_PENDULUM, Chronarch.EVENT_CHIME, Chronarch.EVENT_STASIS,
                Chronarch.EVENT_REWIND, Chronarch.EVENT_DERAIL, Chronarch.EVENT_HURT};
        for (int i = 0; i < events.length; i++) {
            chronarch.handleEntityEvent(events[i]);
            helper.assertTrue(all.get(i).isStarted(), "le geste " + events[i] + " lance son animation");
        }
        helper.assertTrue(chronarch.derailAnimation.isStarted() && chronarch.hurtAnimation.isStarted(), "le coup recu s'ajoute au dereglement");
        helper.assertFalse(chronarch.rewindAnimation.isStarted(), "le dereglement arrete le rembobinage");

        chronarch.handleEntityEvent(Chronarch.EVENT_PENDULUM);
        chronarch.handleEntityEvent(Chronarch.EVENT_CHIME);
        helper.assertTrue(chronarch.chimeAnimation.isStarted() && !chronarch.pendulumAnimation.isStarted(), "la sonnerie remplace le balancier");
        chronarch.handleEntityEvent(Chronarch.EVENT_STASIS);
        helper.assertTrue(chronarch.stasisAnimation.isStarted() && !chronarch.chimeAnimation.isStarted(), "la stase remplace la sonnerie");
        chronarch.handleEntityEvent(Chronarch.EVENT_REWIND);
        helper.assertTrue(chronarch.rewindAnimation.isStarted() && !chronarch.stasisAnimation.isStarted() && !chronarch.derailAnimation.isStarted(),
                "le rembobinage arrete les gestes et le dereglement");
        chronarch.handleEntityEvent(Chronarch.EVENT_AWAKEN);
        helper.assertTrue(chronarch.awakenAnimation.isStarted() && !chronarch.rewindAnimation.isStarted(), "l'eveil arrete tout le reste");

        helper.assertTrue(Chronarch.AWAKEN_MS == 2000 && Chronarch.PENDULUM_MS == 1500 && Chronarch.CHIME_MS == 1500
                && Chronarch.STASIS_MS == 1500 && Chronarch.HURT_MS == 400, "eveil 2 s, balancier, sonnerie et stase 1,5 s, coup 0,4 s");
        helper.assertTrue(Chronarch.REWIND_MS == ChronarchRewind.CHANNEL * 50L && Chronarch.DERAIL_MS == ChronarchRewind.DERAIL * 50L,
                "le rembobinage dure la canalisation, le dereglement l'epuisement");
        helper.succeed();
    }

    /** Un clic droit de {@code player} sur {@code pos}, le remontoir en main (au nombre de {@code count}), comme dans le jeu. */
    private static UseOnContext winderContext(ServerPlayer player, BlockPos pos, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.STAR_WINDER.get(), count));
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static List<Chronarch> chronarchsAround(ServerLevel level, BlockPos socle) {
        return level.getEntitiesOfClass(Chronarch.class, new AABB(socle).inflate(DialSummon.ALREADY_RANGE));
    }

    /** Hors de Stellaria (le niveau de test ne l'est pas), le remontoir reste dans la main et rien ne descend. */
    @GameTest(template = "empty", batch = "chronarch_winder_sky")
    public static void winderRefusedOutsideStellaria(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = DialLayout.socle(center);
        build(level, center);
        TestPlayer player = new TestPlayer(level, "remontoir_ciel");
        boolean arena = DialSummon.checkArena(level, socle);
        DialSummon.Refusal refusal = DialSummon.check(level, player, socle);
        InteractionResult result = StarWinderItem.invoke(winderContext(player, socle, 1), false);
        boolean kept = player.getMainHandItem().is(PikoItems.STAR_WINDER.get()) && player.getMainHandItem().getCount() == 1;
        boolean quiet = chronarchsAround(level, socle).isEmpty();
        clear(level, center);
        helper.assertTrue(arena, "le Cadran pose : une arene valide");
        helper.assertTrue(refusal == DialSummon.Refusal.NOT_STELLARIA, "hors de Stellaria : refus NOT_STELLARIA, pas " + refusal);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "le remontoir reste, pas " + player.getMainHandItem());
        helper.assertTrue(quiet, "aucun Chronarque ne descend");
        helper.assertTrue(DialSummon.Refusal.NOT_ARENA.key().equals("message.piko.boss.chronarch.not_arena"), "la cle du message : " + DialSummon.Refusal.NOT_ARENA.key());
        helper.succeed();
    }

    /** Une machine (faux joueur) ne remonte rien, meme sur un Cadran parfait : refus MACHINE, le remontoir reste. */
    @GameTest(template = "empty", batch = "chronarch_winder_machine")
    public static void winderRefusedForMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = DialLayout.socle(center);
        build(level, center);
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "remontoir_machine", GameType.SURVIVAL);
        DialSummon.Refusal refusal = DialSummon.check(level, machine, socle, true);
        InteractionResult result = StarWinderItem.invoke(winderContext(machine, socle, 1), true);
        boolean kept = machine.getMainHandItem().is(PikoItems.STAR_WINDER.get()) && machine.getMainHandItem().getCount() == 1;
        boolean quiet = chronarchsAround(level, socle).isEmpty();
        clear(level, center);
        helper.assertTrue(refusal == DialSummon.Refusal.MACHINE, "une machine : refus MACHINE, pas " + refusal);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "le remontoir reste, pas " + machine.getMainHandItem());
        helper.assertTrue(quiet, "aucun Chronarque ne descend");
        helper.succeed();
    }

    /** Un socle seul n'est pas un Cadran : il lui faut son sol et ses trois socles de sablier (sans celui du sud, plus d'arene). */
    @GameTest(template = "empty", batch = "chronarch_arena")
    public static void socleNeedsItsSockets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = DialLayout.socle(center);
        build(level, center);
        boolean whole = DialSummon.checkArena(level, socle);
        BlockPos south = DialLayout.sockets(center).get(1);
        BlockState socket = level.getBlockState(south);
        level.setBlock(south, Blocks.AIR.defaultBlockState(), 3);
        boolean withoutSouth = DialSummon.checkArena(level, socle);
        level.setBlock(south, socket, 3);
        boolean restored = DialSummon.checkArena(level, socle);
        BlockState floor = level.getBlockState(socle.below());
        level.setBlock(socle.below(), Blocks.AIR.defaultBlockState(), 3);
        boolean withoutFloor = DialSummon.checkArena(level, socle);
        level.setBlock(socle.below(), floor, 3);
        level.setBlock(socle, Blocks.STONE.defaultBlockState(), 3);
        boolean withoutSocle = DialSummon.checkArena(level, socle);
        clear(level, center);
        helper.assertTrue(south.equals(center.offset(0, 1, 14)), "le socle de sablier du sud, a 180 degres : " + south);
        helper.assertTrue(socket.is(PikoBlocks.HOURGLASS_SOCKET.get()), "un socle de sablier au sud : " + socket);
        helper.assertTrue(whole, "le Cadran entier est une arene");
        helper.assertFalse(withoutSouth, "sans le socle de sablier du sud : pas une arene");
        helper.assertTrue(restored, "le socle de sablier revenu : une arene");
        helper.assertFalse(withoutFloor, "sans sol sous le socle : pas une arene");
        helper.assertFalse(withoutSocle, "sans le socle du cadran (de la pierre) : pas une arene");
        helper.succeed();
    }

    /**
     * Le clic jusqu'au bout, comme dans Stellaria : le Chronarque descend au centre du Cadran, au niveau ou l'on se tient (centre + (0, 1, 0)),
     * chez lui, au plein de ses PV, et le remontoir se consomme (un sur deux).
     */
    @GameTest(template = "empty", batch = "chronarch_summon", timeoutTicks = 60)
    public static void winderSummonsAndIsConsumed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = DialLayout.socle(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "remontoir_clic");
            // les chunks a 48 blocs du socle ne sont pas tous charges ici : on dit que leurs entites le sont
            DialSummon.Refusal refusal = DialSummon.check(level, player, socle, true, chunk -> true);
            InteractionResult result = StarWinderItem.invoke(winderContext(player, socle, 2), true, chunk -> true);
            List<Chronarch> risen = chronarchsAround(level, socle);
            boolean oneRisen = risen.size() == 1 && risen.get(0).isAlive();
            Chronarch chronarch = oneRisen ? risen.get(0) : null;
            Vec3 expected = Vec3.atBottomCenterOf(center.above());
            Vec3 where = chronarch == null ? Vec3.ZERO : chronarch.position();
            helper.assertTrue(refusal == null, "un Cadran valide, un vrai joueur, aucun Chronarque : rien ne s'y oppose, pas " + refusal);
            helper.assertTrue(result == InteractionResult.CONSUME, "le clic est accepte, pas " + result);
            helper.assertTrue(oneRisen, "un Chronarque, et un seul, descend : " + risen.size());
            helper.assertTrue(where.distanceTo(expected) < 0.01, "il descend a centre + (0, 1, 0) : " + expected + ", pas " + where);
            helper.assertTrue(chronarch.home().equals(center.above()) && chronarch.center().equals(center),
                    "chez lui un bloc au-dessus du centre : " + chronarch.home());
            helper.assertTrue(chronarch.getHealth() == 4500 && chronarch.getMaxHealth() == 4500,
                    "4 500 PV sur 4 500 pour un joueur seul, pas " + chronarch.getHealth() + " sur " + chronarch.getMaxHealth());
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST && chronarch.clock() == 0, "premiere phase, horloge a zero");
            helper.assertTrue(player.getMainHandItem().is(PikoItems.STAR_WINDER.get()) && player.getMainHandItem().getCount() == 1,
                    "un remontoir sur deux est consomme, pas " + player.getMainHandItem());
        } finally {
            chronarchsAround(level, socle).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /** Tant qu'un Chronarque vit a 48 blocs du socle, un second remontoir est refuse : ALREADY, et le remontoir reste. */
    @GameTest(template = "empty", batch = "chronarch_summon_twice", timeoutTicks = 60)
    public static void secondWinderRefusedWhileAlive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos socle = DialLayout.socle(center);
        build(level, center);
        TestPlayer player = new TestPlayer(level, "remontoir_deux");
        Chronarch chronarch = DialSummon.summon(level, socle);
        try {
            DialSummon.Refusal refusal = DialSummon.check(level, player, socle, true, chunk -> true);
            InteractionResult result = StarWinderItem.invoke(winderContext(player, socle, 1), true, chunk -> true);
            boolean kept = player.getMainHandItem().getCount() == 1;
            helper.assertTrue(chronarch.isAlive(), "le premier Chronarque est descendu");
            helper.assertTrue(refusal == DialSummon.Refusal.ALREADY, "un Chronarque vivant : refus ALREADY, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL && kept, "le clic est refuse et le remontoir reste : " + result);
            helper.assertTrue(chronarchsAround(level, socle).size() == 1, "toujours un seul Chronarque");
        } finally {
            chronarch.discard();
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Il marche vers un joueur a 25 blocs du centre, debout sur le disque prolonge : rien pendant l'eveil, puis en 200 ticks il s'en approche,
     * mais toujours a 18 blocs du centre ou moins, et toujours au niveau ou l'on se tient ; il regarde ou il va. Les chunks autour sont forces :
     * un chunk que le niveau n'anime pas le figerait.
     */
    @GameTest(template = "empty", batch = "chronarch_walk", timeoutTicks = 260)
    public static void chronarchWalksOnTheDial(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        // le disque prolonge vers l'est, jusque sous le joueur
        for (int dx = DialLayout.RADIUS + 1; dx <= 25; dx++) {
            level.setBlock(center.east(dx), PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState(), 2);
        }
        Vec3 axis = axis(center);
        TestPlayer player = fighterAt(helper, "Promeneur", axis.add(25, 0, 0));
        Chronarch chronarch = DialSummon.summon(level, DialLayout.socle(center));
        Runnable cleanUp = () -> {
            player.leave();
            chronarch.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        double start = flat(chronarch.position(), player.position());
        double[] farthest = {0}, offLevel = {0};
        helper.onEachTick(() -> {
            Vec3 now = chronarch.position();
            farthest[0] = Math.max(farthest[0], flat(now, axis));
            offLevel[0] = Math.max(offLevel[0], Math.abs(now.y - axis.y));
        });
        helper.runAfterDelay(30, () -> orCleanUp(cleanUp, () -> helper.assertTrue(flat(chronarch.position(), axis) < 0.01,
                "il ne marche pas pendant l'eveil, il est a " + flat(chronarch.position(), axis) + " blocs du centre")));
        helper.runAfterDelay(200, () -> {
            boolean alive = chronarch.isAlive();
            double gap = flat(chronarch.position(), player.position());
            float facing = Mth.wrapDegrees(chronarch.getYRot() + 90);
            cleanUp.run();
            helper.assertTrue(alive, "il vit toujours");
            helper.assertTrue(start > 24.9, "le joueur part a 25 blocs, pas " + start);
            helper.assertTrue(gap <= 25 - Chronarch.WALK_RADIUS + 0.5, "il s'approche du joueur jusqu'au bord de sa marche : encore " + gap + " blocs");
            helper.assertTrue(farthest[0] <= Chronarch.WALK_RADIUS + 0.001, "a plus de 18 blocs du centre : " + farthest[0]);
            helper.assertTrue(offLevel[0] < 0.01, "il quitte le niveau ou l'on se tient de " + offLevel[0] + " bloc");
            helper.assertTrue(Math.abs(facing) < 5, "il regarde vers le joueur, a l'est : ecart " + facing + " degres");
            helper.succeed();
        });
    }

    /**
     * Pendant le combat, l'arene est gardee : un joueur en survie ne casse rien a 10 blocs du centre, mais casse a 30 ; un objet tombe 20
     * blocs sous le disque revient au point de retour (au plus tard au 2e passage de la garde).
     */
    @GameTest(template = "empty", batch = "chronarch_guard", timeoutTicks = 100)
    public static void dialArenaIsGuarded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        Chronarch chronarch = DialSummon.summon(level, DialLayout.socle(center));
        TestPlayer player = new TestPlayer(level, "cadran_garde");
        player.setGameMode(GameType.SURVIVAL);
        ItemEntity fallen = new ItemEntity(level, center.getX() + 5.5, center.getY() - 20, center.getZ() + 0.5, new ItemStack(Items.DIAMOND));
        Runnable cleanUp = () -> {
            fallen.discard();
            chronarch.discard();
            clear(level, center);
        };
        orCleanUp(cleanUp, () -> {
            BlockEvent.BreakEvent near = new BlockEvent.BreakEvent(level, center.offset(10, 1, 0), Blocks.STONE.defaultBlockState(), player);
            NeoForge.EVENT_BUS.post(near);
            BlockEvent.BreakEvent far = new BlockEvent.BreakEvent(level, center.offset(30, 1, 0), Blocks.STONE.defaultBlockState(), player);
            NeoForge.EVENT_BUS.post(far);
            helper.assertFalse(chronarch.isResting(), "au combat");
            helper.assertTrue(near.isCanceled(), "a 10 blocs du centre, la casse est annulee");
            helper.assertFalse(far.isCanceled(), "a 30 blocs, la casse passe");
            fallen.setNoGravity(true);
            fallen.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(fallen);
        });
        Vec3 target = Vec3.atBottomCenterOf(DialLayout.returnPoint(center));
        int[] ticks = {0};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            ticks[0]++;
            if (fallen.position().distanceTo(target) < 0.01) {
                helper.assertTrue(fallen.getDeltaMovement().equals(Vec3.ZERO), "sans elan");
                cleanUp.run();
                helper.succeed();
            } else if (ticks[0] >= 2 * 20 + 5) {
                throw new GameTestAssertException("l'objet tombe n'est pas au point de retour " + target + " apres " + ticks[0] + " ticks, il est en "
                        + fallen.position());
            }
        }));
    }

    private static TranslatableContents contents(GameTestHelper helper, Component name) {
        if (!(name.getContents() instanceof TranslatableContents contents)) {
            throw new GameTestAssertException("le nom de la barre est une traduction, pas " + name);
        }
        return contents;
    }

    /** La barre montre le temps avant minuit, en minutes et secondes : « Le Chronarque — 15:00 » au debut, puis « — minuit ». */
    @GameTest(template = "empty7", batch = "chronarch_bar")
    public static void barShowsTimeBeforeMidnight(GameTestHelper helper) {
        helper.assertTrue("15:00".equals(Chronarch.clock(18_000)), "18 000 ticks : 15:00, pas " + Chronarch.clock(18_000));
        helper.assertTrue("01:18".equals(Chronarch.clock(1_560)), "1 560 ticks : 01:18, pas " + Chronarch.clock(1_560));
        helper.assertTrue("00:00".equals(Chronarch.clock(0)), "0 tick : 00:00, pas " + Chronarch.clock(0));
        Chronarch chronarch = chronarch(helper);
        try {
            String name = chronarch.getDisplayName().getString();
            TranslatableContents start = contents(helper, chronarch.barName());
            helper.assertTrue("bossbar.piko.chronarch".equals(start.getKey()), "la cle de la barre : " + start.getKey());
            helper.assertTrue(start.getArgs().length == 2 && start.getArgs()[0] instanceof Component shown && shown.getString().equals(name),
                    "le nom du Chronarque en premier : " + java.util.Arrays.toString(start.getArgs()));
            helper.assertTrue("15:00".equals(start.getArgs()[1]), "15:00 au debut, pas " + start.getArgs()[1]);
            chronarch.setClock(Chronarch.MIDNIGHT - 1_560);
            TranslatableContents late = contents(helper, chronarch.barName());
            helper.assertTrue("bossbar.piko.chronarch".equals(late.getKey()) && "01:18".equals(late.getArgs()[1]),
                    "a 1 560 ticks de minuit : 01:18, pas " + late.getArgs()[1]);
            chronarch.setClock(Chronarch.MIDNIGHT);
            TranslatableContents midnight = contents(helper, chronarch.barName());
            helper.assertTrue("bossbar.piko.chronarch.midnight".equals(midnight.getKey()), "apres minuit : " + midnight.getKey());
            helper.assertTrue(midnight.getArgs().length == 1 && midnight.getArgs()[0] instanceof Component shown && shown.getString().equals(name),
                    "le nom du Chronarque, seul : " + java.util.Arrays.toString(midnight.getArgs()));
        } finally {
            chronarch.discard();
        }
        helper.succeed();
    }

    /**
     * Un tick avant minuit : minuit sonne, les douze marques s'allument, et un joueur a 15 blocs du Chronarque, sur le Cadran, perd 25 % de
     * ses PV max, meme en netherite ; une seule fois en 61 ticks (la suivante tombe 60 ticks apres la premiere).
     */
    @GameTest(template = "empty", batch = "chronarch_midnight", timeoutTicks = 120)
    public static void midnightStrikesWholeDial(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        Chronarch chronarch = DialSummon.summon(level, DialLayout.socle(center));
        TestPlayer player = sturdy(fighterAt(helper, "Minuit", new Vec3(chronarch.getX() + 15, chronarch.getY(), chronarch.getZ())));
        Runnable cleanUp = () -> {
            player.leave();
            chronarch.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        orCleanUp(cleanUp, () -> {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            for (int hour = 0; hour < 12; hour++) {
                helper.assertFalse(level.getBlockState(DialLayout.hourMark(center, hour)).getValue(HourMarkBlock.LIT), "les marques sont eteintes avant minuit");
            }
            chronarch.setClock(Chronarch.MIDNIGHT - 1);
        });
        helper.runAfterDelay(61, () -> {
            float health = player.getHealth();
            int lit = 0;
            for (int hour = 0; hour < 12; hour++) {
                BlockState mark = level.getBlockState(DialLayout.hourMark(center, hour));
                if (mark.is(PikoBlocks.HOUR_MARK.get()) && mark.getValue(HourMarkBlock.LIT)) {
                    lit++;
                }
            }
            cleanUp.run();
            helper.assertTrue(Math.abs(health - 750f) < 0.01f, "minuit : 25 % des PV max perdus, une fois, en netherite ; il reste " + health + " PV sur 1 000");
            helper.assertTrue(lit == 12, "les douze marques sont allumees, pas " + lit);
            helper.succeed();
        });
    }

    /**
     * Le repos remet l'horloge a zero et ne la fait pas tourner. Au repos, la phase suit les PV : a 30 % elle reste la seconde, et apres un
     * soin complet c'est la premiere.
     */
    @GameTest(template = "empty7", batch = "chronarch_rest", timeoutTicks = 40)
    public static void restResetsClock(GameTestHelper helper) {
        Chronarch chronarch = chronarch(helper);
        Runnable cleanUp = chronarch::discard;
        orCleanUp(cleanUp, () -> {
            chronarch.setClock(500);
            chronarch.startRest();
            helper.assertTrue(chronarch.isResting(), "au repos");
            helper.assertTrue(chronarch.clock() == 0, "le repos remet l'horloge a zero, pas " + chronarch.clock());
            chronarch.setPhase(Chronarch.Phase.SECOND);
            chronarch.setHealth(chronarch.getMaxHealth() * 0.3f);
            chronarch.startRest();
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.SECOND, "au repos a 30 % : seconde phase, pas " + chronarch.phase());
            chronarch.setHealth(chronarch.getMaxHealth());
        });
        helper.runAfterDelay(5, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(chronarch.isResting(), "toujours au repos");
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST, "soigne au repos : premiere phase, pas " + chronarch.phase());
            helper.assertTrue(chronarch.clock() == 0, "l'horloge ne tourne pas au repos : " + chronarch.clock());
            cleanUp.run();
            helper.succeed();
        }));
    }

    private static int count(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Sa recompense : un trophee, et la relique Contretemps a la premiere victoire (sans le progres piko:chronarch), puis une fois sur cinq. */
    @GameTest(template = "empty", batch = "chronarch_rewards")
    public static void firstVictoryGivesAfterstrike(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chronarch chronarch = PikoEntities.CHRONARCH.get().create(level);
        TestPlayer player = new TestPlayer(level, "chronarque_premier");
        helper.assertFalse(StellariaAdvancements.has(player, "chronarch"), "pas encore de progres");
        List<ItemStack> first = chronarch.rollRewards(player);
        helper.assertTrue(count(first, PikoItems.CHRONARCH_TROPHY.get()) == 1, "un trophee du Chronarque : " + first);
        helper.assertTrue(count(first, PikoItems.AFTERSTRIKE_RELIC.get()) == 1, "la relique Contretemps a la premiere victoire : " + first);
        helper.assertTrue(count(first, PikoItems.ETERNITY_COG.get()) == 2, "deux rouages d'eternite : " + first);
        helper.assertTrue(first.size() == 3, "rien d'autre : " + first);
        helper.assertTrue(Relics.item(Relic.AFTERSTRIKE) == PikoItems.AFTERSTRIKE_RELIC.get(), "c'est l'objet de la relique Contretemps");
        StellariaAdvancements.award(player, "chronarch");
        helper.assertTrue(StellariaAdvancements.has(player, "chronarch"), "le progres est accorde");
        helper.assertTrue(count(chronarch.withRelic(List.of(), player, Relics.item(Relic.AFTERSTRIKE), 0.19f), PikoItems.AFTERSTRIKE_RELIC.get()) == 1,
                "ensuite, un tirage a 0,19 la donne");
        helper.assertTrue(count(chronarch.withRelic(List.of(), player, Relics.item(Relic.AFTERSTRIKE), 0.21f), PikoItems.AFTERSTRIKE_RELIC.get()) == 0,
                "ensuite, un tirage a 0,21 ne la donne pas");
        helper.succeed();
    }

    /** Sa recompense contient 1 trophee, 2 rouages d'eternite et la relique Contretemps (premier passage), et rien d'autre. */
    @GameTest(template = "empty", batch = "chronarch_rewards")
    public static void chronarchGivesTwoCogs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Chronarch chronarch = PikoEntities.CHRONARCH.get().create(level);
        List<ItemStack> rewards = chronarch.rollRewards(new TestPlayer(level, "rouage"));
        helper.assertTrue(count(rewards, PikoItems.CHRONARCH_TROPHY.get()) == 1, "un trophee : " + rewards);
        helper.assertTrue(count(rewards, PikoItems.ETERNITY_COG.get()) == 2, "deux rouages d'eternite : " + rewards);
        helper.assertTrue(count(rewards, PikoItems.AFTERSTRIKE_RELIC.get()) == 1, "la relique Contretemps : " + rewards);
        helper.assertTrue(rewards.size() == 3, "rien d'autre : " + rewards);
        helper.succeed();
    }

    /** Le progres piko:chronarch est charge, fils de piko:dying_star. */
    @GameTest(template = "empty", batch = "chronarch_advancement")
    public static void chronarchAdvancementLoaded(GameTestHelper helper) {
        AdvancementHolder chronarch = helper.getLevel().getServer().getAdvancements().get(Piko.id("chronarch"));
        helper.assertTrue(chronarch != null, "le serveur a charge piko:chronarch");
        helper.assertTrue(chronarch.value().parent().map(Piko.id("dying_star")::equals).orElse(false),
                "piko:chronarch a pour parent piko:dying_star : " + chronarch.value().parent());
        helper.succeed();
    }
}
