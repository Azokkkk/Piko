package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sources;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.StarTestKit.build;
import static fr.piko.test.StarTestKit.center;
import static fr.piko.test.StarTestKit.clear;
import static fr.piko.test.StarTestKit.star;

import fr.piko.Piko;
import fr.piko.network.StarPullPayload;
import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.CrownPillarBlock;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.star.CrownSummon;
import fr.piko.stellaria.boss.star.StarHeat;
import fr.piko.stellaria.boss.star.StarSupernova;
import fr.piko.stellaria.boss.star.DyingStar;
import fr.piko.stellaria.boss.star.StarMoves;
import fr.piko.stellaria.boss.star.WhiteDwarf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La seconde phase de l'Etoile : le seuil de 60 % des PV, les naines blanches (lancees, blessees, tuees, retombees, orphelines) et la
 * gravite. Chaque test qui fait naitre une Etoile ou des naines a son propre {@code batch} et les retire, meme s'il echoue ; les joueurs
 * sont de vrais joueurs entres dans le niveau (par {@link BossTestKit}), jamais des joueurs factices de Create.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StarPhaseGameTests {
    /** Les cibles se rafraichissent au 20e tick de l'Etoile : on lance l'attaque juste apres. */
    private static final int READY = 22;

    private static void near(GameTestHelper helper, float actual, float expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01f, what + " : " + expected + " attendu, pas " + actual);
    }

    /** Toutes les naines autour de l'Etoile (a 60 blocs ou moins). */
    private static List<WhiteDwarf> dwarfs(GameTestHelper helper, DyingStar star) {
        return helper.getLevel().getEntitiesOfClass(WhiteDwarf.class, star.getBoundingBox().inflate(60));
    }

    private static void discardDwarfs(GameTestHelper helper, DyingStar star) {
        dwarfs(helper, star).forEach(WhiteDwarf::discard);
    }

    private static WhiteDwarf dwarfOf(GameTestHelper helper, DyingStar star, Vec3 at) {
        return WhiteDwarf.spawn(helper.getLevel(), star.getUUID(), at, 0f);
    }

    /** Sous 60 % des PV l'Etoile est en seconde phase ; au-dessus, en premiere (elle y revient si les naines la soignent). */
    @GameTest(template = "empty7", batch = "star_phase_threshold", timeoutTicks = 80)
    public static void secondPhaseBelowSixtyPercent(GameTestHelper helper) {
        DyingStar star = star(helper);
        Runnable cleanUp = star::discard;
        helper.assertTrue(DyingStar.phaseFor(0.59f) == DyingStar.Phase.DWARFS, "59 % : naines");
        helper.assertTrue(DyingStar.phaseFor(0.61f) == DyingStar.Phase.BURNING, "61 % : premiere phase");
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.BURNING, "pleine vie : premiere phase");
            star.setHealth(star.getMaxHealth() * 0.59f);
        }));
        helper.runAfterDelay(8, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.DWARFS, "a 59 % : seconde phase, pas " + star.phase());
            star.setHealth(star.getMaxHealth() * 0.61f);
        }));
        helper.runAfterDelay(13, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.BURNING, "a 61 % : premiere phase, pas " + star.phase());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** 1, 2 et 3 naines pour 1, 2 et 4 joueurs (au moins une, trois au plus). */
    @GameTest(template = "empty", batch = "star_dwarf_count")
    public static void dwarfCountScales(GameTestHelper helper) {
        helper.assertTrue(StarMoves.dwarfCount(1) == 1, "1 joueur : 1 naine, pas " + StarMoves.dwarfCount(1));
        helper.assertTrue(StarMoves.dwarfCount(2) == 2, "2 joueurs : 2 naines, pas " + StarMoves.dwarfCount(2));
        helper.assertTrue(StarMoves.dwarfCount(4) == 3, "4 joueurs : 3 naines, pas " + StarMoves.dwarfCount(4));
        helper.assertTrue(StarMoves.dwarfCount(0) == 1, "0 joueur : 1 naine, pas " + StarMoves.dwarfCount(0));
        helper.succeed();
    }

    /**
     * Au debut de la seconde phase, l'Etoile lance une naine par joueur (au plus trois), liee a elle, et annonce le geste aux clients ;
     * a sa mort, elles disparaissent.
     */
    @GameTest(template = "empty7", batch = "star_dwarf_launch", timeoutTicks = 100)
    public static void dwarfsLaunchWithSecondPhase(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = sturdy(fighterAt(helper, "Lance", new Vec3(star.getX() + 6, star.arenaFloorY() + 1, star.getZ())));
        Runnable cleanUp = () -> { player.leave(); discardDwarfs(helper, star); star.discard(); };
        List<Byte> heard = new ArrayList<>();
        star.onGesture(heard::add);
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(dwarfs(helper, star).isEmpty(), "pas de naine en premiere phase");
            star.setHealth(star.getMaxHealth() * 0.59f);
        }));
        helper.runAfterDelay(50, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.DWARFS, "seconde phase");
            List<WhiteDwarf> found = dwarfs(helper, star);
            helper.assertTrue(found.size() == 1, "une naine pour un joueur, pas " + found.size());
            helper.assertTrue(star.getUUID().equals(found.get(0).starId()), "la naine est liee a son Etoile");
            helper.assertTrue(found.get(0).getY() > star.arenaFloorY() + 1, "elle orbite au-dessus du sol de l'arene");
            helper.assertTrue(heard.contains(DyingStar.EVENT_DWARFS), "la naissance des naines est annoncee aux clients : " + heard);
            star.kill();
        }));
        helper.runAfterDelay(53, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(dwarfs(helper, star).stream().noneMatch(WhiteDwarf::isAlive), "a la mort de l'Etoile, les naines disparaissent");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Rechargee en phase des naines (le troncon de l'arene se decharge, les joueurs reviennent), l'Etoile reprend le rythme de ses naines :
     * la naine en vol reste seule, pas de nouvelle salve (ni de soins en double) avant l'echeance de {@link StarMoves#DWARFS_EVERY} ticks.
     * Les deux Etoiles sont clouees la ou la premiere est nee : sa derive l'emmenerait hors des chunks animes du test, ou elle ne tiquerait
     * plus.
     */
    @GameTest(template = "empty7", batch = "star_dwarf_reload", timeoutTicks = 140)
    public static void dwarfSalvoResumesAfterReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = star(helper);
        TestPlayer player = sturdy(fighterAt(helper, "Retour", new Vec3(star.getX() + 6, star.arenaFloorY() + 1, star.getZ())));
        DyingStar[] loaded = new DyingStar[1];
        Vec3 spot = star.position();
        helper.onEachTick(() -> {
            star.setPos(spot);
            if (loaded[0] != null) {
                loaded[0].setPos(spot);
            }
        });
        Runnable cleanUp = () -> {
            player.leave();
            discardDwarfs(helper, star);
            star.discard();
            if (loaded[0] != null) {
                loaded[0].discard();
            }
        };
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> star.setHealth(star.getMaxHealth() * 0.59f)));
        helper.runAfterDelay(50, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.DWARFS, "seconde phase");
            long before = dwarfs(helper, star).stream().filter(WhiteDwarf::isAlive).count();
            helper.assertTrue(before == 1, "la premiere salve : une naine pour un joueur, pas " + before);
            CompoundTag saved = star.saveWithoutId(new CompoundTag());
            star.discard();
            loaded[0] = PikoEntities.DYING_STAR.get().create(level);
            loaded[0].load(saved);
            helper.assertTrue(level.addFreshEntity(loaded[0]), "l'Etoile rechargee entre dans le niveau");
            helper.assertTrue(loaded[0].getUUID().equals(star.getUUID()), "elle garde son identifiant (ses naines la retrouvent)");
        }));
        helper.runAfterDelay(50 + 45, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(loaded[0].tickCount >= 40 && loaded[0].targets().contains(player),
                    "l'Etoile rechargee a tique (deux decisions, a 20 et 40 ticks) et vise le joueur : " + loaded[0].tickCount + " ticks");
            helper.assertTrue(loaded[0].phase() == DyingStar.Phase.DWARFS, "toujours en phase des naines, pas " + loaded[0].phase());
            long after = dwarfs(helper, loaded[0]).stream().filter(dwarf -> dwarf.isAlive() && loaded[0].getUUID().equals(dwarf.starId())).count();
            helper.assertTrue(after == 1, "45 ticks apres le rechargement, toujours une naine (pas de seconde salve avant l'echeance), pas " + after);
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Chaque attaque annonce son geste aux clients qui voient l'Etoile (ils jouent son animation), une fois, au moment ou elle part :
     * l'eruption, les taches, la gravite (pas une seconde fois tant qu'elle tire), la charge et l'eclat.
     */
    @GameTest(template = "empty7", batch = "star_gestures", timeoutTicks = 40)
    public static void movesAnnounceTheirGesture(GameTestHelper helper) {
        DyingStar star = star(helper);
        Runnable cleanUp = star::discard;
        List<Byte> heard = new ArrayList<>();
        star.onGesture(heard::add);
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            star.moves().eruption();
            star.moves().sunspots();
            star.moves().gravity();
            star.moves().gravity();
            star.moves().supernova().startCharge();
            star.moves().supernova().blast(helper.getLevel(), List.of());
            List<Byte> expected = List.of(DyingStar.EVENT_ERUPTION, DyingStar.EVENT_SUNSPOTS, DyingStar.EVENT_GRAVITY, DyingStar.EVENT_CHARGE,
                    DyingStar.EVENT_BLAST);
            helper.assertTrue(heard.equals(expected), "un geste par attaque : " + expected + " attendus, pas " + heard);
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Une naine arrivee au bout de sa vie retombe : l'Etoile est soignee de 5 % de ses PV max et une eruption part. */
    @GameTest(template = "empty7", batch = "star_dwarf_return", timeoutTicks = 450)
    public static void returningDwarfHeals(GameTestHelper helper) {
        DyingStar star = star(helper);
        // l'orbite sort de la boite du test : ses chunks doivent etre animes pour que la naine tique
        forceChunks(helper.getLevel(), star.blockPosition(), 1, true);
        Runnable cleanUp = () -> { discardDwarfs(helper, star); star.discard(); forceChunks(helper.getLevel(), star.blockPosition(), 1, false); };
        float[] before = new float[1];
        WhiteDwarf[] dwarf = new WhiteDwarf[1];
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            star.setHealth(star.getMaxHealth() * 0.7f);
            before[0] = star.getHealth();
            dwarf[0] = dwarfOf(helper, star, new Vec3(star.getX() + 3, star.arenaFloorY() + 3, star.getZ()));
            helper.assertFalse(star.moves().isErupting(), "pas d'onde avant la retombee");
        }));
        helper.runAfterDelay(2 + WhiteDwarf.LIFETIME - 20, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(dwarf[0].isAlive(), "la naine est encore la avant la fin de sa vie");
            near(helper, star.getHealth(), before[0], "PV de l'Etoile avant la retombee");
        }));
        helper.runAfterDelay(2 + WhiteDwarf.LIFETIME + 8, () -> orCleanUp(cleanUp, () -> {
            near(helper, star.getHealth(), before[0] + WhiteDwarf.HEAL * star.getMaxHealth(), "PV de l'Etoile apres la retombee");
            near(helper, WhiteDwarf.HEAL * star.getMaxHealth(), 150f, "5 % de 3 000");
            helper.assertTrue(star.moves().isErupting(), "la retombee declenche une eruption");
            helper.assertTrue(dwarf[0].isRemoved(), "la naine est retiree");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Ni un joueur factice, ni un projectile sans proprietaire (ni le feu) ne blessent la naine ; un vrai joueur, si, et l'eclat de Nova
     * (magie indirecte au nom du joueur) aussi ; {@code /kill} passe. Elle est un monstre : l'eclat de Nova la cherche.
     */
    @GameTest(template = "empty7", batch = "star_dwarf_fear", timeoutTicks = 60)
    public static void dwarfFearsOnlyRealPlayers(GameTestHelper helper) {
        DyingStar star = star(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = new Vec3(star.getX() + 3, star.arenaFloorY() + 3, star.getZ());
        TestPlayer real = sturdy(fighterAt(helper, "Vrai", at.add(2, 0, 0)));
        Runnable cleanUp = () -> { real.leave(); discardDwarfs(helper, star); star.discard(); };
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            DamageSource byFake = sources(helper).playerAttack(FakePlayerFactory.getMinecraft(level));
            Arrow arrow = EntityType.ARROW.create(level);
            arrow.moveTo(at);
            DamageSource ownerless = sources(helper).arrow(arrow, null);
            WhiteDwarf one = dwarfOf(helper, star, at);
            helper.assertTrue(one instanceof Enemy, "la naine est un monstre (l'eclat de Nova la cherche)");
            helper.assertTrue(one.getMaxHealth() == WhiteDwarf.HEALTH, "40 PV, pas " + one.getMaxHealth());
            one.hurt(byFake, 5);
            near(helper, one.getHealth(), 40f, "PV apres un faux joueur");
            one.hurt(ownerless, 5);
            near(helper, one.getHealth(), 40f, "PV apres un projectile sans proprietaire");
            one.hurt(sources(helper).onFire(), 5);
            one.hurt(sources(helper).fall(), 5);
            near(helper, one.getHealth(), 40f, "PV apres le feu et la chute");
            one.hurt(hit(helper, real), 5);
            near(helper, one.getHealth(), 35f, "PV apres un vrai joueur");
            WhiteDwarf two = dwarfOf(helper, star, at);
            two.hurt(sources(helper).indirectMagic(real, real), 5);
            near(helper, two.getHealth(), 35f, "PV apres l'eclat de Nova");
            WhiteDwarf three = dwarfOf(helper, star, at);
            three.hurt(sources(helper).genericKill(), Float.MAX_VALUE);
            helper.assertTrue(!three.isAlive(), "/kill la tue");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Tuee par un joueur, la naine rafraichit ceux qui sont a 8 blocs ou moins (-40 de chaleur) ; une naine orpheline ne rafraichit personne. */
    @GameTest(template = "empty7", batch = "star_dwarf_cool", timeoutTicks = 60)
    public static void killedDwarfCoolsNearby(GameTestHelper helper) {
        DyingStar star = star(helper);
        Vec3 spot = new Vec3(star.getX() + 3, star.arenaFloorY() + 1, star.getZ());
        TestPlayer close = sturdy(fighterAt(helper, "Proche", spot));
        TestPlayer far = sturdy(fighterAt(helper, "Loin", spot));
        Runnable cleanUp = () -> { close.leave(); far.leave(); discardDwarfs(helper, star); star.discard(); };
        helper.runAfterDelay(2, () -> orCleanUp(cleanUp, () -> {
            WhiteDwarf dwarf = dwarfOf(helper, star, spot);
            close.moveTo(spot.add(6, 0, 0));
            far.moveTo(spot.add(-10, 0, 0));
            star.heat().add(close, 70);
            star.heat().add(far, 70);
            near(helper, star.heat().heat(close.getUUID()), 70f, "chaleur de depart (proche)");
            dwarf.hurt(hit(helper, close), 100);
            helper.assertTrue(!dwarf.isAlive(), "la naine est tuee");
            near(helper, star.heat().heat(close.getUUID()), 30f, "chaleur de celui qui est a 6 blocs");
            near(helper, star.heat().heat(far.getUUID()), 70f, "chaleur de celui qui est a 10 blocs");
            WhiteDwarf orphan = WhiteDwarf.spawn(helper.getLevel(), null, spot, 0f);
            orphan.hurt(hit(helper, close), 100);
            helper.assertTrue(!orphan.isAlive(), "la naine orpheline est tuee");
            near(helper, star.heat().heat(close.getUUID()), 30f, "une naine orpheline ne rafraichit personne");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Une fois l'annonce passee, la gravite envoie 60 coups (un par tick) aux joueurs tires : horizontaux, vers l'Etoile, sans y ; le
     * serveur ne touche ni a la vitesse ni au drapeau de mouvement du joueur (un saut en cours se poursuit). Un joueur en creatif ne
     * recoit rien. Le joueur de test n'a pas de client : le test applique lui-meme les coups, comme le client ({@link StarPullPayload#apply}).
     */
    @GameTest(template = "empty7", batch = "star_gravity", timeoutTicks = 140)
    public static void gravityPullsTowardStar(GameTestHelper helper) {
        DyingStar star = star(helper);
        // au bord de l'arene : le coup simule fait avancer de 0,2 bloc par tick, il lui faut de la place pour 60 ticks
        Vec3 spot = new Vec3(star.getX() + 16, star.arenaFloorY() + 1, star.getZ());
        TestPlayer pulled = sturdy(fighterAt(helper, "Tire", spot));
        TestPlayer creative = sturdy(fighterAt(helper, "Creatif", spot.add(0, 0, 1)));
        creative.setGameMode(GameType.CREATIVE);
        Runnable cleanUp = () -> { pulled.leave(); creative.leave(); star.discard(); };
        Vec3 axis = star.position();
        List<Vec3> sent = new ArrayList<>();
        List<ServerPlayer> receivers = new ArrayList<>();
        // la vitesse du client simule, a part de celle du serveur
        Vec3[] client = {Vec3.ZERO};
        helper.onEachTick(() -> {
            client[0] = new Vec3(client[0].x, 0, client[0].z);
            pulled.moveTo(pulled.getX() + client[0].x, pulled.getY(), pulled.getZ() + client[0].z);
            client[0] = client[0].scale(0.6);
            star.setPos(axis);
        });
        Vec3 jump = new Vec3(0, 0.42, 0);
        double[] start = new double[2];
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(pulled) && !star.targets().contains(creative), "le survivant est une cible, pas le creatif");
            start[0] = pulled.position().distanceTo(axis);
            start[1] = creative.position().distanceTo(axis);
            pulled.setDeltaMovement(jump);
            star.moves().gravity();
        }));
        helper.onEachTick(() -> {
            for (int i = 0; i < sent.size(); i++) {
                if (receivers.get(i) == pulled) {
                    Vec3 delta = sent.get(i);
                    client[0] = StarPullPayload.apply(client[0], delta.x, delta.z);
                }
            }
            sent.clear();
            receivers.clear();
        });
        List<Vec3> all = new ArrayList<>();
        List<ServerPlayer> allReceivers = new ArrayList<>();
        star.moves().onPull((player, delta) -> { receivers.add(player); sent.add(delta); allReceivers.add(player); all.add(delta); });
        helper.runAfterDelay(READY + StarMoves.GRAVITY_WARNING - 5, () -> orCleanUp(cleanUp, () ->
                helper.assertTrue(all.isEmpty(), "pendant l'annonce, rien n'est envoye : " + all.size())));
        helper.runAfterDelay(READY + StarMoves.GRAVITY_WARNING + StarMoves.GRAVITY_TICKS + 5, () -> orCleanUp(cleanUp, () -> {
            long mine = allReceivers.stream().filter(p -> p == pulled).count();
            helper.assertTrue(mine >= StarMoves.GRAVITY_TICKS - 3 && mine <= StarMoves.GRAVITY_TICKS, "un coup par tick de tirage, pas " + mine);
            helper.assertTrue(allReceivers.stream().noneMatch(p -> p == creative), "le joueur en creatif ne recoit rien");
            for (Vec3 delta : all) {
                helper.assertTrue(delta.y == 0, "un coup n'a pas de y : " + delta.y);
                helper.assertTrue(Math.abs(delta.length() - StarMoves.GRAVITY_PULL) < 1e-6, "un coup de " + StarMoves.GRAVITY_PULL + ", pas " + delta.length());
                helper.assertTrue(delta.x < 0, "il pointe vers l'Etoile (a l'ouest du joueur) : " + delta.x);
            }
            helper.assertTrue(pulled.getDeltaMovement().equals(jump), "le serveur n'a pas touche a la vitesse du joueur : " + pulled.getDeltaMovement());
            helper.assertFalse(pulled.hurtMarked, "ni pose le drapeau de mouvement");
            double gain = start[0] - pulled.position().distanceTo(axis);
            helper.assertTrue(gain > 3, "le joueur s'est rapproche de plus de 3 blocs, pas de " + gain);
            helper.assertTrue(Math.abs(start[1] - creative.position().distanceTo(axis)) < 0.01, "le joueur en creatif n'est pas tire");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * Un joueur qui n'a jamais frappe l'Etoile (il se bat contre les naines, il vient d'arriver) et que la gravite tire est en danger : tire
     * au-dessus du trou du centre, il tombe sous l'arene et il est ramene au point de retour (4 degats), sans devenir participant.
     */
    @GameTest(template = "empty7", batch = "star_gravity_danger", timeoutTicks = 140)
    public static void pulledNewcomerReturns(GameTestHelper helper) {
        DyingStar star = star(helper);
        Vec3 axis = star.position();
        helper.onEachTick(() -> star.setPos(axis));
        TestPlayer pulled = sturdy(fighterAt(helper, "Attire", new Vec3(star.getX() + 10, star.arenaFloorY() + 1, star.getZ())));
        Runnable cleanUp = () -> { pulled.leave(); star.discard(); };
        helper.runAfterDelay(READY, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.targets().contains(pulled), "le joueur est une cible");
            helper.assertTrue(star.participants().isEmpty(), "personne n'a frappe l'Etoile");
            star.moves().gravity();
        }));
        helper.runAfterDelay(READY + StarMoves.GRAVITY_WARNING + 10, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.gravity() == DyingStar.Gravity.PULL, "la gravite tire, pas " + star.gravity());
            pulled.moveTo(star.getX() + 3, star.arenaFloorY() - 20, star.getZ());
            star.checkParticipants();
            helper.assertTrue(pulled.blockPosition().equals(star.returnPoint()),
                    "le joueur tire, en danger, est ramene au point de retour " + star.returnPoint() + ", pas en " + pulled.blockPosition());
            near(helper, pulled.getHealth(), 1000f - StellariaBoss.RETURN_DAMAGE, "PV apres le retour");
            helper.assertTrue(star.participants().isEmpty(), "etre en danger ne fait pas un participant : " + star.participants());
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Le coup d'un tick : horizontal, vers l'Etoile, de la force du tirage, nul tout pres de l'Etoile. */
    @GameTest(template = "empty", batch = "star_pull_delta")
    public static void pullDeltaPointsToStar(GameTestHelper helper) {
        Vec3 star = new Vec3(10, 50, 10);
        Vec3 delta = StarMoves.pullDelta(star, new Vec3(16, 40, 18));
        helper.assertTrue(delta.y == 0, "pas de y : " + delta.y);
        helper.assertTrue(Math.abs(delta.length() - StarMoves.GRAVITY_PULL) < 1e-9, "de la force du tirage : " + delta.length());
        helper.assertTrue(Math.abs(delta.x - -0.6 * StarMoves.GRAVITY_PULL) < 1e-9 && Math.abs(delta.z - -0.8 * StarMoves.GRAVITY_PULL) < 1e-9, "vers l'Etoile : " + delta);
        helper.assertTrue(StarMoves.pullDelta(star, new Vec3(11, 40, 10)).equals(Vec3.ZERO), "nul a 1 bloc");
        helper.succeed();
    }

    /** Cote client, le coup s'ajoute : y intact, plafond du tirage, et un joueur deja plus vite n'est pas ralenti par le plafond. */
    @GameTest(template = "empty", batch = "star_pull_apply")
    public static void pullAddsToClientVelocity(GameTestHelper helper) {
        Vec3 added = StarPullPayload.apply(new Vec3(0.1, 0.42, 0), 0.08, 0);
        helper.assertTrue(Math.abs(added.x - 0.18) < 1e-9 && added.y == 0.42 && added.z == 0, "ajoute, y intact : " + added);
        Vec3 capped = StarPullPayload.apply(new Vec3(0.28, -0.5, 0), 0.08, 0);
        helper.assertTrue(Math.abs(capped.x - StarMoves.GRAVITY_MAX_SPEED) < 1e-9 && capped.y == -0.5, "plafonne : " + capped);
        Vec3 fast = StarPullPayload.apply(new Vec3(0.5, 0, 0), 0.08, 0);
        helper.assertTrue(Math.abs(fast.x - 0.5) < 1e-9, "un joueur plus vite que le plafond garde sa vitesse : " + fast);
        helper.succeed();
    }

    /** Une naine sans Etoile disparait en moins de 210 ticks. */
    @GameTest(template = "empty7", batch = "star_dwarf_orphan", timeoutTicks = 240)
    public static void orphanDwarfVanishes(GameTestHelper helper) {
        DyingStar star = star(helper);
        WhiteDwarf orphan = WhiteDwarf.spawn(helper.getLevel(), null, new Vec3(star.getX() + 3, star.arenaFloorY() + 3, star.getZ()), 0f);
        Runnable cleanUp = () -> { orphan.discard(); star.discard(); };
        helper.runAfterDelay(WhiteDwarf.ORPHAN_TICKS - 20, () -> orCleanUp(cleanUp, () ->
                helper.assertTrue(!orphan.isRemoved(), "elle est encore la juste avant les 200 ticks")));
        helper.runAfterDelay(210, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(orphan.isRemoved(), "la naine sans Etoile a disparu");
            cleanUp.run();
            helper.succeed();
        }));
    }

    // ------------------------------------------------------------------------------------------------ la supernova

    /** Une Couronne posee au-dessus du test, et l'Etoile qui y surgit (comme a l'invocation). Chaque test appelle {@link #endCrown} en fin, meme en echec. */
    private static DyingStar crownStar(GameTestHelper helper, BlockPos center) {
        build(helper.getLevel(), center);
        DyingStar star = CrownSummon.summon(helper.getLevel(), CrownLayout.socle(center));
        helper.assertTrue(star.isAlive(), "l'Etoile surgit sur la Couronne");
        return star;
    }

    private static void endCrown(GameTestHelper helper, BlockPos center, DyingStar star, TestPlayer... players) {
        for (TestPlayer player : players) {
            player.leave();
        }
        discardDwarfs(helper, star);
        star.discard();
        clear(helper.getLevel(), center);
    }

    /** Derriere le pilier nord (a 12 blocs du centre), du cote oppose a l'Etoile : le pilier est entre elle et les yeux. */
    private static Vec3 behindNorth(BlockPos center, double sideways) {
        return new Vec3(center.getX() + 0.5 + sideways, center.getY() + 1, center.getZ() + 0.5 - 14);
    }

    /** A decouvert, en diagonale sud-est, a 11 blocs : aucun pilier sur la ligne de vue. */
    private static Vec3 exposed(BlockPos center) {
        return new Vec3(center.getX() + 0.5 + 8, center.getY() + 1, center.getZ() + 0.5 + 8);
    }

    private static int crackOf(GameTestHelper helper, BlockPos center, int pillar) {
        return helper.getLevel().getBlockState(CrownLayout.pillars(center).get(pillar)).getValue(CrownPillarBlock.CRACKS);
    }

    /**
     * Sous 25 % des PV : derniere phase. Les naines en vol sont retirees et la gravite en cours s'arrete ; la premiere charge part
     * avec la phase (un joueur est la).
     */
    @GameTest(template = "empty7", batch = "star_last_phase", timeoutTicks = 80)
    public static void lastPhaseBelowQuarter(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = sturdy(fighterAt(helper, "Dernier", new Vec3(star.getX() + 12, star.arenaFloorY() + 1, star.getZ())));
        Runnable cleanUp = () -> { player.leave(); discardDwarfs(helper, star); star.discard(); };
        helper.assertTrue(DyingStar.phaseFor(0.24f) == DyingStar.Phase.SUPERNOVA, "24 % : supernova");
        helper.assertTrue(DyingStar.phaseFor(0.26f) == DyingStar.Phase.DWARFS, "26 % : naines");
        helper.runAfterDelay(3, () -> orCleanUp(cleanUp, () -> star.setHealth(star.getMaxHealth() * 0.5f)));
        helper.runAfterDelay(6, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.DWARFS, "a 50 % : naines, pas " + star.phase());
            dwarfOf(helper, star, new Vec3(star.getX() + 3, star.arenaFloorY() + 3, star.getZ()));
            star.moves().gravity();
        }));
        helper.runAfterDelay(10, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(dwarfs(helper, star).stream().anyMatch(WhiteDwarf::isAlive), "une naine vole");
            helper.assertTrue(star.gravity() == DyingStar.Gravity.WARNING, "la gravite s'annonce, pas " + star.gravity());
            star.setHealth(star.getMaxHealth() * 0.24f);
        }));
        helper.runAfterDelay(14, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.phase() == DyingStar.Phase.SUPERNOVA, "a 24 % : derniere phase, pas " + star.phase());
            helper.assertTrue(dwarfs(helper, star).stream().noneMatch(WhiteDwarf::isAlive), "les naines sont retirees d'un coup");
            helper.assertTrue(star.gravity() == DyingStar.Gravity.NONE, "la gravite s'arrete, pas " + star.gravity());
        }));
        helper.runAfterDelay(40, () -> orCleanUp(cleanUp, () -> {
            helper.assertTrue(star.moves().supernova().charging(), "la premiere charge est partie");
            helper.assertTrue(dwarfs(helper, star).stream().noneMatch(WhiteDwarf::isAlive), "aucune naine ne repart");
            helper.assertTrue(star.gravity() == DyingStar.Gravity.NONE, "aucune gravite ne repart");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /**
     * L'eclat touche qui l'Etoile voit : un joueur cache derriere le pilier nord garde ses PV, un joueur a decouvert perd 90 % de ses PV
     * max (meme en netherite). Seul le pilier nord se fele, d'un cran.
     */
    @GameTest(template = "empty", batch = "star_supernova_hidden", timeoutTicks = 60)
    public static void supernovaSparesHiddenPlayer(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        TestPlayer hidden = sturdy(fighterAt(helper, "Cache", behindNorth(center, 0)));
        TestPlayer open = sturdy(fighterAt(helper, "Decouvert", exposed(center)));
        Runnable cleanUp = () -> endCrown(helper, center, star, hidden, open);
        orCleanUp(cleanUp, () -> {
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                open.setItemSlot(slot, new ItemStack(switch (slot) {
                    case HEAD -> Items.NETHERITE_HELMET;
                    case CHEST -> Items.NETHERITE_CHESTPLATE;
                    case LEGS -> Items.NETHERITE_LEGGINGS;
                    default -> Items.NETHERITE_BOOTS;
                }));
            }
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden, open));
            near(helper, hidden.getHealth(), 1000f, "PV de celui qui est derriere le pilier");
            near(helper, open.getHealth(), 100f, "PV de celui qui est a decouvert, en netherite (90 % perdus)");
            helper.assertTrue(crackOf(helper, center, 0) == 1, "le pilier nord est a 1 fissure, pas " + crackOf(helper, center, 0));
            for (int other = 1; other < 4; other++) {
                helper.assertTrue(crackOf(helper, center, other) == 0, "le pilier " + other + " reste intact");
            }
            helper.assertTrue(star.isExhausted(), "l'Etoile est epuisee apres l'eclat");
        });
        cleanUp.run();
        helper.succeed();
    }

    /** Apres 2 eclats derriere le meme pilier, il est fondu ; le troisieme touche le joueur cache derriere. */
    @GameTest(template = "empty", batch = "star_supernova_melted", timeoutTicks = 60)
    public static void meltedPillarNoLongerShelters(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        TestPlayer hidden = sturdy(fighterAt(helper, "Fondu", behindNorth(center, 0)));
        Runnable cleanUp = () -> endCrown(helper, center, star, hidden);
        orCleanUp(cleanUp, () -> {
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden));
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden));
            near(helper, hidden.getHealth(), 1000f, "PV apres deux eclats a l'abri");
            helper.assertTrue(crackOf(helper, center, 0) == StarSupernova.MAX_CRACKS, "le pilier est fondu, pas " + crackOf(helper, center, 0));
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden));
            near(helper, hidden.getHealth(), 100f, "le troisieme eclat touche : le pilier fondu n'abrite plus");
            helper.assertTrue(crackOf(helper, center, 0) == StarSupernova.MAX_CRACKS, "il ne se fele pas plus");
        });
        cleanUp.run();
        helper.succeed();
    }

    /** Deux joueurs derriere le meme pilier : une seule fissure par eclat. */
    @GameTest(template = "empty", batch = "star_supernova_group", timeoutTicks = 60)
    public static void groupBehindOnePillarCracksItOnce(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        TestPlayer one = sturdy(fighterAt(helper, "Un", behindNorth(center, 0)));
        TestPlayer two = sturdy(fighterAt(helper, "Deux", behindNorth(center, 1)));
        Runnable cleanUp = () -> endCrown(helper, center, star, one, two);
        orCleanUp(cleanUp, () -> {
            star.moves().supernova().blast(helper.getLevel(), List.of(one, two));
            near(helper, one.getHealth(), 1000f, "PV du premier");
            near(helper, two.getHealth(), 1000f, "PV du second");
            helper.assertTrue(crackOf(helper, center, 0) == 1, "une seule fissure pour deux abrites, pas " + crackOf(helper, center, 0));
        });
        cleanUp.run();
        helper.succeed();
    }

    /** Un joueur a 60 blocs n'est pas une cible : ni touche, ni abri fele (meme derriere un pilier). */
    @GameTest(template = "empty", batch = "star_supernova_far", timeoutTicks = 60)
    public static void supernovaSparesFarPlayers(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        // les chunks jusqu'a 60 blocs a l'est (le pilier est est sur la ligne de vue)
        BossTestKit.loadChunksAround(helper.getLevel(), center, 6);
        TestPlayer far = sturdy(fighterAt(helper, "Loin", new Vec3(center.getX() + 0.5 + 60, center.getY() + 1, center.getZ() + 0.5)));
        Runnable cleanUp = () -> endCrown(helper, center, star, far);
        orCleanUp(cleanUp, () -> {
            helper.assertTrue(far.distanceToSqr(star) > 48.0 * 48.0, "le joueur est a plus de 48 blocs");
            star.moves().supernova().blast(helper.getLevel(), List.of(far));
            near(helper, far.getHealth(), 1000f, "PV du joueur lointain");
            for (int pillar = 0; pillar < 4; pillar++) {
                helper.assertTrue(crackOf(helper, center, pillar) == 0, "le pilier " + pillar + " ne se fele pas");
            }
        });
        cleanUp.run();
        helper.succeed();
    }

    /** Apres l'eclat, l'Etoile est epuisee 200 ticks (pas 190 de moins, pas plus). */
    @GameTest(template = "empty", batch = "star_supernova_exhaust", timeoutTicks = 260)
    public static void exhaustionAfterBlast(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        Runnable cleanUp = () -> endCrown(helper, center, star);
        helper.assertTrue(StarSupernova.EXHAUST == 200, "200 ticks d'epuisement");
        helper.runAfterDelay(1, () -> orCleanUp(cleanUp, () -> {
            helper.assertFalse(star.isExhausted(), "pas epuisee avant l'eclat");
            star.moves().supernova().blast(helper.getLevel(), List.of());
            helper.assertTrue(star.isExhausted(), "epuisee juste apres l'eclat");
        }));
        helper.runAfterDelay(190, () -> orCleanUp(cleanUp, () -> helper.assertTrue(star.isExhausted(), "encore epuisee 189 ticks apres")));
        helper.runAfterDelay(205, () -> orCleanUp(cleanUp, () -> {
            helper.assertFalse(star.isExhausted(), "plus epuisee apres 200 ticks");
            cleanUp.run();
            helper.succeed();
        }));
    }

    /** Pendant la charge, la chaleur d'un joueur a decouvert, a 12 blocs, monte de 6 en 20 ticks (3 hors charge). */
    @GameTest(template = "empty7", batch = "star_supernova_heat", timeoutTicks = 60)
    public static void heatDoublesWhileCharging(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Double", 12);
        Runnable cleanUp = () -> { player.leave(); star.discard(); };
        orCleanUp(cleanUp, () -> {
            player.settle();
            List<ServerPlayer> targets = List.of(player);
            star.heat().tick(helper.getLevel(), star, targets, 10);
            star.heat().tick(helper.getLevel(), star, targets, 10);
            near(helper, star.heat().heat(player.getUUID()), StarHeat.EXPOSED, "montee hors charge");
            star.moves().supernova().startCharge();
            helper.assertTrue(star.charging() && star.moves().supernova().charging(), "l'Etoile charge");
            star.heat().tick(helper.getLevel(), star, targets, 10);
            star.heat().tick(helper.getLevel(), star, targets, 10);
            near(helper, star.heat().heat(player.getUUID()), StarHeat.EXPOSED + 6f, "montee pendant la charge : +6 en 20 ticks");
        });
        cleanUp.run();
        helper.succeed();
    }

    /** Au repos comme a la mort, les piliers reviennent intacts et la charge s'arrete. */
    @GameTest(template = "empty", batch = "star_supernova_reset", timeoutTicks = 60)
    public static void pillarsRestoreOnRestAndDeath(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        TestPlayer hidden = sturdy(fighterAt(helper, "Repos", behindNorth(center, 0)));
        Runnable cleanUp = () -> endCrown(helper, center, star, hidden);
        orCleanUp(cleanUp, () -> {
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden));
            star.moves().supernova().startCharge();
            helper.assertTrue(crackOf(helper, center, 0) == 1, "le pilier nord est fele");
            star.startRest();
            helper.assertTrue(crackOf(helper, center, 0) == 0, "au repos, le pilier revient, pas " + crackOf(helper, center, 0));
            helper.assertTrue(star.moves().supernova().cracks(0) == 0 && !star.charging() && !star.moves().supernova().charging(),
                    "au repos, plus de fissure ni de charge");
            star.moves().supernova().blast(helper.getLevel(), List.of(hidden));
            helper.assertTrue(crackOf(helper, center, 0) == 1, "refele");
            star.kill();
            helper.assertTrue(!star.isAlive(), "l'Etoile est morte");
            helper.assertTrue(crackOf(helper, center, 0) == 0, "a la mort, le pilier revient, pas " + crackOf(helper, center, 0));
            helper.assertTrue(star.moves().supernova().cracks(0) == 0, "a la mort, plus de fissure");
        });
        cleanUp.run();
        helper.succeed();
    }

    /**
     * En pleine charge, on sauve puis recharge l'Etoile : phase, charge restante, fissures, chaleur et epuisement reviennent. Une Etoile
     * d'avant la supernova (sans la cle) se charge a zero.
     */
    @GameTest(template = "empty", batch = "star_supernova_save", timeoutTicks = 60)
    public static void starSurvivesSaveAndLoad(GameTestHelper helper) {
        BlockPos center = center(helper);
        DyingStar star = crownStar(helper, center);
        TestPlayer hidden = sturdy(fighterAt(helper, "Sauve", behindNorth(center, 0)));
        Runnable cleanUp = () -> endCrown(helper, center, star, hidden);
        orCleanUp(cleanUp, () -> {
            ServerLevel level = helper.getLevel();
            star.setPhase(DyingStar.Phase.SUPERNOVA);
            star.moves().supernova().blast(level, List.of(hidden));
            star.heat().add(hidden, 40);
            star.moves().supernova().startCharge();
            for (int i = 0; i < 10; i++) {
                star.moves().supernova().tick(level);
            }
            helper.assertTrue(star.moves().supernova().remaining() == StarSupernova.CHARGE - 10, "dix ticks de charge ecoules");
            CompoundTag saved = star.saveWithoutId(new CompoundTag());
            helper.assertTrue(saved.contains("supernova"), "la cle supernova est sauvee");
            DyingStar copy = PikoEntities.DYING_STAR.get().create(level);
            copy.load(saved);
            helper.assertTrue(copy.phase() == DyingStar.Phase.SUPERNOVA, "phase retrouvee : " + copy.phase());
            helper.assertTrue(copy.moves().supernova().remaining() == StarSupernova.CHARGE - 10, "charge restante retrouvee : " + copy.moves().supernova().remaining());
            helper.assertTrue(copy.charging(), "la charge est envoyee aux clients");
            helper.assertTrue(copy.moves().supernova().cracks(0) == 1 && copy.moves().supernova().cracks(1) == 0
                    && copy.moves().supernova().cracks(2) == 0 && copy.moves().supernova().cracks(3) == 0, "fissures retrouvees");
            near(helper, copy.heat().heat(hidden.getUUID()), 40f, "chaleur retrouvee");
            helper.assertTrue(copy.isExhausted(), "epuisement retrouve");
            CompoundTag old = saved.copy();
            old.remove("supernova");
            DyingStar legacy = PikoEntities.DYING_STAR.get().create(level);
            legacy.load(old);
            helper.assertTrue(!legacy.charging() && legacy.moves().supernova().cracks(0) == 0, "une Etoile sans la cle charge a zero");
        });
        cleanUp.run();
        helper.succeed();
    }
}
