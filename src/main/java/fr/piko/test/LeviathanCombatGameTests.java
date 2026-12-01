package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.joined;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.BossTestKit.sturdyAt;
import static fr.piko.test.LeviathanTestKit.BOSS;
import static fr.piko.test.LeviathanTestKit.leviathan;

import fr.piko.Piko;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.leviathan.LeviathanDive;
import fr.piko.stellaria.boss.leviathan.LeviathanMoves;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les attaques du Leviathan du neant : plongee, morsure, passe, souffle, leur rythme, et le retour d'arene des joueurs qu'elles poussent. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class LeviathanCombatGameTests {
    // ------------------------------------------------------------------------------------------------ plongee, morsure, souffle

    /**
     * Une plongee annoncee : A est sur la ligne, B a 4 blocs d'elle. Pendant les 30 ticks de l'annonce personne n'est touche ; a la fin
     * de la plongee, A a pris 14 et un recul de 2 hors de la ligne, une seule fois, et B rien. A, qui n'a jamais frappe le Leviathan,
     * est en danger : tombe sous l'arene, il est ramene (pas B). La ligne de 20 blocs sort de la boite : les neuf chunks autour sont
     * forces, et le test est seul de son lot (la plongee traverse les tests voisins).
     */
    @GameTest(template = "empty7", batch = "leviathan_dive", timeoutTicks = 120)
    public static void diveHitsOnLineOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 from = helper.absoluteVec(new Vec3(-6.5, 3, 1.5));
        Vec3 to = helper.absoluteVec(new Vec3(13.5, 3, 1.5));
        TestPlayer a = fighterAt(helper, "boss_plongee_a", helper.absoluteVec(new Vec3(3.5, 2, 1.5)));
        TestPlayer b = fighterAt(helper, "boss_plongee_b", helper.absoluteVec(new Vec3(3.5, 2, 5.5)));
        Runnable cleanUp = () -> {
            a.leave();
            b.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> {
            leviathan.setPos(from);
            leviathan.moves().startDive(from, to);
            LeviathanDive.Dive dive = leviathan.moves().pendingDive();
            helper.assertTrue(dive != null && dive.from().equals(from) && dive.to().equals(to) && dive.warningLeft() == LeviathanMoves.DIVE_WARNING,
                    "la plongee est annoncee, pour " + LeviathanMoves.DIVE_WARNING + " ticks : " + dive);
        });
        helper.runAfterDelay(LeviathanMoves.DIVE_WARNING - 1, () -> orCleanUp(cleanUp, () -> {
            LeviathanDive.Dive dive = leviathan.moves().pendingDive();
            helper.assertTrue(dive != null && dive.warningLeft() > 0, "l'annonce dure encore : " + dive);
            helper.assertTrue(leviathan.position().distanceTo(from) < 0.01, "il attend au depart de la ligne : " + leviathan.position());
            helper.assertTrue(a.getHealth() == 20 && b.getHealth() == 20, "pendant l'annonce, personne n'est touche : A " + a.getHealth() + ", B " + b.getHealth());
        }));
        helper.runAfterDelay(LeviathanMoves.DIVE_WARNING + 25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().pendingDive() == null, "la plongee est finie : " + leviathan.moves().pendingDive());
            helper.assertTrue(a.getHealth() == 6, "A, sur la ligne, a pris 14 une seule fois : 6 PV, pas " + a.getHealth());
            helper.assertTrue(b.getHealth() == 20, "B, a 4 blocs de la ligne, est intact : " + b.getHealth());
            Vec3 pushed = a.getDeltaMovement();
            helper.assertTrue(Math.abs(pushed.z) >= 1.5 && Math.abs(pushed.x) <= 0.5,
                    "A est repousse de 2 hors de la ligne (qui suit x) : " + pushed);
            // A n'a jamais frappe : sans le danger, il resterait la ou il tombe
            double deep = leviathan.arenaFloorY() - 20;
            a.moveTo(a.getX(), deep, a.getZ());
            b.moveTo(b.getX(), deep, b.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(a.blockPosition().equals(leviathan.returnPoint()),
                    "A, en danger, est ramene au point de retour " + leviathan.returnPoint() + ", pas en " + a.blockPosition());
            helper.assertTrue(b.getY() == deep && b.getHealth() == 20, "B, que la plongee n'a pas touche, reste ou il est : " + b.position());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * La ligne d'une plongee passe par la cible, a hauteur de ses pieds + 1, et ses deux bouts sont a 18 blocs du centre, a
     * l'horizontale : le Leviathan ne sort pas de son arene, pour une cible a 20 blocs du centre comme pour une cible au centre.
     * Il part du bout le plus proche de lui.
     */
    @GameTest(template = "empty")
    public static void diveStaysInArena(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20261120L);
        Vec3 home = new Vec3(100.5, 60, -40.5);
        for (int i = 0; i <= 20; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = i == 0 ? 0 : random.nextDouble() * 20;
            Vec3 target = new Vec3(home.x + Math.cos(angle) * radius, 55 + random.nextDouble() * 4, home.z + Math.sin(angle) * radius);
            Vec3 leviathan = new Vec3(home.x + (random.nextDouble() - 0.5) * 28, 66, home.z + (random.nextDouble() - 0.5) * 28);
            LeviathanDive.Dive dive = LeviathanMoves.aimDive(home, target, leviathan);
            helper.assertTrue(dive.warningLeft() == LeviathanMoves.DIVE_WARNING, "elle est annoncee pour 30 ticks : " + dive);
            for (Vec3 end : List.of(dive.from(), dive.to())) {
                double flat = Math.sqrt(Mth.lengthSquared(end.x - home.x, end.z - home.z));
                helper.assertTrue(Math.abs(flat - LeviathanMoves.DIVE_REACH) < 1e-6, "un bout de la ligne est a 18 blocs du centre, pas a " + flat + " (cible a " + radius + ")");
                helper.assertTrue(Math.abs(end.y - (target.y + 1)) < 1e-9, "la ligne est a hauteur des pieds de la cible + 1 : " + end.y + " pour des pieds a " + target.y);
            }
            Vec3 line = dive.to().subtract(dive.from());
            Vec3 aside = target.subtract(dive.from());
            double off = Math.abs(line.x * aside.z - line.z * aside.x) / Math.sqrt(line.x * line.x + line.z * line.z);
            helper.assertTrue(off < 1e-6, "la ligne passe par la cible, a " + off + " bloc d'elle");
            helper.assertTrue(dive.from().distanceToSqr(leviathan) <= dive.to().distanceToSqr(leviathan), "il part du bout le plus proche de lui : " + dive);
        }
        helper.succeed();
    }

    /**
     * La morsure : A a 2 blocs de la tete prend 12 ; tout de suite apres, le delai n'est pas passe. Un joueur a 6 blocs n'est pas mordu,
     * ni A pendant une plongee annoncee. Le delai est de 40 ticks : refuse a 39, accepte a 41. Sans IA, le Leviathan reste en place ;
     * les joueurs ne sont pas dans le niveau (la morsure prend le joueur en parametre), ils n'y croisent aucun autre test.
     */
    @GameTest(template = "empty7", timeoutTicks = 60)
    public static void biteHurtsNearPlayer(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        VoidLeviathan diving = leviathan(helper);
        leviathan.setNoAi(true);
        diving.setNoAi(true);
        TestPlayer a = near(helper, leviathan, "boss_morsure_a", 2);
        TestPlayer far = near(helper, leviathan, "boss_morsure_loin", 6);
        for (TestPlayer player : List.of(a, far)) {
            player.setGameMode(GameType.SURVIVAL);
            player.settle();
        }
        Runnable cleanUp = () -> {
            leviathan.discard();
            diving.discard();
        };
        orCleanUp(cleanUp, () -> {
            helper.assertFalse(leviathan.moves().tryBite(far), "a 6 blocs de la tete, personne n'est mordu");
            helper.assertTrue(far.getHealth() == 20, "le joueur loin garde ses PV : " + far.getHealth());
            diving.moves().startDive(diving.position(), diving.position().add(10, 0, 0));
            helper.assertFalse(diving.moves().tryBite(a), "pas de morsure pendant une plongee");
            helper.assertTrue(a.getHealth() == 20, "A est intact : " + a.getHealth());
            helper.assertTrue(leviathan.moves().tryBite(a), "A, a 2 blocs de la tete, est mordu");
            helper.assertTrue(a.getHealth() == 8, "la morsure fait 12 : 8 PV, pas " + a.getHealth());
            helper.assertFalse(leviathan.moves().tryBite(a), "tout de suite apres, le delai n'est pas passe");
            helper.assertTrue(a.getHealth() == 8, "pas de seconde morsure : " + a.getHealth());
        });
        helper.runAfterDelay(LeviathanMoves.BITE_COOLDOWN - 1, () -> orCleanUp(cleanUp, () -> {
            a.setHealth(20);
            a.settle();
            helper.assertFalse(leviathan.moves().tryBite(a), "39 ticks apres, le delai n'est toujours pas passe");
            helper.assertTrue(a.getHealth() == 20, "A est intact : " + a.getHealth());
        }));
        helper.runAfterDelay(LeviathanMoves.BITE_COOLDOWN + 1, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().tryBite(a), "41 ticks apres, il mord a nouveau");
            helper.assertTrue(a.getHealth() == 8, "12 de plus : 8 PV, pas " + a.getHealth());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Hors passe, la morsure ne part pas : chaque attaque s'annonce au moins une seconde avant de toucher. A, joueur vise (la liste se
     * rafraichit au tick 20) qui reste a 2 blocs de sa tete en vol, n'est pas mordu : il est trop pres pour qu'il lance une passe. Une
     * passe annoncee sur lui au tick 50 ne le mord pas avant 20 ticks ; apres, A est mordu une fois, la passe finit, le delai de morsure
     * court (une morsure demandee est refusee), et plus rien ne le mord, meme a 2 blocs, une fois le delai passe. Un joueur en creatif
     * et un spectateur ne sont pas vises. Il vole : neuf chunks forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_bite", timeoutTicks = 140)
    public static void biteFollowsTargetedPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 head = leviathan.position();
        TestPlayer a = sturdy(fighterAt(helper, "boss_morsure_vol", head.add(2, 0, 0)));
        // ni creatif, ni spectateur : ils ne sont pas vises
        TestPlayer creative = fighterAt(helper, "boss_vise_creatif", head.add(4, 0, 2));
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer spectator = fighterAt(helper, "boss_vise_spectateur", head.add(4, 0, -2));
        spectator.setGameMode(GameType.SPECTATOR);
        Runnable cleanUp = () -> {
            a.leave();
            creative.leave();
            spectator.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        long[] bitten = {-1};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            a.moveTo(leviathan.getX() + 2, leviathan.getY(), leviathan.getZ());
            if (bitten[0] < 0 && a.getHealth() < 1000) {
                bitten[0] = helper.getTick();
            }
        }));
        helper.runAtTickTime(30, () -> orCleanUp(cleanUp, () -> {
            List<ServerPlayer> targets = leviathan.moves().targets();
            helper.assertTrue(targets.contains(a), "A est un joueur vise : " + targets);
            helper.assertFalse(targets.contains(creative), "un joueur en creatif n'est pas vise");
            helper.assertFalse(targets.contains(spectator), "un spectateur n'est pas vise");
            helper.assertTrue(a.getHealth() == 1000, "hors passe, A n'est pas mordu, meme a 2 blocs de la tete : " + a.getHealth() + " PV");
        }));
        helper.runAtTickTime(50, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.getHealth() == 1000, "toujours pas mordu hors passe : " + a.getHealth() + " PV");
            helper.assertTrue(leviathan.moves().startPass(a), "la passe est annoncee sur A");
        }));
        helper.runAtTickTime(50 + LeviathanMoves.PASS_WARNING - 2, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().isPassing() && bitten[0] < 0 && a.getHealth() == 1000, "l'annonce dure encore : A n'est pas mordu");
        }));
        helper.runAtTickTime(80, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(bitten[0] >= 50 + LeviathanMoves.PASS_WARNING && bitten[0] <= 50 + LeviathanMoves.PASS_WARNING + 3,
                    "A est mordu 20 ticks apres l'annonce : tick " + bitten[0]);
            helper.assertTrue(a.getHealth() == 1000 - LeviathanMoves.BITE_DAMAGE, "mordu une fois : " + a.getHealth() + " PV");
            helper.assertFalse(leviathan.moves().isPassing(), "la passe a fini a la morsure");
            helper.assertFalse(leviathan.moves().tryBite(a), "le delai de morsure court");
        }));
        helper.runAtTickTime(125, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.getHealth() == 1000 - LeviathanMoves.BITE_DAMAGE,
                    "le delai est passe, mais sans passe plus de morsure : " + a.getHealth() + " PV");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Une plongee decidee n'est annoncee qu'une fois la tete arrivee a son depart : tant qu'elle y vole (ici 28 blocs, au moins 37 ticks),
     * rien n'est annonce, et il ne mord donc pas. A, joueur vise qui reste a 2 blocs de la tete, n'est pas mordu, et une morsure
     * demandee est refusee. Il vole : les chunks sont forces sur deux chunks autour, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_approach", timeoutTicks = 60)
    public static void noBiteDuringDiveApproach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 2, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 head = leviathan.position();
        Vec3 from = head.add(28, 0, 0), to = from.add(0, 0, 20);
        TestPlayer a = sturdy(fighterAt(helper, "boss_approche", head.add(2, 0, 0)));
        Runnable cleanUp = () -> {
            a.leave();
            leviathan.discard();
            forceChunks(level, spot, 2, false);
        };
        orCleanUp(cleanUp, () -> leviathan.moves().planDive(from, to));
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> a.moveTo(leviathan.getX() + 2, leviathan.getY(), leviathan.getZ())));
        helper.runAtTickTime(10, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().pendingDive() == null, "il vole encore jusqu'au depart : rien n'est annonce");
            helper.assertFalse(leviathan.moves().tryBite(a), "A est a portee, mais la plongee est en cours : pas de morsure");
            helper.assertTrue(a.getHealth() == 1000, "A est intact : " + a.getHealth() + " PV");
        }));
        helper.runAtTickTime(28, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().pendingDive() == null, "il vole encore jusqu'au depart : rien n'est annonce");
            helper.assertTrue(leviathan.moves().targets().contains(a), "A est un joueur vise (la liste est rafraichie au tick 20)");
            helper.assertTrue(a.getHealth() == 1000, "A, a 2 blocs de la tete pendant l'approche, n'est pas mordu : " + a.getHealth() + " PV");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le souffle : quatre nuages le long d'un cone vers A, a 3 ; 5,5 ; 8 et 10,5 blocs de la tete, de 1,5 a 3 de rayon, 160 ticks.
     * A, dans deux nuages, a l'Obscurite et prend 2 (une seule fois) toutes les 20 ticks ; B, derriere la tete, hors des nuages, rien.
     * Il vole : les neuf chunks sont forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_breath", timeoutTicks = 80)
    public static void breathDarkensAndHurts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 head = leviathan.position();
        TestPlayer a = fighterAt(helper, "boss_souffle_a", head.add(4.2, 0, 0));
        TestPlayer b = fighterAt(helper, "boss_souffle_b", head.add(-6, 0, 0));
        Runnable cleanUp = () -> {
            a.leave();
            b.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> {
            List<AreaEffectCloud> clouds = leviathan.moves().breathAt(a.position());
            helper.assertTrue(clouds.size() == LeviathanMoves.BREATH_CLOUDS, "quatre nuages, pas " + clouds.size());
            for (int i = 0; i < clouds.size(); i++) {
                AreaEffectCloud cloud = clouds.get(i);
                double along = 3 + 2.5 * i;
                helper.assertTrue(Math.abs(cloud.getX() - (head.x + along)) < 1e-6 && Math.abs(cloud.getZ() - head.z) < 1e-6 && cloud.getY() == a.getY(),
                        "le nuage " + i + " est a " + along + " blocs de la tete, vers A : " + cloud.position());
                helper.assertTrue(Math.abs(cloud.getRadius() - (1.5 + 0.5 * i)) < 1e-6, "le nuage " + i + " a un rayon de " + (1.5 + 0.5 * i) + ", pas " + cloud.getRadius());
                helper.assertTrue(cloud.getDuration() == LeviathanMoves.BREATH_DURATION && cloud.getWaitTime() == 0, "il dure 160 ticks et n'attend pas : "
                        + cloud.getDuration() + ", attente " + cloud.getWaitTime());
                helper.assertTrue(cloud.getOwner() == leviathan, "son proprietaire est le Leviathan : " + cloud.getOwner());
                helper.assertTrue(level.getEntity(cloud.getUUID()) == cloud, "le nuage " + i + " est dans le niveau");
            }
            helper.assertTrue(a.getHealth() == 20 && !a.hasEffect(MobEffects.DARKNESS), "rien avant l'effet des nuages");
        });
        helper.runAfterDelay(25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.hasEffect(MobEffects.DARKNESS), "A, dans un nuage, est dans l'Obscurite");
            helper.assertTrue(a.getEffect(MobEffects.DARKNESS).getDuration() <= 60, "l'Obscurite dure 60 ticks : " + a.getEffect(MobEffects.DARKNESS).getDuration());
            helper.assertTrue(a.getHealth() == 18, "A prend 2 en 20 ticks, une fois malgre ses deux nuages : 18 PV, pas " + a.getHealth());
            helper.assertTrue(b.getHealth() == 20 && !b.hasEffect(MobEffects.DARKNESS), "B, hors des nuages, n'a rien : " + b.getHealth());
        }));
        helper.runAfterDelay(45, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.getHealth() == 16, "toutes les 20 ticks : 16 PV, pas " + a.getHealth());
            helper.assertTrue(b.getHealth() == 20, "B est intact : " + b.getHealth());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le souffle previent avant d'aveugler, comme avant de blesser : ses nuages sont visuels, ils ne donnent rien eux-memes. A, dans
     * deux nuages, n'a ni l'Obscurite ni de degats 10 ticks apres le souffle ; l'Obscurite arrive avec le premier coup, 20 ticks apres,
     * pour 60 ticks. Un joueur sur une plateforme au-dessus du vide ne doit pas etre aveugle sans avoir pu reculer. Il vole : les neuf
     * chunks sont forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_breath_wait", timeoutTicks = 60)
    public static void breathWaitsBeforeDarkness(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 head = leviathan.position();
        TestPlayer a = fighterAt(helper, "boss_souffle_attente", head.add(4.2, 0, 0));
        Runnable cleanUp = () -> {
            a.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().breathAt(a.position()).size() == LeviathanMoves.BREATH_CLOUDS, "quatre nuages");
            helper.assertFalse(a.hasEffect(MobEffects.DARKNESS), "rien au moment du souffle");
        });
        helper.runAfterDelay(10, () -> orCleanUp(cleanUp, () -> {
            helper.assertFalse(a.hasEffect(MobEffects.DARKNESS), "10 ticks apres le souffle, A est dans ses nuages mais pas encore aveugle");
            helper.assertTrue(a.getHealth() == 20, "ni blesse : " + a.getHealth());
        }));
        helper.runAfterDelay(25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(a.hasEffect(MobEffects.DARKNESS), "25 ticks apres, avec le premier coup, A est dans l'Obscurite");
            helper.assertTrue(a.getEffect(MobEffects.DARKNESS).getDuration() <= 60, "pour 60 ticks : " + a.getEffect(MobEffects.DARKNESS).getDuration());
            helper.assertTrue(a.getHealth() == 18, "et il a pris 2 : " + a.getHealth());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un joueur en creatif dans les nuages n'a ni degats ni Obscurite pendant 60 ticks (les nuages en donnaient a tout ce qui vit,
     * seuls les spectateurs en etaient exclus), alors que le temoin, un joueur en survie dans les memes nuages, a les deux. Il vole :
     * neuf chunks forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_breath_creative", timeoutTicks = 100)
    public static void breathSparesCreative(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 head = leviathan.position();
        TestPlayer creative = fighterAt(helper, "boss_souffle_creatif", head.add(4.2, 0, 0));
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer witness = fighterAt(helper, "boss_souffle_temoin", head.add(6, 0, 0));
        Runnable cleanUp = () -> {
            creative.leave();
            witness.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> helper.assertTrue(leviathan.moves().breathAt(creative.position()).size() == LeviathanMoves.BREATH_CLOUDS, "quatre nuages"));
        helper.runAfterDelay(25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(witness.hasEffect(MobEffects.DARKNESS) && witness.getHealth() < 20, "le temoin, en survie dans les nuages, est aveugle et blesse : "
                    + witness.getHealth() + " PV");
            helper.assertFalse(creative.hasEffect(MobEffects.DARKNESS), "le joueur en creatif n'est pas aveugle");
            helper.assertTrue(creative.getHealth() == 20, "ni blesse : " + creative.getHealth());
        }));
        helper.runAfterDelay(65, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(witness.hasEffect(MobEffects.DARKNESS) && witness.getHealth() <= 16, "le temoin a pris plusieurs coups : " + witness.getHealth() + " PV");
            helper.assertFalse(creative.hasEffect(MobEffects.DARKNESS), "60 ticks de nuages : le joueur en creatif n'est jamais aveugle");
            helper.assertTrue(creative.getHealth() == 20, "ni blesse : " + creative.getHealth());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Aucune attaque ne casse de bloc : un mur de pierre sur le trajet d'une plongee, un souffle lance dedans, et la pierre est toujours
     * la apres. Test seul de son lot : un Leviathan qui plonge pendant ce temps ne doit pas croiser d'autres tests.
     */
    @GameTest(template = "empty7", batch = "leviathan_nobreak", timeoutTicks = 120)
    public static void attacksBreakNoBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VoidLeviathan leviathan = leviathan(helper);
        List<BlockPos> stones = new ArrayList<>();
        for (int x = 0; x <= 6; x++) {
            for (int y = 2; y <= 5; y++) {
                stones.add(helper.absolutePos(new BlockPos(x, y, 1)));
            }
        }
        Vec3 from = helper.absoluteVec(new Vec3(0.5, 3, 1.5));
        Vec3 to = helper.absoluteVec(new Vec3(6.5, 3, 1.5));
        double[] farthest = {from.x};
        Runnable cleanUp = () -> {
            leviathan.discard();
            stones.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
        };
        orCleanUp(cleanUp, () -> {
            stones.forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3));
            leviathan.setPos(from);
            leviathan.moves().startDive(from, to);
            helper.assertTrue(leviathan.moves().breathAt(from.add(5, 0, 0)).size() == LeviathanMoves.BREATH_CLOUDS, "le souffle est lance, vers la pierre");
        });
        helper.onEachTick(() -> farthest[0] = Math.max(farthest[0], leviathan.getX()));
        helper.runAfterDelay(LeviathanMoves.DIVE_WARNING + 15, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().pendingDive() == null, "la plongee est finie : " + leviathan.moves().pendingDive());
            helper.assertTrue(farthest[0] >= to.x - 0.01, "la tete a traverse tout le mur : elle est allee jusqu'en x " + farthest[0] + " pour " + to.x);
            long missing = stones.stream().filter(pos -> !level.getBlockState(pos).is(Blocks.STONE)).count();
            cleanUp.run();
            helper.assertTrue(missing == 0, missing + " blocs de pierre sur " + stones.size() + " ont disparu");
            helper.succeed();
        }));
    }

    /**
     * Un joueur que la plongee ou le tourbillon pousse hors de la plateforme, et qui n'a jamais frappe le Leviathan, est ramene comme
     * un participant : en danger, il revient au point de retour (4 degats) ; il ne devient pas participant. Un autre joueur, qui
     * n'est pas en danger, reste ou il tombe.
     */
    @GameTest(template = "empty7", timeoutTicks = 60)
    public static void pushedNewcomerReturns(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        leviathan.setNoAi(true);
        BlockPos point = leviathan.returnPoint();
        double deep = leviathan.arenaFloorY() - 20;
        TestPlayer b = joined(helper, leviathan, "boss_danger_b", 3);
        TestPlayer c = joined(helper, leviathan, "boss_danger_c", -3);
        try {
            helper.assertTrue(leviathan.participants().isEmpty(), "personne n'a frappe");
            leviathan.markEndangered(b);
            b.moveTo(b.getX(), deep, b.getZ());
            c.moveTo(c.getX(), deep, c.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(b.blockPosition().equals(point), "B, en danger, revient au point de retour " + point + ", pas en " + b.blockPosition());
            helper.assertTrue(b.getHealth() == 16, "B prend 4 degats : 16 PV, pas " + b.getHealth());
            helper.assertTrue(c.getY() == deep && c.getHealth() == 20, "C, pas en danger, reste ou il tombe : " + c.position() + ", " + c.getHealth() + " PV");
            helper.assertTrue(leviathan.participants().isEmpty(), "etre en danger ne fait pas un participant : " + leviathan.participants());
        } finally {
            b.leave();
            c.leave();
            leviathan.discard();
        }
        helper.succeed();
    }

    /**
     * La morsure recule (0,4 de recul vanilla) : un joueur qui n'a jamais frappe et qu'elle touche est en danger, comme pour la plongee et
     * le tourbillon, et revient au point de retour s'il tombe sous l'arene, sans devenir participant (les 4 degats du retour sont ceux de {@link #pushedNewcomerReturns}). Un joueur qui
     * vient d'arriver est invulnerable 60 ticks : le test le laisse s'y faire, sinon la morsure ne le touche pas.
     */
    @GameTest(template = "empty7", batch = "leviathan_bitten", timeoutTicks = 60)
    public static void bittenNewcomerReturns(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        leviathan.setNoAi(true);
        BlockPos point = leviathan.returnPoint();
        double deep = leviathan.arenaFloorY() - 20;
        TestPlayer b = fighterAt(helper, "boss_morsure_danger", leviathan.position().add(2, 0, 0));
        try {
            helper.assertTrue(leviathan.participants().isEmpty(), "personne n'a frappe");
            helper.assertTrue(leviathan.moves().tryBite(b), "B, a 2 blocs de la tete, est mordu");
            helper.assertTrue(b.getHealth() == 8, "la morsure fait 12 : 8 PV, pas " + b.getHealth());
            b.moveTo(b.getX(), deep, b.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(b.blockPosition().equals(point), "B, mordu, revient au point de retour " + point + ", pas en " + b.blockPosition());
            helper.assertTrue(leviathan.participants().isEmpty(), "etre mordu ne fait pas un participant : " + leviathan.participants());
        } finally {
            b.leave();
            leviathan.discard();
        }
        helper.succeed();
    }

    /**
     * Comme la morsure, le souffle recule : B, qui n'a jamais frappe, blesse une fois par ses nuages (2 degats, 25 ticks apres le
     * souffle), est en danger : tombe sous l'arene, il revient au point de retour, sans devenir participant. Il vole : neuf chunks
     * forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_breathed", timeoutTicks = 60)
    public static void breathedNewcomerReturns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        BlockPos point = leviathan.returnPoint();
        double deep = leviathan.arenaFloorY() - 20;
        TestPlayer b = fighterAt(helper, "boss_souffle_danger", leviathan.position().add(4.2, 0, 0));
        Runnable cleanUp = () -> {
            b.leave();
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.participants().isEmpty(), "personne n'a frappe");
            helper.assertTrue(leviathan.moves().breathAt(b.position()).size() == LeviathanMoves.BREATH_CLOUDS, "quatre nuages");
        });
        helper.runAfterDelay(25, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(b.getHealth() == 18, "B a ete blesse une fois par ses nuages : 18 PV, pas " + b.getHealth());
            b.moveTo(b.getX(), deep, b.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(b.blockPosition().equals(point), "B, blesse par le souffle, revient au point de retour " + point + ", pas en " + b.blockPosition());
            helper.assertTrue(leviathan.participants().isEmpty(), "etre souffle ne fait pas un participant : " + leviathan.participants());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * L'etat de danger dure 200 ticks : a 190 ticks, B tombe est encore ramene ; a 210, il ne l'est plus. Sans IA, le Leviathan reste en
     * place ; son lot est a lui, car B reste 200 ticks dans le niveau.
     */
    @GameTest(template = "empty7", batch = "leviathan_endangered", timeoutTicks = 260)
    public static void endangeredStateExpires(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        leviathan.setNoAi(true);
        double deep = leviathan.arenaFloorY() - 20;
        TestPlayer b = joined(helper, leviathan, "boss_danger_duree", 3);
        Runnable cleanUp = () -> {
            b.leave();
            leviathan.discard();
        };
        orCleanUp(cleanUp, () -> leviathan.markEndangered(b));
        helper.runAfterDelay(StellariaBoss.ENDANGERED_TICKS - 10, () -> orCleanUp(cleanUp, () -> {
            b.moveTo(b.getX(), deep, b.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(b.blockPosition().equals(leviathan.returnPoint()), "a 190 ticks, B est encore en danger : ramene en " + leviathan.returnPoint() + ", pas en " + b.blockPosition());
        }));
        helper.runAfterDelay(StellariaBoss.ENDANGERED_TICKS + 10, () -> orCleanUp(cleanUp, () -> {
            b.moveTo(b.getX(), deep, b.getZ());
            leviathan.checkParticipants();
            helper.assertTrue(b.getY() == deep && b.getHealth() == 16, "a 210 ticks, B n'est plus en danger : il reste en " + b.position() + ", " + b.getHealth() + " PV");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Une passe amene la tete sur un joueur debout au sol de l'arene : A, a 17 blocs de la tete sur son cercle, est mordu une fois (12),
     * pas avant 20 ticks apres l'annonce, la tete est passee a portee de morsure, puis la passe finit. Il ne s'eloigne jamais de plus de
     * 40 blocs de chez lui. A n'est pas dans le niveau : la passe le prend en parametre, aucune plongee ni autre passe ne vient (la
     * liste des joueurs vises est vide). L'arene est remontee de 30 blocs : son sol serait sinon sous le fond du monde de test, d'ou le
     * retour d'arene ramene le boss. Il vole : neuf chunks forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_pass_bite", timeoutTicks = 150)
    public static void passBringsHeadToPlayerAndBites(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        leviathan.setHome(spot.above(30));
        Vec3 center = Vec3.atBottomCenterOf(leviathan.home());
        leviathan.setPos(center.x + VoidLeviathan.CIRCLE_RADIUS, leviathan.altar().getY() + VoidLeviathan.CIRCLE_HEIGHT, center.z);
        TestPlayer a = sturdyAt(helper, "boss_passe", new Vec3(center.x - 3, leviathan.arenaFloorY() + 1, center.z));
        Runnable cleanUp = () -> {
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        long[] bitten = {-1};
        double[] closest = {Double.MAX_VALUE}, farthest = {0};
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().startPass(a), "la passe est annoncee");
            helper.assertTrue(leviathan.moves().isPassing(), "il fonce sur A");
        });
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            closest[0] = Math.min(closest[0], Math.sqrt(a.getBoundingBox().distanceToSqr(leviathan.getBoundingBox().getCenter())));
            farthest[0] = Math.max(farthest[0], Math.sqrt(Mth.lengthSquared(leviathan.getX() - center.x, leviathan.getZ() - center.z)));
            if (bitten[0] < 0 && a.getHealth() < 1000) {
                bitten[0] = helper.getTick();
            }
        }));
        helper.runAtTickTime(120, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(bitten[0] >= LeviathanMoves.PASS_WARNING && bitten[0] <= LeviathanMoves.PASS_LIMIT + 2,
                    "A est mordu entre 20 et 60 ticks apres l'annonce : tick " + bitten[0]);
            helper.assertTrue(a.getHealth() == 1000 - LeviathanMoves.BITE_DAMAGE, "une seule morsure : " + a.getHealth() + " PV");
            helper.assertTrue(closest[0] <= LeviathanMoves.BITE_REACH + 1, "la tete est passee a portee de A : au plus pres a " + closest[0] + " blocs");
            helper.assertFalse(leviathan.moves().isPassing(), "la passe a fini a la morsure");
            helper.assertTrue(farthest[0] <= 40, "il ne s'eloigne pas de plus de 40 blocs de chez lui : " + farthest[0]);
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Pas de morsure avant 20 ticks apres l'annonce d'une passe, meme si le joueur est a portee depuis le debut : A reste a 2 blocs de la
     * tete, qui peut le mordre (le delai de morsure est passe), et une morsure demandee a 18 ticks est refusee. Il est mordu une fois, a
     * 20 ou 21 ticks apres l'annonce, et la passe finit. Il vole : neuf chunks forces, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_pass_hold", timeoutTicks = 80)
    public static void passHoldsTheBiteForTwentyTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 1, true);
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = sturdyAt(helper, "boss_passe_attente", leviathan.position().add(2, 0, 0));
        Runnable cleanUp = () -> {
            leviathan.discard();
            forceChunks(level, spot, 1, false);
        };
        long[] bitten = {-1};
        orCleanUp(cleanUp, () -> helper.assertTrue(leviathan.moves().startPass(a), "la passe est annoncee"));
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            a.moveTo(leviathan.getX() + 2, leviathan.getY(), leviathan.getZ());
            if (bitten[0] < 0 && a.getHealth() < 1000) {
                bitten[0] = helper.getTick();
            }
        }));
        helper.runAfterDelay(LeviathanMoves.PASS_WARNING - 2, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(leviathan.moves().isPassing() && bitten[0] < 0, "il n'a pas mordu, la passe dure encore");
            helper.assertFalse(leviathan.moves().tryBite(a), "A est a portee, mais l'annonce dure encore : pas de morsure");
            helper.assertTrue(a.getHealth() == 1000, "A est intact : " + a.getHealth());
        }));
        helper.runAfterDelay(LeviathanMoves.PASS_WARNING + 15, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(bitten[0] >= LeviathanMoves.PASS_WARNING && bitten[0] <= LeviathanMoves.PASS_WARNING + 3,
                    "la morsure vient 20 ticks apres l'annonce : tick " + bitten[0]);
            helper.assertTrue(a.getHealth() == 1000 - LeviathanMoves.BITE_DAMAGE, "une seule morsure : " + a.getHealth() + " PV");
            helper.assertFalse(leviathan.moves().isPassing(), "la passe a fini a la morsure");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Le rythme, avec A pour cible (et des PV en masse : la plongee, la morsure, la passe et le souffle le visent tous) : la premiere
     * plongee est due au tick 160, annoncee puis lancee (une passe commencee avant elle la retient au plus 20 ticks) ; le souffle, du a
     * 200, attend qu'elle soit finie (jamais pendant une plongee), et vient au premier pas de 20 ticks qui suit ; pas de seconde
     * plongee avant lui, et jamais de passe en meme temps qu'une plongee. Il vole d'abord jusqu'au depart de la ligne, qui est a 18
     * blocs de chez lui : les chunks sont forces sur deux chunks autour, test seul de son lot.
     */
    @GameTest(template = "empty7", batch = "leviathan_rhythm", timeoutTicks = 430)
    public static void rhythmDivesThenBreathes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        forceChunks(level, spot, 2, true);
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = fighterAt(helper, "boss_rythme", Vec3.atBottomCenterOf(leviathan.home()).add(4, 0, 0));
        a.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        a.setHealth(1000);
        Runnable cleanUp = () -> {
            a.leave();
            leviathan.discard();
            forceChunks(level, spot, 2, false);
        };
        AABB around = new AABB(spot).inflate(60);
        int[] dives = {0};
        long[] seen = {-1, -1, -1};
        boolean[] state = {false, false};
        helper.onEachTick(() -> orCleanUp(cleanUp, () -> {
            long tick = helper.getTick();
            boolean diving = leviathan.moves().pendingDive() != null;
            if (diving && !state[0]) {
                dives[0]++;
                seen[0] = seen[0] < 0 ? tick : seen[0];
            } else if (!diving && state[0] && seen[1] < 0) {
                seen[1] = tick;
            }
            state[0] = diving;
            helper.assertFalse(diving && leviathan.moves().isPassing(), "pas de passe pendant une plongee, au tick " + tick);
            if (seen[2] < 0 && !level.getEntitiesOfClass(AreaEffectCloud.class, around).isEmpty()) {
                seen[2] = tick;
                helper.assertTrue(seen[0] >= 155 && seen[0] <= 300, "la plongee est annoncee apres le tick 160 (et son approche) : tick " + seen[0]);
                helper.assertTrue(seen[1] > 200, "elle dure encore au tick 200, quand le souffle est du : finie au tick " + seen[1]);
                helper.assertTrue(seen[2] >= seen[1] && seen[2] <= seen[1] + LeviathanMoves.COMBAT_STEP + 2,
                        "le souffle ne vient qu'apres la plongee (finie au tick " + seen[1] + ") et au pas suivant : tick " + seen[2]);
                helper.assertTrue(dives[0] == 1, "une seule plongee avant le souffle : " + dives[0]);
                helper.assertTrue(a.getHealth() <= 1000 - LeviathanMoves.DIVE_DAMAGE, "A a pris la plongee qui le visait : " + a.getHealth() + " PV");
                cleanUp.run();
                helper.succeed();
            }
        }));
        helper.runAtTickTime(420, () -> orCleanUp(cleanUp, () -> helper.fail("aucun souffle avant le tick 420 : plongee annoncee au tick " + seen[0] + ", finie au tick " + seen[1])));
    }
}
