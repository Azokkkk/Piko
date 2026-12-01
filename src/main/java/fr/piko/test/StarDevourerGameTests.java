package fr.piko.test;

import static fr.piko.test.BossTestKit.cleanUpAtTimeout;
import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.joined;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.StarDevourerTestKit.axis;
import static fr.piko.test.StarDevourerTestKit.build;
import static fr.piko.test.StarDevourerTestKit.center;
import static fr.piko.test.StarDevourerTestKit.clear;
import static fr.piko.test.StarDevourerTestKit.devourer;
import static fr.piko.test.StarDevourerTestKit.devourersAround;

import fr.piko.Piko;
import fr.piko.api.boss.PikoBossRewards;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.ArenaGuard;
import fr.piko.stellaria.boss.HelperOwner;
import fr.piko.stellaria.boss.devourer.CaptiveStarItem;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.WellErosion;
import fr.piko.stellaria.boss.devourer.WellSummon;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.Relics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le Devoreur d'etoiles : ses valeurs, l'etoile captive qui l'invoque sur l'autel du Puits, sa place fixe au-dessus de l'horizon, l'arene
 * gardee, ses phases, le contact, l'eveil, sa recompense (le trophee, la relique Horizon) et son progres. Le niveau de test n'est pas
 * Stellaria : on pose le Puits par sa fonction de pose, tres haut au-dessus du test, et on dit {@code inStellaria} a l'etoile. Chaque test a
 * son propre {@code batch} ; ce qu'il pose est retire meme s'il echoue.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StarDevourerGameTests {
    /**
     * 6 000 PV, armure 20, resiste au feu, sans gravite ni collision avec les blocs, 6 x 6 ; ses points d'attache, ses constantes, ses
     * gestes et ses frappes ; sa phase et son horloge, sauvees ; ses aides, jamais sauvees ; un coup qui porte s'annonce aux clients. Le
     * Chronarque et lui sont des maitres d'aides.
     */
    @GameTest(template = "empty7", batch = "devourer_stats")
    public static void devourerHasItsStats(GameTestHelper helper) {
        StarDevourer devourer = devourer(helper);
        List<Byte> heard = new ArrayList<>();
        devourer.onGesture(heard::add);
        try {
            helper.assertTrue(devourer.getMaxHealth() == 6000 && devourer.getHealth() == 6000,
                    "6 000 PV, pas " + devourer.getHealth() + " sur " + devourer.getMaxHealth());
            helper.assertTrue(devourer.getArmorValue() == 20, "armure 20, pas " + devourer.getArmorValue());
            helper.assertTrue(devourer.getAttributeValue(Attributes.FOLLOW_RANGE) == 48, "portee de suivi 48");
            helper.assertTrue(devourer.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "insensible au recul");
            helper.assertTrue(devourer.fireImmune(), "il resiste au feu");
            helper.assertTrue(devourer.isNoGravity() && devourer.noPhysics, "sans gravite ni collision avec les blocs");
            helper.assertFalse(devourer.isPushable(), "rien ne le pousse");
            helper.assertTrue(devourer.canBeCollidedWith(), "on se cogne a lui");
            helper.assertTrue(devourer.getBbWidth() == 6f && devourer.getBbHeight() == 6f && devourer.getEyeHeight() == 3f,
                    "6 x 6 blocs, les yeux a 3 : " + devourer.getBbWidth() + " x " + devourer.getBbHeight() + ", " + devourer.getEyeHeight());
            BlockPos home = devourer.home();
            helper.assertTrue(devourer.center().equals(home.below(StarDevourer.HOVER + 1)), "le centre est 3 blocs sous son point d'attache");
            helper.assertTrue(devourer.arenaFloorY() == devourer.center().getY(), "le sol de l'arene est le dessus de la plateforme : " + devourer.arenaFloorY());
            helper.assertTrue(devourer.returnPoint().equals(WellLayout.returnPoint(devourer.center())), "le point de retour est celui du Puits");
            helper.assertTrue(StarDevourer.ARENA_RADIUS == WellLayout.RADIUS && StarDevourer.ARENA_RADIUS == 18 && StarDevourer.HOVER == 2
                    && StarDevourer.REWARD_XP == 2500, "rayon 18 (celui du Puits), 2 blocs au-dessus du niveau ou l'on se tient, 2 500 XP");
            helper.assertTrue(StarDevourer.AWAKEN_TICKS == 60 && StarDevourer.TARGET_EVERY == 20 && StarDevourer.DEATH_TICKS == 40,
                    "eveil 60 ticks, cibles toutes les 20 ticks, mort en 40 ticks");
            helper.assertTrue(StarDevourer.CONTACT_DAMAGE == 14f && StarDevourer.CONTACT_COOLDOWN == 10, "contact : 14 degats, toutes les 10 ticks");
            helper.assertTrue(devourer.music() == PikoSounds.MUSIC_STAR_DEVOURER, "sa musique");
            helper.assertTrue(devourer.rewardTable().equals(PikoBossRewards.STAR_DEVOURER), "sa table de recompense");
            helper.assertTrue(ArenaGuard.guarded(helper.getLevel(), home.offset(5, 0, 0)), "il garde son arene");
            helper.assertTrue(List.of(StarDevourer.EVENT_EMERGE, StarDevourer.EVENT_DEVOUR, StarDevourer.EVENT_MEMORY, StarDevourer.EVENT_SINGULARITY,
                            StarDevourer.EVENT_EXHAUST, StarDevourer.EVENT_HURT)
                    .equals(List.of((byte) 70, (byte) 71, (byte) 72, (byte) 76, (byte) 77, (byte) 78)),
                    "les gestes : 70, 71, 72 a 75 (les souvenirs), 76, 77, 78");
            helper.assertTrue(Arrays.stream(StarDevourer.Strike.values()).map(Enum::name).toList()
                            .equals(List.of("CONTACT", "HORIZON", "EDGE", "DEVOUR", "LANCE", "DIVE", "SUPERNOVA", "HAND")),
                    "ses frappes : " + Arrays.toString(StarDevourer.Strike.values()));
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.FIRST, "il commence en premiere phase, pas " + devourer.phase());
            helper.assertTrue(devourer.clock() == 0, "son horloge part de zero, pas " + devourer.clock());

            Entity aid = EntityType.MARKER.create(helper.getLevel());
            helper.assertTrue(devourer instanceof HelperOwner && PikoEntities.CHRONARCH.get().create(helper.getLevel()) instanceof HelperOwner,
                    "le Devoreur et le Chronarque sont des maitres d'aides");
            helper.assertFalse(devourer.owns(aid.getUUID()), "une entite inconnue n'est pas a lui");
            devourer.adopt(aid);
            helper.assertTrue(devourer.owns(aid.getUUID()), "l'aide adoptee est a lui");

            devourer.setPhase(StarDevourer.Phase.LAST);
            devourer.setClock(1234);
            CompoundTag saved = devourer.saveWithoutId(new CompoundTag());
            helper.assertTrue("last".equals(saved.getString("phase")), "la phase est sauvee en minuscules : " + saved.getString("phase"));
            helper.assertTrue(saved.getInt("clock") == 1234, "l'horloge est sauvee : " + saved.getInt("clock"));
            StarDevourer copy = PikoEntities.STAR_DEVOURER.get().create(helper.getLevel());
            copy.load(saved);
            helper.assertTrue(copy.phase() == StarDevourer.Phase.LAST && copy.clock() == 1234, "phase et horloge relues : " + copy.phase() + ", " + copy.clock());
            helper.assertTrue(copy.home().equals(home), "le point d'attache est relu");
            helper.assertFalse(copy.owns(aid.getUUID()), "les aides ne sont jamais sauvees");
            devourer.release(aid);
            helper.assertFalse(devourer.owns(aid.getUUID()), "l'aide rendue n'est plus a lui");

            helper.assertTrue(devourer.hurt(hit(helper, near(helper, devourer, "devoreur_coup", 4)), 10), "le coup porte");
            helper.assertTrue(heard.contains(StarDevourer.EVENT_HURT), "un coup qui porte s'annonce aux clients : " + heard);
        } finally {
            devourer.discard();
        }
        helper.succeed();
    }

    /** Un clic droit de {@code player} sur {@code pos}, l'etoile captive en main (au nombre de {@code count}), comme dans le jeu. */
    private static UseOnContext starContext(ServerPlayer player, BlockPos pos, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.CAPTIVE_STAR.get(), count));
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Hors de Stellaria (le niveau de test ne l'est pas), l'etoile captive reste dans la main et rien ne sort du Puits. */
    @GameTest(template = "empty7", batch = "devourer_star_sky")
    public static void captiveStarRefusedOutsideStellaria(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "etoile_ciel");
            boolean arena = WellSummon.checkArena(level, altar);
            WellSummon.Refusal refusal = WellSummon.check(level, player, altar);
            InteractionResult result = CaptiveStarItem.invoke(starContext(player, altar, 1), false);
            helper.assertTrue(arena, "le Puits pose : une arene valide");
            helper.assertTrue(refusal == WellSummon.Refusal.NOT_STELLARIA, "hors de Stellaria : refus NOT_STELLARIA, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
            helper.assertTrue(player.getMainHandItem().is(PikoItems.CAPTIVE_STAR.get()) && player.getMainHandItem().getCount() == 1,
                    "l'etoile captive reste, pas " + player.getMainHandItem());
            helper.assertTrue(devourersAround(level, altar).isEmpty(), "aucun Devoreur ne sort du Puits");
            helper.assertTrue(WellSummon.Refusal.NOT_ARENA.key().equals("message.piko.boss.star_devourer.not_arena"),
                    "la cle du message : " + WellSummon.Refusal.NOT_ARENA.key());
        } finally {
            devourersAround(level, altar).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /** Une machine (faux joueur) n'eveille rien, meme sur un Puits parfait : refus MACHINE, l'etoile reste. */
    @GameTest(template = "empty7", batch = "devourer_star_machine")
    public static void captiveStarRefusedForMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "etoile_machine", GameType.SURVIVAL);
            WellSummon.Refusal refusal = WellSummon.check(level, machine, altar, true, chunk -> true);
            InteractionResult result = CaptiveStarItem.invoke(starContext(machine, altar, 1), true, chunk -> true);
            helper.assertTrue(refusal == WellSummon.Refusal.MACHINE, "une machine : refus MACHINE, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
            helper.assertTrue(machine.getMainHandItem().is(PikoItems.CAPTIVE_STAR.get()) && machine.getMainHandItem().getCount() == 1,
                    "l'etoile captive reste, pas " + machine.getMainHandItem());
            helper.assertTrue(devourersAround(level, altar).isEmpty(), "aucun Devoreur ne sort du Puits");
        } finally {
            devourersAround(level, altar).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Les entites d'un chunk autour de l'autel ne sont pas encore chargees (un Devoreur deja la ne se verrait pas) : refus LOADING, l'etoile
     * reste et rien ne sort du Puits.
     */
    @GameTest(template = "empty7", batch = "devourer_star_loading")
    public static void captiveStarRefusesWhileLoading(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "etoile_chargement");
            WellSummon.Refusal refusal = WellSummon.check(level, player, altar, true, chunk -> false);
            InteractionResult result = CaptiveStarItem.invoke(starContext(player, altar, 1), true, chunk -> false);
            helper.assertTrue(refusal == WellSummon.Refusal.LOADING, "des entites pas encore chargees : refus LOADING, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
            helper.assertTrue(player.getMainHandItem().is(PikoItems.CAPTIVE_STAR.get()) && player.getMainHandItem().getCount() == 1,
                    "l'etoile captive reste, pas " + player.getMainHandItem());
            helper.assertTrue(devourersAround(level, altar).isEmpty(), "aucun Devoreur ne sort du Puits");
            helper.assertTrue(WellSummon.Refusal.LOADING.key().equals("message.piko.boss.star_devourer.loading"),
                    "la cle du message : " + WellSummon.Refusal.LOADING.key());
        } finally {
            devourersAround(level, altar).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Un autel seul n'est pas un Puits : il lui faut son sol et ses quatre pylones complets (sans le pylone est, ou sans un seul de ses blocs,
     * plus d'arene).
     */
    @GameTest(template = "empty7", batch = "devourer_arena")
    public static void altarNeedsItsPylons(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            BlockState pylon = PikoBlocks.ANCHOR_PYLON.get().defaultBlockState();
            List<BlockPos> east = WellLayout.pylonBlocks(WellLayout.pylons(center).get(1));
            helper.assertTrue(WellSummon.checkArena(level, altar), "le Puits entier est une arene");
            east.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
            helper.assertFalse(WellSummon.checkArena(level, altar), "sans le pylone est : pas une arene");
            east.forEach(pos -> level.setBlock(pos, pylon, 3));
            helper.assertTrue(WellSummon.checkArena(level, altar), "le pylone est revenu : une arene");
            level.setBlock(east.get(east.size() - 1), Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(WellSummon.checkArena(level, altar), "le pylone est sans son bloc du haut : pas une arene");
            level.setBlock(east.get(east.size() - 1), pylon, 3);
            BlockState floor = level.getBlockState(altar.below());
            level.setBlock(altar.below(), Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(WellSummon.checkArena(level, altar), "sans sol sous l'autel : pas une arene");
            level.setBlock(altar.below(), floor, 3);
            level.setBlock(altar, Blocks.STONE.defaultBlockState(), 3);
            helper.assertFalse(WellSummon.checkArena(level, altar), "sans l'autel (de la pierre) : pas une arene");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Le clic jusqu'au bout, comme dans Stellaria : le Devoreur sort au centre du Puits, 2 blocs au-dessus du niveau ou l'on se tient
     * (centre + (0, 3, 0)), chez lui, au plein de ses PV, et l'etoile captive se consomme (une sur deux).
     */
    @GameTest(template = "empty7", batch = "devourer_summon", timeoutTicks = 60)
    public static void captiveStarSummonsAndIsConsumed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "etoile_clic");
            // les chunks a 48 blocs de l'autel ne sont pas tous charges ici : on dit que leurs entites le sont
            WellSummon.Refusal refusal = WellSummon.check(level, player, altar, true, chunk -> true);
            InteractionResult result = CaptiveStarItem.invoke(starContext(player, altar, 2), true, chunk -> true);
            List<StarDevourer> risen = devourersAround(level, altar);
            helper.assertTrue(refusal == null, "un Puits valide, un vrai joueur, aucun Devoreur : rien ne s'y oppose, pas " + refusal);
            helper.assertTrue(result == InteractionResult.CONSUME, "le clic est accepte, pas " + result);
            helper.assertTrue(risen.size() == 1 && risen.get(0).isAlive(), "un Devoreur, et un seul, sort du Puits : " + risen.size());
            StarDevourer devourer = risen.get(0);
            Vec3 expected = Vec3.atBottomCenterOf(center.above(3));
            helper.assertTrue(devourer.position().distanceTo(expected) < 0.01, "il sort a centre + (0, 3, 0) : " + expected + ", pas " + devourer.position());
            helper.assertTrue(devourer.home().equals(center.above(3)) && devourer.center().equals(center),
                    "chez lui trois blocs au-dessus du centre : " + devourer.home());
            helper.assertTrue(devourer.getHealth() == 6000 && devourer.getMaxHealth() == 6000,
                    "6 000 PV sur 6 000 pour un joueur seul, pas " + devourer.getHealth() + " sur " + devourer.getMaxHealth());
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.FIRST && devourer.clock() == 0, "premiere phase, horloge a zero");
            helper.assertTrue(player.getMainHandItem().is(PikoItems.CAPTIVE_STAR.get()) && player.getMainHandItem().getCount() == 1,
                    "une etoile captive sur deux est consommee, pas " + player.getMainHandItem());
        } finally {
            devourersAround(level, altar).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /** Tant qu'un Devoreur vit a 48 blocs de l'autel, une seconde etoile est refusee : ALREADY, et l'etoile reste. */
    @GameTest(template = "empty7", batch = "devourer_summon_twice", timeoutTicks = 60)
    public static void secondStarRefusedWhileAlive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        BlockPos altar = WellLayout.altar(center);
        build(level, center);
        try {
            TestPlayer player = new TestPlayer(level, "etoile_deux");
            StarDevourer devourer = WellSummon.summon(level, altar);
            WellSummon.Refusal refusal = WellSummon.check(level, player, altar, true, chunk -> true);
            InteractionResult result = CaptiveStarItem.invoke(starContext(player, altar, 1), true, chunk -> true);
            helper.assertTrue(devourer.isAlive(), "le premier Devoreur est sorti");
            helper.assertTrue(refusal == WellSummon.Refusal.ALREADY, "un Devoreur vivant : refus ALREADY, pas " + refusal);
            helper.assertTrue(result == InteractionResult.FAIL && player.getMainHandItem().getCount() == 1,
                    "le clic est refuse et l'etoile reste : " + result);
            helper.assertTrue(devourersAround(level, altar).size() == 1, "toujours un seul Devoreur");
        } finally {
            devourersAround(level, altar).forEach(Entity::discard);
            clear(level, center);
        }
        helper.succeed();
    }

    /**
     * Il ne bouge pas : un joueur a 10 blocs a l'est, debout sur la plateforme ; en 200 ticks, le Devoreur reste a 0,1 bloc de son point
     * d'attache, et il regarde le joueur. Les chunks autour sont forces : un chunk que le niveau n'anime pas le figerait.
     */
    @GameTest(template = "empty7", batch = "devourer_hold", timeoutTicks = 260)
    public static void devourerHoldsItsPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        TestPlayer player = fighterAt(helper, "devoreur_tenu", axis(center).add(10, 0, 0));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        Runnable cleanUp = () -> {
            player.leave();
            devourer.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        Vec3 anchor = Vec3.atBottomCenterOf(center.above(StarDevourer.HOVER + 1));
        double[] farthest = {0};
        helper.onEachTick(() -> farthest[0] = Math.max(farthest[0], devourer.position().distanceTo(anchor)));
        helper.runAfterDelay(200, () -> {
            boolean alive = devourer.isAlive();
            float facing = Mth.wrapDegrees(devourer.getYRot() + 90);
            cleanUp.run();
            helper.assertTrue(alive, "il vit toujours");
            helper.assertTrue(farthest[0] < 0.1, "il s'ecarte de son point d'attache de " + farthest[0] + " bloc");
            helper.assertTrue(Math.abs(facing) < 5, "il regarde vers le joueur, a l'est : ecart " + facing + " degres");
            helper.succeed();
        });
        cleanUpAtTimeout(helper, 260, cleanUp);
    }

    /**
     * Pendant le combat, l'arene est gardee : un joueur en survie ne casse rien a 10 blocs du centre, mais casse a 30 ; un objet tombe 20
     * blocs sous la plateforme revient au point de retour (au plus tard au 2e passage de la garde).
     */
    @GameTest(template = "empty7", batch = "devourer_guard", timeoutTicks = 100)
    public static void wellArenaIsGuarded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        TestPlayer player = new TestPlayer(level, "puits_garde");
        player.setGameMode(GameType.SURVIVAL);
        ItemEntity fallen = new ItemEntity(level, center.getX() + 5.5, center.getY() - 20, center.getZ() + 0.5, new ItemStack(Items.DIAMOND));
        Runnable cleanUp = () -> {
            fallen.discard();
            devourer.discard();
            clear(level, center);
        };
        orCleanUp(cleanUp, () -> {
            BlockEvent.BreakEvent near = new BlockEvent.BreakEvent(level, center.offset(10, 1, 0), Blocks.STONE.defaultBlockState(), player);
            NeoForge.EVENT_BUS.post(near);
            BlockEvent.BreakEvent far = new BlockEvent.BreakEvent(level, center.offset(30, 1, 0), Blocks.STONE.defaultBlockState(), player);
            NeoForge.EVENT_BUS.post(far);
            helper.assertFalse(devourer.isResting(), "au combat");
            helper.assertTrue(near.isCanceled(), "a 10 blocs du centre, la casse est annulee");
            helper.assertFalse(far.isCanceled(), "a 30 blocs, la casse passe");
            fallen.setNoGravity(true);
            fallen.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(fallen);
        });
        Vec3 target = Vec3.atBottomCenterOf(WellLayout.returnPoint(center));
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
        cleanUpAtTimeout(helper, 100, cleanUp);
    }

    /**
     * La phase suit les PV : au-dessus de 66 % la premiere, au-dessus de 33 % la seconde, puis la derniere. A 50 %, la seconde au tick
     * suivant ; puis au repos et soigne, la premiere, et l'horloge remise a zero.
     */
    @GameTest(template = "empty7", batch = "devourer_phases", timeoutTicks = 40)
    public static void phasesFollowHealth(GameTestHelper helper) {
        helper.assertTrue(StarDevourer.phaseFor(1f) == StarDevourer.Phase.FIRST && StarDevourer.phaseFor(0.661f) == StarDevourer.Phase.FIRST,
                "au-dessus de 66 % : premiere phase");
        helper.assertTrue(StarDevourer.phaseFor(0.66f) == StarDevourer.Phase.SECOND && StarDevourer.phaseFor(0.331f) == StarDevourer.Phase.SECOND,
                "de 66 a 33 % : seconde phase");
        helper.assertTrue(StarDevourer.phaseFor(0.33f) == StarDevourer.Phase.LAST && StarDevourer.phaseFor(0f) == StarDevourer.Phase.LAST,
                "33 % et moins : derniere phase");
        StarDevourer devourer = devourer(helper);
        Runnable cleanUp = devourer::discard;
        orCleanUp(cleanUp, () -> devourer.setHealth(devourer.getMaxHealth() * 0.5f));
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.SECOND, "a 50 % : seconde phase, pas " + devourer.phase());
            devourer.setClock(500);
            devourer.startRest();
            helper.assertTrue(devourer.isResting(), "au repos");
            helper.assertTrue(devourer.clock() == 0, "le repos remet l'horloge a zero, pas " + devourer.clock());
            devourer.setHealth(devourer.getMaxHealth());
        }));
        helper.runAfterDelay(6, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.isResting(), "toujours au repos");
            helper.assertTrue(devourer.phase() == StarDevourer.Phase.FIRST, "soigne au repos : premiere phase, pas " + devourer.phase());
            helper.assertTrue(devourer.clock() == 0, "l'horloge ne tourne pas au repos : " + devourer.clock());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Un frappe recue par un joueur : son tick, sa sorte, l'horloge du Devoreur et le degat du coup (avant l'armure). */
    private record Hit(long tick, StarDevourer.Strike kind, int clock, float amount) {}

    /**
     * Le contact, au-dessus de l'horizon : un joueur sans armure pose dans la boite du Devoreur eveille prend un coup {@code CONTACT} de 14,
     * une seule fois par 10 ticks (l'invulnerabilite de 20 ticks laisse passer un coup egal des qu'il lui en reste 10). On compte les seuls coups {@code CONTACT} recus par l'ecouteur, pas la vie (d'autres frappes s'y
     * ajouteront).
     */
    @GameTest(template = "empty7", batch = "devourer_contact", timeoutTicks = 100)
    public static void contactHurtsAboveHorizon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        TestPlayer player = sturdy(fighterAt(helper, "devoreur_contact", axis(center).add(0, 3, 0)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        List<Hit> hits = new ArrayList<>();
        Runnable cleanUp = () -> {
            StarDevourer.onStrike = null;
            player.leave();
            devourer.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        long[] start = {0};
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(player.getBoundingBox().intersects(devourer.getBoundingBox()), "le joueur est dans la boite du Devoreur");
            helper.assertTrue(player.getArmorValue() == 0, "le joueur n'a pas d'armure");
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            start[0] = level.getGameTime();
            StarDevourer.onStrike = (struck, kind) -> {
                if (struck == player) {
                    hits.add(new Hit(level.getGameTime(), kind, devourer.clock(), struck.lastHurt));
                }
            };
        });
        helper.runAfterDelay(45, () -> {
            List<Hit> contacts = hits.stream().filter(hit -> hit.kind() == StarDevourer.Strike.CONTACT).toList();
            cleanUp.run();
            helper.assertTrue(!contacts.isEmpty(), "le contact frappe le joueur dans sa boite : " + hits);
            helper.assertTrue(contacts.get(0).tick() - start[0] <= 2, "des la fin de l'eveil : " + (contacts.get(0).tick() - start[0]) + " ticks apres");
            for (Hit contact : contacts) {
                helper.assertTrue(contact.amount() == StarDevourer.CONTACT_DAMAGE, "un coup de CONTACT_DAMAGE, pas " + contact.amount());
            }
            for (int i = 1; i < contacts.size(); i++) {
                long gap = contacts.get(i).tick() - contacts.get(i - 1).tick();
                helper.assertTrue(gap == StarDevourer.CONTACT_COOLDOWN, "un seul coup par CONTACT_COOLDOWN ticks : " + gap + " ticks entre deux, " + contacts);
            }
            helper.assertTrue(contacts.size() == 5, "en 45 ticks, cinq coups (0, 10, 20, 30, 40), pas " + contacts.size() + " : " + contacts);
            helper.succeed();
        });
    }

    /**
     * Seul un coup qui porte compte. Un joueur frappe d'astre (20 PV) juste avant est invulnerable 20 ticks, et un coup de 14 ne porte pas
     * tant qu'il lui reste plus de 10 ticks : pas de {@code CONTACT} (ni recharge, ni ecouteur) avant, puis un {@code CONTACT} de 14 des
     * qu'il descend a 10. De meme, une frappe d'astre qui ne porte pas (sur le joueur passe un instant en creatif) ne previent pas
     * l'ecouteur. Le joueur est dans le coin sud-est de sa boite : la colonne (3, 3) est d'anneau 4, hors de l'horizon, dont les frappes
     * s'ajouteraient a celle du test.
     */
    @GameTest(template = "empty7", batch = "devourer_contact_lands", timeoutTicks = 60)
    public static void contactCountsOnlyWhenItLands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        TestPlayer player = sturdy(fighterAt(helper, "devoreur_porte", axis(center).add(3.2, 3, 3.2)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        List<Hit> hits = new ArrayList<>();
        List<Float> healthAtContact = new ArrayList<>();
        Runnable cleanUp = () -> {
            StarDevourer.onStrike = null;
            player.leave();
            devourer.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        long[] start = {0};
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(player.getBoundingBox().intersects(devourer.getBoundingBox()), "le joueur est dans la boite du Devoreur");
            helper.assertFalse(WellErosion.inHorizon(center, player.position()), "le joueur est hors de l'horizon : colonne d'anneau "
                    + WellErosion.ringAt(center, player.position()));
            helper.assertTrue(player.invulnerableTime == 0, "le joueur n'est plus invulnerable : " + player.invulnerableTime);
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            start[0] = level.getGameTime();
            StarDevourer.onStrike = (struck, kind) -> {
                if (struck == player) {
                    hits.add(new Hit(level.getGameTime(), kind, devourer.clock(), struck.lastHurt));
                    if (kind == StarDevourer.Strike.CONTACT) {
                        healthAtContact.add(struck.getHealth());
                    }
                }
            };
            // 2 % de 1 000 PV : 20, plus que le contact
            helper.assertTrue(20f > StarDevourer.CONTACT_DAMAGE, "la frappe d'astre est plus forte que le contact");
            devourer.strike(player, StarDevourer.Strike.HORIZON, 0.02f);
            helper.assertTrue(player.invulnerableTime == 20 && player.lastHurt == 20f,
                    "la frappe d'astre porte : invulnerable 20 ticks, dernier coup 20 ; pas " + player.invulnerableTime + ", " + player.lastHurt);
            // en creatif, une frappe d'astre ne porte pas (elle passe l'invulnerabilite des coups, pas celle du mode de jeu)
            player.setGameMode(GameType.CREATIVE);
            devourer.strike(player, StarDevourer.Strike.HORIZON, 0.02f);
            player.setGameMode(GameType.SURVIVAL);
            helper.assertTrue(player.getHealth() == 980f, "seule la premiere frappe a porte : " + player.getHealth());
        });
        helper.runAfterDelay(15, () -> {
            List<Hit> contacts = hits.stream().filter(hit -> hit.kind() == StarDevourer.Strike.CONTACT).toList();
            List<Hit> astral = hits.stream().filter(hit -> hit.kind() == StarDevourer.Strike.HORIZON).toList();
            cleanUp.run();
            helper.assertTrue(astral.size() == 1, "seule la frappe d'astre qui porte previent l'ecouteur : " + astral);
            helper.assertTrue(!contacts.isEmpty(), "le contact porte une fois l'invulnerabilite descendue a 10 : " + hits);
            long first = contacts.get(0).tick() - start[0];
            // 20 ticks d'invulnerabilite : il en reste plus de 10 jusqu'au 9e tick (au moins), 10 ou moins des le 11e (au plus)
            helper.assertTrue(first >= 10 && first <= 11, "pas de contact tant que l'invulnerabilite depasse 10 ticks : le premier au tick " + first + ", " + hits);
            helper.assertTrue(contacts.size() == 1, "un seul contact en 15 ticks : " + contacts);
            helper.assertTrue(contacts.get(0).amount() == StarDevourer.CONTACT_DAMAGE, "un coup de CONTACT_DAMAGE : " + contacts.get(0));
            helper.assertTrue(healthAtContact.get(0) == 1000f - 20f - StarDevourer.CONTACT_DAMAGE,
                    "le contact a bien pris CONTACT_DAMAGE PV (1 000 - 20 - 14) : " + healthAtContact);
            helper.succeed();
        });
    }

    /**
     * Un contact pare par le bouclier ne porte pas (pas de {@code CONTACT}, pas de PV perdus), mais attend sa recharge : le bouclier n'est
     * use qu'une fois par 10 ticks, pas a chaque tick (Minecraft use le bouclier avant de regarder l'invulnerabilite). Le joueur est hors
     * de l'horizon, dont les frappes passent le bouclier.
     */
    @GameTest(template = "empty7", batch = "devourer_contact_shield", timeoutTicks = 60)
    public static void shieldParriesContactOncePerCooldown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        // contre le coin sud-est de sa boite (3 blocs du centre en x et en z, plus la portee de 0,2), tourne vers lui (au nord-ouest) : la
        // colonne (3, 3) est d'anneau 4, hors de l'horizon
        TestPlayer player = sturdy(fighterAt(helper, "devoreur_bouclier", axis(center).add(3.2, 3, 3.2)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        List<Hit> hits = new ArrayList<>();
        int[] firstWear = {-1};
        Runnable cleanUp = () -> {
            StarDevourer.onStrike = null;
            player.leave();
            devourer.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        orCleanUp(cleanUp, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            player.setYRot(135f);
            player.setYHeadRot(135f);
            player.raiseShield(InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isBlocking(), "le joueur pare");
            helper.assertTrue(player.isDamageSourceBlocked(level.damageSources().mobAttack(devourer)), "son bouclier fait face au Devoreur");
            helper.assertTrue(player.getBoundingBox().intersects(devourer.getBoundingBox().inflate(StarDevourer.CONTACT_REACH)),
                    "le joueur touche le Devoreur");
            helper.assertFalse(WellErosion.inHorizon(center, player.position()), "le joueur est hors de l'horizon : colonne d'anneau "
                    + WellErosion.ringAt(center, player.position()));
            devourer.setClock(StarDevourer.AWAKEN_TICKS);
            StarDevourer.onStrike = (struck, kind) -> {
                if (struck == player) {
                    hits.add(new Hit(level.getGameTime(), kind, devourer.clock(), struck.lastHurt));
                }
            };
        });
        helper.runAfterDelay(4, () -> orCleanUp(cleanUp, () -> {
            firstWear[0] = player.getMainHandItem().getDamageValue();
            helper.assertTrue(firstWear[0] > 0, "le premier contact use le bouclier : " + firstWear[0]);
        }));
        helper.runAfterDelay(25, () -> {
            int wear = player.getMainHandItem().getDamageValue();
            float health = player.getHealth();
            cleanUp.run();
            helper.assertTrue(hits.stream().noneMatch(hit -> hit.kind() == StarDevourer.Strike.CONTACT), "un coup pare ne compte pas : " + hits);
            helper.assertTrue(health == 1000f, "pare, le joueur ne perd rien : " + health);
            helper.assertTrue(wear == 3 * firstWear[0], "trois contacts pares en 25 ticks (un par 10 ticks), pas un par tick : usure " + wear
                    + " pour " + firstWear[0] + " au premier");
            helper.succeed();
        });
    }

    /** Pendant les 60 premiers ticks (l'eveil), un joueur colle au Devoreur ne recoit aucune frappe ; le contact frappe des la fin de l'eveil. */
    @GameTest(template = "empty7", batch = "devourer_emerge", timeoutTicks = 120)
    public static void noAttackWhileEmerging(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        build(level, center);
        forceChunks(level, center, 2, true);
        TestPlayer player = sturdy(fighterAt(helper, "devoreur_eveil", axis(center).add(0, 3, 0)));
        StarDevourer devourer = WellSummon.summon(level, WellLayout.altar(center));
        List<Hit> hits = new ArrayList<>();
        Runnable cleanUp = () -> {
            StarDevourer.onStrike = null;
            player.leave();
            devourer.discard();
            clear(level, center);
            forceChunks(level, center, 2, false);
        };
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.clock() == 0, "il s'eveille, l'horloge a zero");
            StarDevourer.onStrike = (struck, kind) -> hits.add(new Hit(level.getGameTime(), kind, devourer.clock(), struck.lastHurt));
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            for (Hit hit : hits) {
                helper.assertTrue(hit.clock() >= StarDevourer.AWAKEN_TICKS, "une frappe pendant l'eveil, horloge a " + hit.clock() + " : " + hits);
            }
            if (devourer.clock() >= StarDevourer.AWAKEN_TICKS + 2) {
                helper.assertTrue(hits.stream().anyMatch(hit -> hit.kind() == StarDevourer.Strike.CONTACT), "le contact frappe des la fin de l'eveil : " + hits);
                cleanUp.run();
                helper.succeed();
            }
        }));
        cleanUpAtTimeout(helper, 120, cleanUp);
    }

    private static int count(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * Sa recompense : un trophee, et la relique Horizon a la premiere victoire (sans le progres piko:star_devourer), et rien d'autre ; puis la
     * relique une fois sur cinq.
     */
    @GameTest(template = "empty7", batch = "devourer_rewards")
    public static void firstVictoryGivesHorizon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StarDevourer devourer = PikoEntities.STAR_DEVOURER.get().create(level);
        TestPlayer player = new TestPlayer(level, "devoreur_premier");
        helper.assertFalse(StellariaAdvancements.has(player, "star_devourer"), "pas encore de progres");
        List<ItemStack> first = devourer.rollRewards(player);
        helper.assertTrue(count(first, PikoItems.STAR_DEVOURER_TROPHY.get()) == 1, "un trophee du Devoreur : " + first);
        helper.assertTrue(count(first, PikoItems.HORIZON_RELIC.get()) == 1, "la relique Horizon a la premiere victoire : " + first);
        helper.assertTrue(first.size() == 2, "rien d'autre : " + first);
        helper.assertTrue(Relics.item(Relic.HORIZON) == PikoItems.HORIZON_RELIC.get(), "c'est l'objet de la relique Horizon");
        StellariaAdvancements.award(player, "star_devourer");
        helper.assertTrue(StellariaAdvancements.has(player, "star_devourer"), "le progres est accorde");
        helper.assertTrue(count(devourer.withRelic(List.of(), player, Relics.item(Relic.HORIZON), 0.19f), PikoItems.HORIZON_RELIC.get()) == 1,
                "ensuite, un tirage a 0,19 la donne");
        helper.assertTrue(count(devourer.withRelic(List.of(), player, Relics.item(Relic.HORIZON), 0.21f), PikoItems.HORIZON_RELIC.get()) == 0,
                "ensuite, un tirage a 0,21 ne la donne pas");
        helper.succeed();
    }

    /**
     * Deux joueurs l'ont frappe, il meurt : chacun a dans son inventaire le trophee et la relique Horizon, a gagne 2 500 points d'XP et a le
     * progres piko:star_devourer. Il reste dans le niveau pendant sa mort, puis il est retire apres 40 ticks.
     */
    @GameTest(template = "empty7", batch = "devourer_death", timeoutTicks = 80)
    public static void deathRewardsEveryParticipant(GameTestHelper helper) {
        StarDevourer devourer = devourer(helper);
        TestPlayer a = joined(helper, devourer, "devoreur_victoire_a", 5);
        TestPlayer b = joined(helper, devourer, "devoreur_victoire_b", -5);
        Runnable cleanUp = () -> {
            a.leave();
            b.leave();
            devourer.discard();
        };
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(devourer.hurt(hit(helper, a), 6), "A frappe");
            helper.assertTrue(devourer.hurt(hit(helper, b), 6), "B frappe");
            helper.assertTrue(devourer.participants().containsAll(List.of(a.getUUID(), b.getUUID())), "A et B sont participants : " + devourer.participants());
            helper.assertFalse(StellariaAdvancements.has(a, "star_devourer") || StellariaAdvancements.has(b, "star_devourer"), "pas de progres avant la victoire");
            devourer.kill();
            helper.assertTrue(devourer.isDeadOrDying(), "il meurt");
            for (TestPlayer player : List.of(a, b)) {
                String name = player.getGameProfile().getName();
                helper.assertTrue(player.getInventory().countItem(PikoItems.STAR_DEVOURER_TROPHY.get()) == 1,
                        name + " a le trophee, pas " + player.getInventory().countItem(PikoItems.STAR_DEVOURER_TROPHY.get()));
                helper.assertTrue(player.getInventory().countItem(PikoItems.HORIZON_RELIC.get()) == 1,
                        name + " a la relique Horizon, pas " + player.getInventory().countItem(PikoItems.HORIZON_RELIC.get()));
                helper.assertTrue(player.totalExperience == StarDevourer.REWARD_XP, name + " a 2 500 XP, pas " + player.totalExperience);
                helper.assertTrue(StellariaAdvancements.has(player, "star_devourer"), name + " a le progres piko:star_devourer");
            }
        });
        helper.runAfterDelay(StarDevourer.DEATH_TICKS - 5, () -> orCleanUp(cleanUp,
                () -> helper.assertFalse(devourer.isRemoved(), "il est encore la pendant sa mort, " + (StarDevourer.DEATH_TICKS - 5) + " ticks apres")));
        helper.runAfterDelay(StarDevourer.DEATH_TICKS + 5, () -> {
            boolean removed = devourer.isRemoved();
            cleanUp.run();
            helper.assertTrue(removed, "il est retire apres sa mort de 40 ticks");
            helper.succeed();
        });
    }

    /** Le progres piko:star_devourer, le defi final : fils de piko:chronarch, au cadre de defi ; piko:dying_star reste un objectif. */
    @GameTest(template = "empty7", batch = "devourer_advancement")
    public static void devourerAdvancementIsTheFinalChallenge(GameTestHelper helper) {
        AdvancementHolder devourer = helper.getLevel().getServer().getAdvancements().get(Piko.id("star_devourer"));
        AdvancementHolder star = helper.getLevel().getServer().getAdvancements().get(Piko.id("dying_star"));
        helper.assertTrue(devourer != null && star != null, "le serveur a charge piko:star_devourer et piko:dying_star");
        helper.assertTrue(devourer.value().parent().map(Piko.id("chronarch")::equals).orElse(false),
                "piko:star_devourer a pour parent piko:chronarch : " + devourer.value().parent());
        helper.assertTrue(devourer.value().display().map(display -> display.getType() == AdvancementType.CHALLENGE).orElse(false),
                "piko:star_devourer a le cadre CHALLENGE");
        helper.assertTrue(star.value().display().map(display -> display.getType() == AdvancementType.GOAL).orElse(false),
                "piko:dying_star reste en GOAL");
        helper.succeed();
    }
}
