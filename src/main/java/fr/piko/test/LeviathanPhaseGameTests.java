package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.LeviathanTestKit.BOSS;
import static fr.piko.test.LeviathanTestKit.leviathan;

import fr.piko.Piko;
import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.AbyssLayout;
import fr.piko.stellaria.boss.leviathan.AbyssCrystal;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** La seconde phase du Leviathan du neant : ses cristaux de l'abime et son tourbillon. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class LeviathanPhaseGameTests {
    // ------------------------------------------------------------------------------------------------ seconde phase : cristaux et tourbillon

    /**
     * Les cristaux naissent sur les socles, a 22 blocs de l'autel (8 sous le point d'attache) : hors de la boite du test, a deux chunks
     * au plus d'elle. Ces chunks sont forces le temps du test (un chunk que le niveau n'anime pas ne suit pas l'entite qu'on y ajoute),
     * et un chunk force n'a qu'un ticket, que le premier test fini libere pour tous : chaque test qui en force est seul de son lot.
     */
    private static final int CRYSTAL_REACH = 2;

    /** Un Leviathan neuf sans IA (il reste en place ; sa seconde phase et ses soins tournent sans IA), les chunks de ses cristaux forces. */
    private static VoidLeviathan deepLeviathan(GameTestHelper helper, BlockPos spot) {
        ServerLevel level = helper.getLevel();
        forceChunks(level, spot, CRYSTAL_REACH, true);
        try {
            VoidLeviathan leviathan = leviathan(helper);
            leviathan.setNoAi(true);
            return leviathan;
        } catch (RuntimeException | Error e) {
            forceChunks(level, spot, CRYSTAL_REACH, false);
            throw e;
        }
    }

    /**
     * Retire le Leviathan, ses cristaux et les chunks forces : un test qui echoue ne laisse rien aux suivants. Les cristaux sont retires
     * un a un (ceux que le Leviathan suit), pas cherches dans le niveau : le cristal d'un test voisin n'est pas a lui.
     */
    private static Runnable crystalCleanUp(ServerLevel level, BlockPos spot, VoidLeviathan leviathan) {
        return () -> {
            leviathan.loadedCrystals().forEach(Entity::discard);
            leviathan.discard();
            forceChunks(level, spot, CRYSTAL_REACH, false);
        };
    }

    /** Le niveau suit le cristal : son chunk est anime, sinon le test n'est pas isole (voir {@link #CRYSTAL_REACH}). */
    private static void assertTracked(GameTestHelper helper, AbyssCrystal crystal) {
        helper.assertTrue(helper.getLevel().getEntity(crystal.getUUID()) == crystal,
                "le niveau suit le cristal, donc son chunk est anime ; pas le cas en " + crystal.blockPosition());
    }

    /**
     * Met le Leviathan aux PV demandes, attend son passage en seconde phase (3 ticks, ses quatre cristaux sont suivis par le niveau),
     * puis lance {@code body}.
     */
    private static void whenDeep(GameTestHelper helper, VoidLeviathan leviathan, Runnable cleanUp, float health, Runnable body) {
        orCleanUp(cleanUp, () -> leviathan.setHealth(health));
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.DEEP, "sous la moitie de ses PV, seconde phase, pas " + leviathan.phase());
            helper.assertTrue(leviathan.loadedCrystals().size() == 4, "quatre cristaux, pas " + leviathan.loadedCrystals().size());
            leviathan.loadedCrystals().forEach(crystal -> assertTracked(helper, crystal));
            body.run();
        }));
    }

    /** Un cristal seul dans la boite du test, lie a {@code boundTo} (un Leviathan qui n'existe pas) : il s'efface au bout de 200 ticks. */
    private static AbyssCrystal looseCrystal(GameTestHelper helper, Vec3 at, UUID boundTo) {
        AbyssCrystal crystal = PikoEntities.ABYSS_CRYSTAL.get().create(helper.getLevel());
        helper.assertTrue(crystal != null, "un cristal neuf");
        crystal.setPos(helper.absoluteVec(at));
        crystal.bindTo(boundTo);
        helper.assertTrue(helper.getLevel().addFreshEntity(crystal), "le cristal est ajoute");
        assertTracked(helper, crystal);
        return crystal;
    }

    /**
     * Sous la moitie de ses PV, pas a la moitie pile, il passe en seconde phase : quatre cristaux naissent sur les socles, un au-dessus
     * de chacun, lies a lui, avec 20 PV ; on peut les viser, ils ne se laissent ni pousser ni tomber.
     */
    @GameTest(template = "empty7", batch = "leviathan_crystals_rise", timeoutTicks = 60)
    public static void crystalsRiseBelowHalf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        orCleanUp(cleanUp, () -> {
            leviathan.setHealth(600);
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.CALM, "calme au depart, pas " + leviathan.phase());
        });
        helper.runAfterDelay(5, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.CALM && leviathan.crystals().isEmpty(),
                    "a la moitie pile de ses PV, il est encore calme, sans cristal : " + leviathan.phase() + ", " + leviathan.crystals());
            leviathan.setHealth(590);
        }));
        helper.runAfterDelay(10, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.DEEP, "sous la moitie, seconde phase, pas " + leviathan.phase());
            helper.assertTrue(leviathan.crystals().size() == 4, "quatre cristaux lies, pas " + leviathan.crystals().size());
            helper.assertTrue(leviathan.loadedCrystals().size() == 4, "quatre cristaux charges, pas " + leviathan.loadedCrystals().size());
            Set<BlockPos> wanted = new HashSet<>();
            AbyssLayout.pedestals(leviathan.altar()).forEach(pedestal -> wanted.add(pedestal.above()));
            Set<BlockPos> found = new HashSet<>();
            for (AbyssCrystal crystal : leviathan.loadedCrystals()) {
                assertTracked(helper, crystal);
                found.add(crystal.blockPosition());
                helper.assertTrue(leviathan.crystals().contains(crystal.getUUID()), "le Leviathan garde l'UUID du cristal");
                helper.assertTrue(leviathan.getUUID().equals(crystal.boundTo()), "le cristal est lie au Leviathan : " + crystal.boundTo());
                helper.assertTrue(crystal.getHealth() == 20, "20 PV, pas " + crystal.getHealth());
                helper.assertTrue(crystal.beamTarget() == leviathan.getId(), "son rayon va au Leviathan (numero " + leviathan.getId() + ") : " + crystal.beamTarget());
                helper.assertTrue(crystal.getBbWidth() == 2 && crystal.getBbHeight() == 2, "2 x 2 : " + crystal.getBbWidth() + " x " + crystal.getBbHeight());
                helper.assertTrue(crystal.isPickable() && !crystal.isPushable() && crystal.isNoGravity(), "on peut le viser ; il ne se laisse ni pousser ni tomber");
                helper.assertTrue(crystal.shouldBeSaved(), "il est sauve avec son chunk");
            }
            helper.assertTrue(found.equals(wanted), "un cristal au-dessus de chaque socle : " + wanted + ", pas " + found);
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Chaque cristal le soigne de 0,5 % de ses PV max toutes les 20 ticks : quatre cristaux, 24 PV (1 200 x 0,005 x 4) a chaque soin,
     * toujours 20 ticks apres le precedent. Sans joueur autour de lui, ses PV max restent 1 200 : le groupe ne compte pas ici.
     */
    @GameTest(template = "empty7", batch = "leviathan_crystals_heal", timeoutTicks = 80)
    public static void crystalsHealLeviathan(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        List<Long> healTicks = new ArrayList<>();
        List<Float> gains = new ArrayList<>();
        float[] last = {500};
        helper.onEachTick(() -> {
            float now = leviathan.getHealth();
            if (now != last[0]) {
                healTicks.add(helper.getTick());
                gains.add(now - last[0]);
                last[0] = now;
            }
        });
        whenDeep(helper, leviathan, cleanUp, 500, () -> {});
        helper.runAtTickTime(65, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.getMaxHealth() == 1200, "ses PV max restent 1 200 : " + leviathan.getMaxHealth());
            helper.assertTrue(healTicks.size() >= 2, "au moins deux soins en 65 ticks : " + healTicks);
            for (float gain : gains) {
                helper.assertTrue(Math.abs(gain - 24) < 0.01, "chaque soin rend 24 PV (4 cristaux x 6), pas " + gains);
            }
            for (int i = 1; i < healTicks.size(); i++) {
                helper.assertTrue(healTicks.get(i) - healTicks.get(i - 1) == 20, "un soin toutes les 20 ticks : " + healTicks);
            }
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Quatre cristaux tues par A (cinq coups de 4 chacun : ils n'ont pas de delai entre deux coups) ne le soignent plus : 40 ticks plus
     * tard ses PV n'ont pas bouge, et le Leviathan ne les suit plus. A est hors du niveau (le coup direct lui est credite sans qu'on le
     * cherche) : aucun autre Leviathan ne le vise.
     */
    @GameTest(template = "empty7", batch = "leviathan_crystals_broken", timeoutTicks = 80)
    public static void brokenCrystalsStopHealing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        TestPlayer a = near(helper, leviathan, "boss_cristaux_casses", 3);
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        whenDeep(helper, leviathan, cleanUp, 500, () -> {
            for (AbyssCrystal crystal : List.copyOf(leviathan.loadedCrystals())) {
                for (int hit = 1; hit <= 4; hit++) {
                    helper.assertTrue(crystal.hurt(hit(helper, a), 4), "le coup " + hit + " de A est accepte, sans delai");
                    helper.assertTrue(crystal.isAlive() && crystal.getHealth() == 20 - 4 * hit, "il vit : " + (20 - 4 * hit) + " PV, pas " + crystal.getHealth());
                }
                helper.assertTrue(crystal.hurt(hit(helper, a), 4), "le cinquieme coup est accepte");
                helper.assertTrue(crystal.isRemoved(), "le cinquieme coup le brise");
            }
        });
        helper.runAfterDelay(3 + 45, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.getHealth() == 500, "sans cristal, aucun soin : " + leviathan.getHealth() + " PV");
            helper.assertTrue(leviathan.crystals().isEmpty(), "il ne suit plus aucun cristal : " + leviathan.crystals());
            helper.assertTrue(leviathan.loadedCrystals().isEmpty(), "aucun cristal charge : " + leviathan.loadedCrystals());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un cristal ne craint que les vrais joueurs : le coup d'un faux joueur (une machine) ou d'un projectile sans tireur est refuse, et
     * il garde ses 20 PV ; celui d'un vrai joueur passe.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void crystalIgnoresMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbyssCrystal crystal = looseCrystal(helper, new Vec3(1.5, 1, 1.5), UUID.randomUUID());
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "boss_cristal_machine", GameType.SURVIVAL);
        machine.setPos(crystal.position().add(3, 0, 0));
        TestPlayer real = new TestPlayer(level, "boss_cristal_joueur");
        real.moveTo(crystal.position().add(-3, 0, 0));
        Snowball ball = new Snowball(level, crystal.getX(), crystal.getY() + 1, crystal.getZ());
        try {
            helper.assertFalse(crystal.hurt(hit(helper, machine), 4), "le coup d'une machine est refuse");
            helper.assertFalse(crystal.hurt(level.damageSources().thrown(ball, null), 4), "un projectile sans tireur est refuse");
            helper.assertFalse(crystal.hurt(level.damageSources().generic(), 4), "un degat sans source est refuse");
            helper.assertTrue(crystal.isAlive() && crystal.getHealth() == 20, "il garde ses 20 PV : " + crystal.getHealth());
            helper.assertTrue(crystal.hurt(hit(helper, real), 4), "le coup d'un vrai joueur est accepte");
            helper.assertTrue(crystal.getHealth() == 16, "16 PV, pas " + crystal.getHealth());
        } finally {
            crystal.discard();
        }
        helper.succeed();
    }

    /** Il se brise sans exploser : de la pierre tout autour, une fois les cinq coups portes, est toujours la, et il n'en reste rien. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void crystalBreaksQuietly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbyssCrystal crystal = looseCrystal(helper, new Vec3(1.5, 1, 1.5), UUID.randomUUID());
        TestPlayer a = new TestPlayer(level, "boss_cristal_silence");
        a.moveTo(crystal.position().add(3, 0, 0));
        List<BlockPos> stones = List.of(new BlockPos(1, 0, 1), new BlockPos(0, 1, 1), new BlockPos(2, 1, 1), new BlockPos(1, 2, 1));
        stones.forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        try {
            for (int hit = 1; hit <= 5; hit++) {
                helper.assertTrue(crystal.hurt(hit(helper, a), 4), "le coup " + hit + " est accepte");
            }
            helper.assertTrue(crystal.isRemoved(), "le cinquieme coup le brise");
            for (BlockPos pos : stones) {
                helper.assertBlockPresent(Blocks.STONE, pos);
            }
        } finally {
            crystal.discard();
            stones.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        }
        helper.succeed();
    }

    /**
     * Au repos, le Leviathan renvoie ses cristaux et reprend sa premiere phase : aucun cristal lie, plus un seul dans le niveau, calme ;
     * et tant qu'il se repose, sous la moitie de ses PV, il ne repasse pas en seconde phase.
     */
    @GameTest(template = "empty7", batch = "leviathan_crystals_rest", timeoutTicks = 60)
    public static void restDismissesCrystals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        List<AbyssCrystal> risen = new ArrayList<>();
        whenDeep(helper, leviathan, cleanUp, 590, () -> {
            risen.addAll(leviathan.loadedCrystals());
            leviathan.startRest();
            helper.assertTrue(leviathan.crystals().isEmpty(), "au repos, aucun cristal lie : " + leviathan.crystals());
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.CALM, "il repart en premiere phase, pas " + leviathan.phase());
            for (AbyssCrystal crystal : risen) {
                helper.assertTrue(crystal.isRemoved() && level.getEntity(crystal.getUUID()) == null, "le cristal est retire du niveau");
            }
        });
        helper.runAfterDelay(3 + 10, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.isResting(), "il se repose");
            helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.CALM && leviathan.crystals().isEmpty() && leviathan.loadedCrystals().isEmpty(),
                    "au repos, sous la moitie de ses PV, il reste calme et sans cristal : " + leviathan.phase() + ", " + leviathan.crystals());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Mort, le Leviathan emporte ses cristaux. */
    @GameTest(template = "empty7", batch = "leviathan_crystals_death", timeoutTicks = 60)
    public static void deathDismissesCrystals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        List<AbyssCrystal> risen = new ArrayList<>();
        whenDeep(helper, leviathan, cleanUp, 590, () -> {
            risen.addAll(leviathan.loadedCrystals());
            leviathan.kill();
            helper.assertTrue(leviathan.isDeadOrDying(), "le Leviathan est mort");
            for (AbyssCrystal crystal : risen) {
                helper.assertTrue(crystal.isRemoved() && level.getEntity(crystal.getUUID()) == null, "a sa mort, le cristal disparait avec lui");
            }
            cleanUp.run();
            helper.succeed();
        });
    }

    /**
     * Sauve puis relu (le chunk se decharge, ou le serveur redemarre) en seconde phase, il garde ses quatre cristaux : la phase et les
     * UUID sont gardes. Tant que ses cristaux ne sont pas revenus (leur chunk se charge a part) il ne se soigne pas, et ne les
     * compte pas pour casses ; revenus, relus lies a lui, le soin reprend et leur rayon retrouve son nouveau numero.
     */
    @GameTest(template = "empty7", batch = "leviathan_crystals_save", timeoutTicks = 100)
    public static void crystalsSurviveSaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        VoidLeviathan leviathan = deepLeviathan(helper, spot);
        List<Entity> back = new ArrayList<>();
        Runnable cleanUp = crystalCleanUp(level, spot, leviathan);
        VoidLeviathan[] copy = new VoidLeviathan[1];
        List<CompoundTag> crystalTags = new ArrayList<>();
        Set<UUID> ids = new HashSet<>();
        whenDeep(helper, leviathan, cleanUp, 500, () -> {
            ids.addAll(leviathan.crystals());
            helper.assertTrue(ids.size() == 4, "quatre UUID, pas " + ids);
            CompoundTag saved = leviathan.saveWithoutId(new CompoundTag());
            for (AbyssCrystal crystal : leviathan.loadedCrystals()) {
                crystalTags.add(crystal.saveWithoutId(new CompoundTag()));
                crystal.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            }
            leviathan.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            copy[0] = PikoEntities.VOID_LEVIATHAN.get().create(level);
            helper.assertTrue(copy[0] != null, "un Leviathan neuf");
            copy[0].load(saved);
            helper.assertTrue(copy[0].phase() == VoidLeviathan.Phase.DEEP, "relu en seconde phase, pas " + copy[0].phase());
            helper.assertTrue(copy[0].crystals().equals(ids), "relu avec ses quatre UUID : " + copy[0].crystals());
            helper.assertTrue(level.addFreshEntity(copy[0]), "le Leviathan relu revient le premier");
        });
        Runnable cleanUpCopy = () -> {
            cleanUp.run();
            if (copy[0] != null) {
                copy[0].loadedCrystals().forEach(Entity::discard);
                copy[0].discard();
            }
            back.forEach(Entity::discard);
        };
        helper.runAfterDelay(3 + 25, () -> orCleanUp(cleanUpCopy, () -> {
            helper.assertTrue(copy[0].getHealth() == 500, "ses cristaux ne sont pas revenus : aucun soin, " + copy[0].getHealth() + " PV");
            helper.assertTrue(copy[0].phase() == VoidLeviathan.Phase.DEEP && copy[0].crystals().equals(ids),
                    "des cristaux pas charges ne sont pas des cristaux casses : " + copy[0].crystals());
            for (CompoundTag tag : crystalTags) {
                AbyssCrystal crystal = PikoEntities.ABYSS_CRYSTAL.get().create(level);
                helper.assertTrue(crystal != null, "un cristal neuf");
                crystal.load(tag);
                helper.assertTrue(copy[0].getUUID().equals(crystal.boundTo()) && crystal.getHealth() == 20,
                        "le cristal relu lui est lie, avec ses PV : " + crystal.boundTo() + ", " + crystal.getHealth());
                helper.assertTrue(level.addFreshEntity(crystal), "le cristal relu revient");
                back.add(crystal);
            }
        }));
        helper.runAfterDelay(3 + 25 + 25, () -> orCleanUp(cleanUpCopy, () -> {
            helper.assertTrue(copy[0].loadedCrystals().size() == 4, "ses quatre cristaux sont retrouves : " + copy[0].loadedCrystals().size());
            helper.assertTrue(Math.abs(copy[0].getHealth() - 524) < 0.01, "le soin reprend : 500 + 24 = 524 PV, pas " + copy[0].getHealth());
            for (Entity crystal : back) {
                helper.assertTrue(((AbyssCrystal) crystal).beamTarget() == copy[0].getId(), "le rayon va au Leviathan relu : " + ((AbyssCrystal) crystal).beamTarget());
            }
            cleanUpCopy.run();
            helper.succeed();
        }));
    }

    /**
     * Un cristal lie a un Leviathan introuvable (ici, un UUID qui n'est a personne) compte 200 ticks, puis disparait : il est encore la
     * au tick 190 et il n'y est plus au tick 215.
     */
    @GameTest(template = "empty", timeoutTicks = 260)
    public static void orphanCrystalFades(GameTestHelper helper) {
        AbyssCrystal crystal = looseCrystal(helper, new Vec3(1.5, 1, 1.5), UUID.randomUUID());
        helper.runAfterDelay(190, () -> orCleanUp(crystal::discard, () -> {
            helper.assertTrue(crystal.isAlive(), "a 190 ticks, il est encore la");
        }));
        helper.runAfterDelay(215, () -> orCleanUp(crystal::discard, () -> {
            helper.assertTrue(crystal.isRemoved(), "a 215 ticks, son Leviathan reste introuvable : il a disparu");
            helper.succeed();
        }));
    }

    /**
     * Un Leviathan qui ne le compte plus parmi ses cristaux (renvoye au repos pendant que le cristal etait dans un chunk decharge) ne le
     * retient pas non plus : le cristal, lie a lui, vivant a 64 blocs, s'efface comme un orphelin.
     */
    @GameTest(template = "empty7", timeoutTicks = 260)
    public static void crystalNotClaimedByItsLeviathanFades(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        leviathan.setNoAi(true);
        AbyssCrystal crystal = looseCrystal(helper, new Vec3(1.5, 1, 5.5), leviathan.getUUID());
        Runnable cleanUp = () -> {
            crystal.discard();
            leviathan.discard();
        };
        helper.runAfterDelay(190, () -> orCleanUp(cleanUp, () -> helper.assertTrue(crystal.isAlive(), "a 190 ticks, il est encore la")));
        helper.runAfterDelay(215, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(crystal.isRemoved(), "son Leviathan vit, a quelques blocs, mais ne le compte pas : il a disparu");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le tourbillon : A, a 3 blocs a l'est du centre de la plateforme, ne sent rien pendant les 30 ticks de l'annonce ; ensuite, il est
     * tire vers l'est (loin du centre, le bord le plus proche), 0,06 a chaque tick pendant 80 ticks, puis plus rien. A n'a jamais frappe
     * le Leviathan, et le tourbillon le met en danger : le retour d'arene le ramenerait. Il vole (neuf chunks forces) et il vise A,
     * qui est dans le niveau : le test est seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_whirlpool_push", timeoutTicks = 140)
    public static void whirlpoolPushesTowardTheEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = fighterAt(helper, "boss_tourbillon_a", Vec3.atBottomCenterOf(leviathan.home()).add(3, 0, 0));
        Runnable cleanUp = () -> {
            a.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        List<Long> pushes = new ArrayList<>();
        double[] lastX = {0};
        helper.onEachTick(() -> {
            double x = a.getDeltaMovement().x;
            if (x != lastX[0]) {
                pushes.add(helper.getTick());
                lastX[0] = x;
            }
        });
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.getDeltaMovement().x == 0 && a.getDeltaMovement().z == 0, "A est immobile au depart : " + a.getDeltaMovement());
            leviathan.moves().startWhirlpool();
            helper.assertTrue(leviathan.moves().isWhirlpoolActive(), "le tourbillon est annonce");
        });
        helper.runAfterDelay(VoidLeviathan.WHIRLPOOL_WARNING - 1, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().isWhirlpoolActive(), "l'annonce dure encore");
            helper.assertTrue(a.getDeltaMovement().x == 0 && a.getDeltaMovement().z == 0, "pendant l'annonce, A ne sent rien : " + a.getDeltaMovement());
        }));
        helper.runAfterDelay(VoidLeviathan.WHIRLPOOL_WARNING + 1, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.getDeltaMovement().x > 0, "le tourbillon tire A vers l'est : " + a.getDeltaMovement());
            helper.assertTrue(a.getDeltaMovement().z == 0, "droit vers l'est, pas de cote : " + a.getDeltaMovement());
        }));
        helper.runAtTickTime(VoidLeviathan.WHIRLPOOL_WARNING + VoidLeviathan.WHIRLPOOL_TICKS + 10, () -> orCleanUp(cleanUp, () -> {
            helper.assertFalse(leviathan.moves().isWhirlpoolActive(), "le tourbillon est fini");
            Vec3 pulled = a.getDeltaMovement();
            helper.assertTrue(Math.abs(pulled.x - VoidLeviathan.WHIRLPOOL_TICKS * VoidLeviathan.WHIRLPOOL_PULL) < 0.01,
                    "80 ticks a 0,06 : " + (VoidLeviathan.WHIRLPOOL_TICKS * VoidLeviathan.WHIRLPOOL_PULL) + " vers l'est, pas " + pulled.x);
            helper.assertTrue(pushes.size() == VoidLeviathan.WHIRLPOOL_TICKS, "A est tire a 80 ticks, pas " + pushes.size() + " : " + pushes);
            long first = pushes.get(0), last = pushes.get(pushes.size() - 1);
            helper.assertTrue(first >= VoidLeviathan.WHIRLPOOL_WARNING && first <= VoidLeviathan.WHIRLPOOL_WARNING + 2,
                    "la premiere poussee suit l'annonce de 30 ticks : tick " + first);
            helper.assertTrue(last - first == VoidLeviathan.WHIRLPOOL_TICKS - 1, "80 ticks de suite : du tick " + first + " au tick " + last);
            // en danger : tombe sous l'arene, il est ramene bien qu'il n'ait rien frappe
            double deep = leviathan.arenaFloorY() - 20;
            a.moveTo(a.getX(), deep, a.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(a.blockPosition().equals(leviathan.returnPoint()), "A, pousse par le tourbillon, est ramene en " + leviathan.returnPoint() + ", pas en " + a.blockPosition());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le tourbillon ne touche ni un joueur en creatif ni un spectateur : leur vitesse reste nulle tout du long, pendant que B, en
     * survie, est tire (sans lui, on ne saurait pas que le tourbillon a tourne). Seul de son lot, comme celui qui le precede.
     */
    @GameTest(template = "empty7", batch = "leviathan_whirlpool_spare", timeoutTicks = 80)
    public static void whirlpoolSparesCreativeAndSpectators(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 center = Vec3.atBottomCenterOf(leviathan.home());
        TestPlayer creative = fighterAt(helper, "boss_tourbillon_creatif", center.add(3, 0, 0));
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer spectator = fighterAt(helper, "boss_tourbillon_spectateur", center.add(-3, 0, 0));
        spectator.setGameMode(GameType.SPECTATOR);
        TestPlayer b = fighterAt(helper, "boss_tourbillon_b", center.add(0, 0, 3));
        Runnable cleanUp = () -> {
            creative.leave();
            spectator.leave();
            b.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> leviathan.moves().startWhirlpool());
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(creative.getDeltaMovement().x == 0 && creative.getDeltaMovement().z == 0, "le joueur en creatif n'est pas tire : " + creative.getDeltaMovement());
            helper.assertTrue(spectator.getDeltaMovement().x == 0 && spectator.getDeltaMovement().z == 0, "le spectateur n'est pas tire : " + spectator.getDeltaMovement());
        }));
        helper.runAtTickTime(VoidLeviathan.WHIRLPOOL_WARNING + 25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().isWhirlpoolActive(), "le tourbillon tire");
            helper.assertTrue(b.getDeltaMovement().z > 0 && b.getDeltaMovement().x == 0, "B, en survie, est tire vers le sud (loin du centre) : " + b.getDeltaMovement());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le rythme du tourbillon, avec A pour cible (des PV en masse : la plongee, la morsure, la passe et le souffle le visent aussi) :
     * le premier ne vient pas des l'entree en seconde phase, mais 400 ticks apres, des qu'aucune plongee ni passe n'est en cours (il
     * passe avant les autres attaques) ; il dure 110 ticks, l'annonce et la poussee, et pendant ce temps ni plongee ni passe ne part.
     * Il vole : les chunks sont forces sur deux chunks autour (cristaux compris), test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_whirlpool_rhythm", timeoutTicks = 760)
    public static void whirlpoolWaitsItsTurn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, CRYSTAL_REACH, true);
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = sturdy(fighterAt(helper, "boss_tourbillon_rythme", Vec3.atBottomCenterOf(leviathan.home()).add(4, 0, 0)));
        Runnable cleanUp = () -> {
            a.leave();
            leviathan.loadedCrystals().forEach(Entity::discard);
            leviathan.discard();
            forceChunks(level, spot, CRYSTAL_REACH, false);
        };
        orCleanUp(cleanUp, () -> leviathan.setHealth(590));
        long[] seen = {-1, -1};
        boolean[] was = {false};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long tick = helper.getTick();
            boolean active = leviathan.moves().isWhirlpoolActive();
            if (active && !was[0] && seen[0] < 0) {
                seen[0] = tick;
            } else if (!active && was[0] && seen[0] >= 0 && seen[1] < 0) {
                seen[1] = tick;
            }
            was[0] = active;
            helper.assertFalse(active && (leviathan.moves().pendingDive() != null || leviathan.moves().isPassing()),
                    "ni plongee ni passe pendant un tourbillon, au tick " + tick);
            if (seen[1] >= 0) {
                helper.assertTrue(leviathan.phase() == VoidLeviathan.Phase.DEEP, "seconde phase, pas " + leviathan.phase());
                helper.assertTrue(seen[0] >= VoidLeviathan.WHIRLPOOL_EVERY - 2, "pas de tourbillon avant 400 ticks : le premier au tick " + seen[0]);
                helper.assertTrue(seen[0] <= VoidLeviathan.WHIRLPOOL_EVERY + 200, "il vient des qu'aucune plongee ni passe ne tient la place : tick " + seen[0]);
                // il decide et annonce dans le meme tick ; sa derniere poussee le clot : vu actif a 109 fins de tick de suite, pas 110
                helper.assertTrue(seen[1] - seen[0] == VoidLeviathan.WHIRLPOOL_WARNING + VoidLeviathan.WHIRLPOOL_TICKS - 1,
                        "annonce et poussee : 110 ticks, du tick " + seen[0] + " au tick " + seen[1]);
                cleanUp.run();
                helper.succeed();
            }
        }));
        helper.runAtTickTime(740, () -> orCleanUp(cleanUp, () -> helper.fail("aucun tourbillon fini avant le tick 740 : commence au tick " + seen[0] + ", fini au tick " + seen[1])));
    }
}
