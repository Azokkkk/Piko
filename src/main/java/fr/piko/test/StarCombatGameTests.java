package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.StarTestKit.star;

import fr.piko.Piko;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.boss.star.DyingStar;
import fr.piko.stellaria.boss.star.StarHeat;
import fr.piko.stellaria.boss.star.StarMoves;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les attaques de la premiere phase de l'Etoile : l'eruption (on la saute, elle reste sur l'anneau), les taches solaires, le contact ; et
 * ce que ses coups font aux joueurs (embrasement dans le tick d'un coup, brulure bloquee, joueurs touches en danger). L'Etoile reste clouee a
 * son point de depart (sans cela sa derive la rapprocherait des joueurs) ; ses attaques sont celles du jeu, lancees a la main puis
 * menees par ses ticks. Chaque test fait naitre une Etoile et a son propre {@code batch}. Les joueurs sont de vrais joueurs entres dans
 * le niveau (ils doivent etre des cibles), a retirer meme si le test echoue, comme l'Etoile.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StarCombatGameTests {
    /** Les cibles se rafraichissent au 20e tick de l'Etoile : on lance l'attaque juste apres. */
    private static final int READY = 22;

    /** Ce qui arrive a un joueur : les gros coups qu'il recoit (le feu, lui, ne fait que 1), la chaleur qui monte avec, et s'il brule. */
    private static final class Watch {
        final TestPlayer player;
        final DyingStar star;
        final List<Long> hits = new ArrayList<>();
        float health;
        float heat;
        float damage;
        float heatJump;
        boolean burning;

        Watch(TestPlayer player, DyingStar star) {
            this.player = player;
            this.star = star;
            this.health = player.getHealth();
        }

        void sample(GameTestHelper helper) {
            float now = player.getHealth();
            float heatNow = star.heat().heat(player.getUUID());
            if (health - now >= 4.5f) {
                hits.add(helper.getLevel().getGameTime());
                if (hits.size() == 1) {
                    damage = health - now;
                    heatJump = heatNow - heat;
                    burning = player.isOnFire();
                }
            }
            health = now;
            heat = heatNow;
        }
    }

    /** L'Etoile clouee la ou elle est nee. */
    private static void pin(GameTestHelper helper, DyingStar star) {
        Vec3 spot = star.position();
        helper.onEachTick(() -> star.setPos(spot));
    }

    private static Watch watch(GameTestHelper helper, DyingStar star, TestPlayer player) {
        Watch watch = new Watch(player, star);
        helper.onEachTick(() -> watch.sample(helper));
        return watch;
    }

    private static TestPlayer fighter(GameTestHelper helper, String name, Vec3 at) {
        return sturdy(fighterAt(helper, name, at));
    }

    private static void near(GameTestHelper helper, float actual, float expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01f, what + " : " + expected + " attendu, pas " + actual);
    }

    /** La chaleur de l'attaque, plus au plus une montee naturelle de 10 ticks (3 de pres) qui tombe sur le meme tick. */
    private static void heatRose(GameTestHelper helper, float jump, float expected) {
        helper.assertTrue(jump >= expected - 0.01f && jump <= expected + 3.01f, "chaleur +" + expected + " attendue, montee de " + jump);
    }

    /** Un joueur au sol a 6 blocs, l'onde l'atteint une fois : 10 degats, il brule, +15 de chaleur ; elle finit au bord de l'arene. */
    @GameTest(template = "empty7", batch = "star_eruption_hit", timeoutTicks = 140)
    public static void eruptionHitsGroundedPlayer(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        TestPlayer player = fighter(helper, "Onde", new Vec3(star.getX() + 6, star.arenaFloorY() + 1, star.getZ()));
        Watch watch = watch(helper, star, player);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(player), "le joueur est une cible");
            star.moves().eruption();
            helper.assertTrue(star.moves().isErupting(), "l'onde est annoncee");
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(watch.hits.size() == 1, "touche une seule fois par l'onde, pas " + watch.hits.size());
            near(helper, watch.damage, StarMoves.ERUPTION_DAMAGE, "degats de l'eruption");
            helper.assertTrue(watch.burning, "il brule");
            heatRose(helper, watch.heatJump, StarMoves.ERUPTION_HEAT);
            helper.assertFalse(star.moves().isErupting(), "l'onde s'est eteinte au bord de l'arene");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Un joueur a 1 bloc au-dessus du sol quand l'onde passe n'est pas touche ; un autre, au sol, l'est (l'onde est bien passee). */
    @GameTest(template = "empty7", batch = "star_eruption_jump", timeoutTicks = 140)
    public static void eruptionMissesJumpingPlayer(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        double floor = star.arenaFloorY() + 1;
        TestPlayer jumper = fighter(helper, "Saute", new Vec3(star.getX() + 6, floor + 1.0, star.getZ()));
        TestPlayer grounded = fighter(helper, "Sol", new Vec3(star.getX() - 6, floor, star.getZ()));
        Watch jumps = watch(helper, star, jumper);
        Watch stays = watch(helper, star, grounded);
        Runnable cleanUp = () -> { jumper.leave(); grounded.leave(); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(jumper) && star.targets().contains(grounded), "les deux sont des cibles");
            star.moves().eruption();
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(stays.hits.size() == 1, "celui au sol est touche : " + stays.hits.size());
            helper.assertTrue(jumps.hits.isEmpty(), "celui qui saute n'est pas touche : " + jumps.hits.size());
            near(helper, jumper.getHealth(), 1000f, "PV de celui qui saute");
            helper.assertFalse(jumper.isOnFire(), "celui qui saute ne brule pas");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un joueur au sol qui court vers l'Etoile (1 bloc par tick, plus vite que l'onde, qui fait 0,5) traverse l'anneau entre deux ticks sans
     * jamais tomber dans sa fenetre d'un tick : il est touche quand meme, une seule fois.
     */
    @GameTest(template = "empty7", batch = "star_eruption_run", timeoutTicks = 140)
    public static void eruptionHitsPlayerRunningInward(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        double floor = star.arenaFloorY() + 1;
        TestPlayer player = fighter(helper, "Court", new Vec3(star.getX() + 14, floor, star.getZ()));
        Watch watch = watch(helper, star, player);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        long[] start = {-1};
        helper.onEachTick(() -> {
            if (start[0] >= 0) {
                long k = helper.getLevel().getGameTime() - start[0] - StarMoves.ERUPTION_WARNING;
                if (k >= 0) {
                    player.moveTo(star.getX() + Math.max(3.0, 14.0 - k), floor, star.getZ());
                }
            }
        });
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(player), "le joueur est une cible");
            start[0] = helper.getLevel().getGameTime();
            star.moves().eruption();
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(watch.hits.size() == 1, "touche une seule fois malgre sa course, pas " + watch.hits.size());
            near(helper, watch.damage, StarMoves.ERUPTION_DAMAGE, "degats de l'eruption");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * L'onde court sur l'anneau. L'Etoile a derive a 10 blocs a l'est de l'axe de la Couronne : l'onde part de sous elle et va jusqu'a 26
     * blocs de l'axe. Un joueur 5 blocs sous le sol (tombe dans le trou du centre, ou qui grimpe sur le flanc) n'est pas touche quand elle
     * passe au-dessus de lui, ni un joueur a hauteur du sol mais hors de l'anneau (a 20 blocs de l'axe) ; un temoin au sol, sur l'anneau,
     * l'est (l'onde est bien passee). L'Etoile sort de la boite du test : les chunks autour sont forces pour qu'elle tique.
     */
    @GameTest(template = "empty7", batch = "star_eruption_ring", timeoutTicks = 140)
    public static void eruptionSparesPlayersOffTheRing(GameTestHelper helper) {
        DyingStar star = star(helper);
        BossTestKit.forceChunks(helper.getLevel(), star.home(), 1, true);
        Vec3 axis = Vec3.atBottomCenterOf(star.center());
        Vec3 drifted = new Vec3(axis.x + 10, star.getY(), axis.z);
        helper.onEachTick(() -> star.setPos(drifted));
        double floor = star.arenaFloorY() + 1;
        TestPlayer under = fighter(helper, "Dessous", new Vec3(axis.x + 4, floor - 5, axis.z));
        TestPlayer off = fighter(helper, "Horsanneau", new Vec3(axis.x + CrownLayout.RING_OUTER + 4, floor, axis.z));
        TestPlayer ring = fighter(helper, "Anneau", new Vec3(axis.x + 10, floor, axis.z + 6));
        Watch belows = watch(helper, star, under);
        Watch outs = watch(helper, star, off);
        Watch ons = watch(helper, star, ring);
        Runnable cleanUp = () -> {
            under.leave();
            off.leave();
            ring.leave();
            star.discard();
            BossTestKit.forceChunks(helper.getLevel(), star.home(), 1, false);
        };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().containsAll(List.of(under, off, ring)), "les trois sont des cibles : " + star.targets().size()
                    + " cibles, l'Etoile a " + star.tickCount + " ticks");
            // l'ordre des taches du test n'est pas fixe : l'Etoile a pu deriver d'un tick depuis qu'elle a ete remise en place
            double fromAxis = Math.sqrt(Mth.lengthSquared(star.getX() - axis.x, star.getZ() - axis.z));
            helper.assertTrue(Math.abs(fromAxis - 10) < 0.5, "l'Etoile est a 10 blocs de l'axe, pas " + fromAxis + " : " + star.position());
            star.moves().eruption();
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(ons.hits.size() == 1, "le temoin sur l'anneau est touche une fois, pas " + ons.hits.size());
            helper.assertTrue(belows.hits.isEmpty() && outs.hits.isEmpty(), "ni celui qui est 5 blocs sous le sol (" + belows.hits.size()
                    + " coups) ni celui qui est hors de l'anneau (" + outs.hits.size() + " coups) ne sont touches");
            near(helper, under.getHealth(), 1000f, "PV de celui qui est sous le sol");
            near(helper, off.getHealth(), 1000f, "PV de celui qui est hors de l'anneau");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * L'embrasement part dans le tick d'un coup. A 95 de chaleur, un joueur de 20 PV que l'eruption touche (10 degats, +15 de chaleur)
     * s'embrase : les 35 % de ses PV max (degats d'astre) s'ajoutent malgre l'invulnerabilite qui suit le coup, soit 10 + 7. Sa chaleur est
     * mise a 95 juste avant que l'onde ne l'atteigne (a 6 blocs, elle le touche 13 ticks apres l'annonce).
     */
    @GameTest(template = "empty7", batch = "star_ignite_frames", timeoutTicks = 140)
    public static void igniteStrikesThroughHitFrames(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        TestPlayer player = fighterAt(helper, "Embrase", new Vec3(star.getX() + 6, star.arenaFloorY() + 1, star.getZ()));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
        Watch watch = watch(helper, star, player);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(player), "le joueur est une cible");
            near(helper, player.getMaxHealth(), 20f, "PV max d'un joueur ordinaire");
            star.moves().eruption();
        }));
        helper.runAfterDelay(READY + StarMoves.ERUPTION_WARNING + 8, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(watch.hits.isEmpty(), "l'onde ne l'a pas encore touche");
            star.heat().add(player, 95f - star.heat().heat(player.getUUID()));
            near(helper, star.heat().heat(player.getUUID()), 95f, "chaleur juste avant l'onde");
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(watch.hits.size() == 1, "touche une seule fois, pas " + watch.hits.size());
            near(helper, watch.damage, StarMoves.ERUPTION_DAMAGE + StarHeat.IGNITE_SHARE * player.getMaxHealth(),
                    "eruption puis embrasement dans le meme tick");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Une brulure que le joueur ne prend pas n'ajoute pas de chaleur : un joueur qui vient d'arriver (invulnerable ses 60 premiers ticks)
     * dans l'Etoile ne perd aucun PV et sa chaleur ne monte que de la ligne de vue (3 par pas de 10 ticks, de pres). Son invulnerabilite
     * passee, le contact le brule et sa chaleur saute de 10 : le contact etait bien la.
     */
    @GameTest(template = "empty7", batch = "star_contact_blocked", timeoutTicks = 140)
    public static void blockedBurnAddsNoHeat(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        // pas de settle() : il vient d'arriver
        TestPlayer player = sturdy(TestPlayer.joined(helper.getLevel(), "Arrive"));
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(new Vec3(star.getX() + 1, star.getY() + 1, star.getZ()));
        Watch watch = watch(helper, star, player);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        float[] last = {0};
        float[] earlyJump = {0};
        int[] ticks = {0};
        helper.onEachTick(() -> {
            ticks[0]++;
            float now = star.heat().heat(player.getUUID());
            if (ticks[0] < 55) {
                earlyJump[0] = Math.max(earlyJump[0], now - last[0]);
            }
            last[0] = now;
        });
        helper.runAfterDelay(55, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(player), "le joueur est une cible");
            near(helper, player.getHealth(), 1000f, "les brulures sont bloquees : PV intacts");
            helper.assertTrue(earlyJump[0] < StarMoves.CONTACT_HEAT, "une brulure bloquee n'ajoute pas de chaleur : montee de "
                    + earlyJump[0] + " en un tick (la ligne de vue seule fait 3)");
        }));
        helper.runAfterDelay(110, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(!watch.hits.isEmpty(), "son invulnerabilite passee, le contact le brule");
            near(helper, watch.damage, StarMoves.CONTACT_DAMAGE, "degats du contact");
            heatRose(helper, watch.heatJump, StarMoves.CONTACT_HEAT);
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un joueur qui n'a jamais frappe l'Etoile (il se bat contre les naines, il vient d'arriver) et qu'elle touche est en danger : brule
     * par une tache solaire, embrase par sa chaleur ou touche par l'eclat de la supernova, il est ramene au point de retour s'il tombe sous
     * l'arene, sans devenir participant. Un joueur qu'elle n'a pas touche reste ou il tombe.
     */
    @GameTest(template = "empty7", batch = "star_hit_danger", timeoutTicks = 110)
    public static void hitNewcomersReturn(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        double floor = star.arenaFloorY() + 1;
        TestPlayer burned = fighter(helper, "Brule", new Vec3(star.getX() + 8, floor, star.getZ()));
        TestPlayer ignited = fighter(helper, "Embrase", new Vec3(star.getX() - 8, floor, star.getZ()));
        TestPlayer blasted = fighter(helper, "Eclat", new Vec3(star.getX(), floor, star.getZ() + 8));
        TestPlayer spared = fighter(helper, "Epargne", new Vec3(star.getX(), floor, star.getZ() - 8));
        List<TestPlayer> all = List.of(burned, ignited, blasted, spared);
        Runnable cleanUp = () -> { all.forEach(TestPlayer::leave); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().containsAll(all), "les quatre sont des cibles");
            helper.assertTrue(star.participants().isEmpty(), "personne n'a frappe l'Etoile");
            star.moves().sunspotAt(burned.getX(), burned.getZ());
            star.heat().add(ignited, StarHeat.MAX);
            star.moves().supernova().blast(helper.getLevel(), List.of(blasted));
        }));
        helper.runAfterDelay(READY + StarMoves.SUNSPOT_WARNING + 5, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(burned.getHealth() < 1000f && ignited.getHealth() < 1000f && blasted.getHealth() < 1000f,
                    "les trois sont touches : " + burned.getHealth() + ", " + ignited.getHealth() + ", " + blasted.getHealth());
            near(helper, spared.getHealth(), 1000f, "le quatrieme n'est pas touche");
            double deep = star.arenaFloorY() - 20;
            for (TestPlayer player : all) {
                player.moveTo(player.getX(), deep, player.getZ());
            }
            star.checkParticipants();
            for (TestPlayer player : List.of(burned, ignited, blasted)) {
                helper.assertTrue(player.blockPosition().equals(star.returnPoint()), player.getGameProfile().getName()
                        + ", touche par l'Etoile, est ramene au point de retour " + star.returnPoint() + ", pas en " + player.blockPosition());
            }
            helper.assertTrue(spared.getY() == deep, "celui qui n'a pas ete touche reste ou il tombe : " + spared.position());
            helper.assertTrue(star.participants().isEmpty(), "etre en danger ne fait pas un participant : " + star.participants());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** 3 taches pour un joueur, une de plus par joueur, 6 au plus. */
    @GameTest(template = "empty", batch = "star_sunspot_count")
    public static void sunspotsScaleWithPlayers(GameTestHelper helper) {
        helper.assertTrue(StarMoves.sunspotCount(0) == 3, "0 joueur : 3, pas " + StarMoves.sunspotCount(0));
        helper.assertTrue(StarMoves.sunspotCount(1) == 3, "1 joueur : 3, pas " + StarMoves.sunspotCount(1));
        helper.assertTrue(StarMoves.sunspotCount(2) == 4, "2 joueurs : 4, pas " + StarMoves.sunspotCount(2));
        helper.assertTrue(StarMoves.sunspotCount(3) == 5, "3 joueurs : 5, pas " + StarMoves.sunspotCount(3));
        helper.assertTrue(StarMoves.sunspotCount(4) == 6, "4 joueurs : 6, pas " + StarMoves.sunspotCount(4));
        helper.assertTrue(StarMoves.sunspotCount(8) == 6, "8 joueurs : 6, pas " + StarMoves.sunspotCount(8));
        helper.succeed();
    }

    /** Une tache : 12 degats a 2 blocs du point, rien a 3 blocs, et aucun bloc ne casse. */
    @GameTest(template = "empty7", batch = "star_sunspot_hit", timeoutTicks = 110)
    public static void sunspotHitsInsideOnly(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        double floor = star.arenaFloorY() + 1;
        Vec3 point = new Vec3(star.getX() + 8, floor, star.getZ());
        TestPlayer inside = fighter(helper, "Dedans", point.add(2, 0, 0));
        TestPlayer outside = fighter(helper, "Dehors", point.add(0, 0, 3));
        Watch in = watch(helper, star, inside);
        Watch out = watch(helper, star, outside);
        List<BlockState> before = blocks(helper, point);
        Runnable cleanUp = () -> { inside.leave(); outside.leave(); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(inside) && star.targets().contains(outside), "les deux sont des cibles");
            star.moves().sunspotAt(point.x, point.z);
            helper.assertTrue(star.moves().hasSunspots(), "la tache est annoncee");
        }));
        helper.runAfterDelay(READY + StarMoves.SUNSPOT_WARNING - 5, () -> orCleanUp(cleanUp, () ->
                helper.assertTrue(in.hits.isEmpty(), "pendant l'annonce, personne n'est touche")));
        helper.runAfterDelay(READY + StarMoves.SUNSPOT_WARNING + 20, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(in.hits.size() == 1, "a 2 blocs : touche une fois, pas " + in.hits.size());
            near(helper, in.damage, StarMoves.SUNSPOT_DAMAGE, "degats de la tache");
            helper.assertTrue(in.burning, "il brule");
            heatRose(helper, in.heatJump, StarMoves.SUNSPOT_HEAT);
            helper.assertTrue(out.hits.isEmpty(), "a 3 blocs : rien, pas " + out.hits.size());
            near(helper, outside.getHealth(), 1000f, "PV de celui qui est dehors");
            helper.assertFalse(outside.isOnFire(), "celui qui est dehors ne brule pas");
            helper.assertFalse(star.moves().hasSunspots(), "la tache a eclate");
            helper.assertTrue(before.equals(blocks(helper, point)), "aucun bloc n'a change");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Les blocs autour du point, du dessous du sol a 4 blocs au-dessus. */
    private static List<BlockState> blocks(GameTestHelper helper, Vec3 point) {
        List<BlockState> states = new ArrayList<>();
        BlockPos base = BlockPos.containing(point);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-5, -3, -5), base.offset(5, 4, 5))) {
            states.add(helper.getLevel().getBlockState(pos));
        }
        return states;
    }

    /** Un joueur dans l'Etoile : 6 degats, il brule, +10 de chaleur, et pas plus d'une fois en 20 ticks. */
    @GameTest(template = "empty7", batch = "star_contact", timeoutTicks = 110)
    public static void contactBurns(GameTestHelper helper) {
        DyingStar star = star(helper);
        pin(helper, star);
        TestPlayer player = fighter(helper, "Touche", new Vec3(star.getX() + 1, star.getY() + 1, star.getZ()));
        Watch watch = watch(helper, star, player);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        helper.runAfterDelay(80, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(watch.hits.size() >= 2, "il est brule, puis a nouveau : " + watch.hits.size() + " fois");
            near(helper, watch.damage, StarMoves.CONTACT_DAMAGE, "degats du contact");
            helper.assertTrue(watch.burning, "il brule");
            heatRose(helper, watch.heatJump, StarMoves.CONTACT_HEAT);
            for (int i = 1; i < watch.hits.size(); i++) {
                long gap = watch.hits.get(i) - watch.hits.get(i - 1);
                helper.assertTrue(gap >= StarMoves.CONTACT_COOLDOWN, "au plus une fois en " + StarMoves.CONTACT_COOLDOWN + " ticks, ecart de " + gap);
            }
            cleanUp.run();
            helper.succeed();
        }));
    }
}
