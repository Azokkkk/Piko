package fr.piko.test;

import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.joined;
import static fr.piko.test.BossTestKit.loadChunksAround;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.LeviathanTestKit.BOSS;
import static fr.piko.test.LeviathanTestKit.leviathan;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.AbyssLayout;
import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.stellaria.boss.leviathan.AbyssSummon;
import fr.piko.stellaria.boss.leviathan.LeviathanBody;
import fr.piko.stellaria.boss.leviathan.LeviathanPart;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import fr.piko.stellaria.boss.leviathan.VoidLureItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le Leviathan du neant : son corps en onze parties, ses coups par les anneaux, son vol autour de l'autel, son appat et son invocation. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class LeviathanGameTests {
    /** Quarante positions de la tete le long de +x, a 0,6 bloc (sa vitesse de vol) : le chemin est assez long pour la queue. */
    @GameTest(template = "empty")
    public static void bodyFollowsStraightPath(GameTestHelper helper) {
        LeviathanBody body = new LeviathanBody();
        for (int i = 0; i < 40; i++) {
            body.push(new Vec3(i * 0.6, 5, 2));
        }
        Vec3 head = new Vec3(39 * 0.6, 5, 2);
        for (int i = 0; i <= LeviathanBody.RINGS; i++) {
            Vec3 expected = head.subtract((i + 1) * LeviathanBody.SPACING, 0, 0);
            Vec3 actual = body.segment(i);
            helper.assertTrue(actual.distanceTo(expected) < 0.05, "le segment " + i + " est a " + expected + ", pas a " + actual);
        }
        helper.succeed();
    }

    /**
     * La tete suit un quart de cercle de rayon 6 : chaque segment reste sur le cercle (le corps suit le chemin, il ne coupe pas
     * le virage) et deux segments voisins sont a 1,5 l'un de l'autre le long du chemin, donc un peu moins en ligne droite.
     */
    @GameTest(template = "empty")
    public static void bodyFollowsTurningPath(GameTestHelper helper) {
        LeviathanBody body = new LeviathanBody();
        int steps = 60;
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI / 2 * i / (steps - 1);
            body.push(new Vec3(6 * Math.sin(angle), 5, 6 - 6 * Math.cos(angle)));
        }
        // le chemin fait 9,42 blocs : les segments 0 a 5 (1,5 a 9 blocs derriere la tete) sont sur lui
        Vec3 center = new Vec3(0, 5, 6);
        for (int i = 0; i <= 5; i++) {
            double radius = body.segment(i).distanceTo(center);
            helper.assertTrue(Math.abs(radius - 6) < 0.01, "le segment " + i + " est sur le cercle de rayon 6, pas a " + radius);
        }
        for (int i = 0; i < 5; i++) {
            double gap = body.segment(i).distanceTo(body.segment(i + 1));
            helper.assertTrue(gap > 1.45 && gap <= 1.5 + 1e-6, "les segments " + i + " et " + (i + 1) + " sont a " + gap + " : 1,5 le long de l'arc");
        }
        helper.succeed();
    }

    /**
     * Tant que le chemin est trop court, les segments s'alignent derriere la tete, dans le prolongement de son chemin ; sans
     * chemin du tout, derriere une tete tournee vers le sud (le lacet 0 de Minecraft) : au nord.
     */
    @GameTest(template = "empty")
    public static void shortPathAlignsBehindHead(GameTestHelper helper) {
        LeviathanBody still = new LeviathanBody();
        still.push(new Vec3(10, 5, 10));
        for (int i = 0; i <= LeviathanBody.RINGS; i++) {
            Vec3 expected = new Vec3(10, 5, 10 - (i + 1) * LeviathanBody.SPACING);
            helper.assertTrue(still.segment(i).distanceTo(expected) < 0.001, "a l'arret, le segment " + i + " est a " + expected + ", pas a " + still.segment(i));
        }
        LeviathanBody moving = new LeviathanBody();
        for (int i = 0; i < 3; i++) {
            moving.push(new Vec3(i * 0.6, 5, 0));
        }
        for (int i = 0; i <= LeviathanBody.RINGS; i++) {
            Vec3 expected = new Vec3(1.2 - (i + 1) * LeviathanBody.SPACING, 5, 0);
            helper.assertTrue(moving.segment(i).distanceTo(expected) < 0.001, "sur un chemin de 1,2 bloc, le segment " + i + " est a " + expected + ", pas a " + moving.segment(i));
        }
        helper.succeed();
    }

    /** Dix anneaux et la queue ont les numeros qui suivent le sien, et le niveau retrouve chacun par son numero. */
    @GameTest(template = "empty7", timeoutTicks = 40)
    public static void partsHaveConsecutiveIds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VoidLeviathan leviathan = leviathan(helper);
        PartEntity<?>[] parts = leviathan.getParts();
        helper.assertTrue(leviathan.isMultipartEntity(), "un corps en plusieurs parties");
        helper.assertTrue(parts != null && parts.length == LeviathanBody.RINGS + 1, "dix anneaux et la queue, pas " + (parts == null ? "rien" : parts.length));
        for (int i = 0; i < parts.length; i++) {
            helper.assertTrue(parts[i].getId() == leviathan.getId() + 1 + i, "la partie " + i + " a le numero " + (leviathan.getId() + 1 + i) + ", pas " + parts[i].getId());
            helper.assertTrue(level.getEntityOrPart(parts[i].getId()) == parts[i], "le niveau retrouve la partie " + i + " par son numero");
        }
        // sur le client, le numero du Leviathan vient du paquet (recreateFromPacket passe par setId) : les parties le suivent
        VoidLeviathan fromPacket = PikoEntities.VOID_LEVIATHAN.get().create(level);
        helper.assertTrue(fromPacket != null, "un Leviathan neuf");
        fromPacket.setId(7000);
        PartEntity<?>[] clientParts = fromPacket.getParts();
        for (int i = 0; i < clientParts.length; i++) {
            helper.assertTrue(clientParts[i].getId() == 7001 + i, "apres setId, la partie " + i + " a le numero " + (7001 + i) + ", pas " + clientParts[i].getId());
        }
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < parts.length; i++) {
                double gap = parts[i].position().distanceTo(leviathan.position());
                helper.assertTrue(parts[i].getId() == leviathan.getId() + 1 + i && level.getEntityOrPart(parts[i].getId()) == parts[i],
                        "la partie " + i + " est toujours retrouvee");
                double along = LeviathanBody.SPACING * (i + 1);
                helper.assertTrue(Math.abs(gap - along) < 0.5, "la partie " + i + " suit la tete, a " + gap + " blocs d'elle, pas " + along);
            }
            leviathan.discard();
            helper.succeed();
        });
    }

    /**
     * Les numeros d'un Leviathan et de ses onze parties sont reserves d'un coup dans le compteur d'entites, comme le fait le dragon
     * (MC-158205) : la generation du monde cree des entites sur d'autres fils (les animaux des chunks), et un numero de partie pris
     * par une autre entite ferait rendre celle-ci a la place de l'anneau par {@code getEntityOrPart} : un coup perdu. Un fil cree
     * des entites sans arret pendant qu'on construit 300 Leviathans : aucun numero de Leviathan ni de partie n'est celui d'une de
     * ces entites ou d'un autre Leviathan, et les parties suivent toujours leur Leviathan. Apres eux, l'entite suivante a un numero
     * plus grand que tous.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void leviathanIdsAreReserved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Integer> foreign = new ArrayList<>();
        AtomicInteger created = new AtomicInteger();
        AtomicBoolean running = new AtomicBoolean(true);
        // seul ce fil ecrit dans la liste, jusqu'au join
        Thread worldgen = new Thread(() -> {
            while (running.get()) {
                foreign.add(EntityType.MARKER.create(level).getId());
                created.incrementAndGet();
            }
        }, "numeros-d-entites");
        worldgen.setDaemon(true);
        worldgen.start();
        List<VoidLeviathan> made = new ArrayList<>();
        try {
            while (created.get() < 1000) {
                Thread.onSpinWait();
            }
            for (int i = 0; i < 300; i++) {
                made.add(PikoEntities.VOID_LEVIATHAN.get().create(level));
            }
        } finally {
            running.set(false);
            try {
                worldgen.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                helper.fail("interrompu");
            }
        }
        Set<Integer> used = new HashSet<>(foreign);
        int apart = 0, clashes = 0;
        String first = "";
        int highest = 0;
        for (VoidLeviathan leviathan : made) {
            int id = leviathan.getId();
            for (int k = 0; k <= LeviathanBody.RINGS + 1; k++) {
                int numbered = k == 0 ? id : leviathan.getParts()[k - 1].getId();
                highest = Math.max(highest, numbered);
                if (numbered != id + k) {
                    apart++;
                }
                if (!used.add(numbered)) {
                    clashes++;
                    first = first.isEmpty() ? "le numero " + numbered + " du Leviathan " + id + " (rang " + k + ")" : first;
                }
            }
        }
        helper.assertTrue(foreign.size() >= 1000, "l'autre fil a cree des entites : " + foreign.size());
        helper.assertTrue(apart == 0, apart + " parties ne suivent pas leur Leviathan");
        helper.assertTrue(clashes == 0, clashes + " numeros pris par une autre entite ou un autre Leviathan, dont " + first);
        int next = EntityType.MARKER.create(level).getId();
        helper.assertTrue(next > highest, "l'entite suivante a le numero " + next + ", pas plus que le plus haut des parties, " + highest);
        helper.succeed();
    }

    /** Un coup sur un anneau blesse le Leviathan : l'armure compte, et le joueur est participant. */
    @GameTest(template = "empty7", timeoutTicks = 40)
    public static void ringHitHurtsLeviathan(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = near(helper, leviathan, "anneau_a", 3);
        Entity ring = helper.getLevel().getEntityOrPart(leviathan.getParts()[4].getId());
        helper.assertTrue(ring instanceof LeviathanPart, "l'anneau 4 est retrouve par le niveau : " + ring);
        helper.assertTrue(ring.hurt(hit(helper, a), 10), "le coup sur l'anneau est accepte");
        float lost = 1200 - leviathan.getHealth();
        helper.assertTrue(lost > 0 && lost < 10, "il perd des PV, mais moins que les 10 du coup (armure 12), pas " + lost);
        helper.assertTrue(leviathan.participants().contains(a.getUUID()), "A est participant");
        leviathan.discard();
        helper.succeed();
    }

    /**
     * Les plafonds du socle tiennent sur les anneaux (un coup sur une partie passe par {@code getParent().hurt}) : un coup enorme d'un
     * vrai joueur sur l'anneau 2 n'enleve pas plus de 5 % des PV max, soit 60 ; un second coup enorme d'un autre joueur dans la meme
     * fenetre de 20 ticks, sur l'anneau 7, n'en enleve pas plus de 10 % en tout, soit 120 ; un troisieme, sur la queue, n'enleve plus
     * rien (a deux, les 5 % par coup suffiraient a tenir les 10 %). Le meme joueur ne frappe de toute facon pas deux fois en 10 ticks.
     */
    @GameTest(template = "empty7", timeoutTicks = 40)
    public static void ringHitIsCapped(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        try {
            TestPlayer a = near(helper, leviathan, "plafond_a", 3);
            TestPlayer b = near(helper, leviathan, "plafond_b", -3);
            TestPlayer c = near(helper, leviathan, "plafond_c", 2);
            for (TestPlayer player : List.of(a, b, c)) {
                player.settle();
            }
            float max = leviathan.getMaxHealth();
            helper.assertTrue(max == 1200 && leviathan.getHealth() == 1200, "1 200 PV sur 1 200, pas " + leviathan.getHealth() + " sur " + max);
            Entity ringA = helper.getLevel().getEntityOrPart(leviathan.getParts()[2].getId());
            Entity ringB = helper.getLevel().getEntityOrPart(leviathan.getParts()[7].getId());
            Entity tail = helper.getLevel().getEntityOrPart(leviathan.getParts()[LeviathanBody.RINGS].getId());
            helper.assertTrue(ringA instanceof LeviathanPart && ringB instanceof LeviathanPart && tail instanceof LeviathanPart,
                    "l'anneau 2, l'anneau 7 et la queue sont retrouves par le niveau : " + ringA + ", " + ringB + ", " + tail);

            helper.assertTrue(ringA.hurt(hit(helper, a), 1_000_000), "le coup enorme de A sur l'anneau 2 est accepte");
            float first = max - leviathan.getHealth();
            helper.assertTrue(first > 0.99f * 0.05f * max && first <= 0.05f * max + 0.01f, "un coup ne prend pas plus de 5 % : 60 PV, pas " + first);
            helper.assertFalse(ringA.hurt(hit(helper, a), 1_000_000), "A ne frappe pas deux fois au meme tick");

            helper.assertTrue(ringB.hurt(hit(helper, b), 1_000_000), "le coup enorme de B sur l'anneau 7 est accepte");
            float second = max - leviathan.getHealth();
            helper.assertTrue(second > first, "le second coup porte, pas " + second + " apres " + first);
            helper.assertTrue(second <= 0.10f * max + 0.01f, "deux coups dans la meme seconde ne prennent pas plus de 10 % : 120 PV, pas " + second);

            tail.hurt(hit(helper, c), 1_000_000);
            float third = max - leviathan.getHealth();
            helper.assertTrue(third <= 0.10f * max + 0.01f, "un troisieme coup dans la meme seconde ne prend rien de plus : 120 PV, pas " + third);
            helper.assertTrue(leviathan.participants().containsAll(List.of(a.getUUID(), b.getUUID())), "A et B sont participants : " + leviathan.participants());
        } finally {
            leviathan.discard();
        }
        helper.succeed();
    }

    /**
     * Sa victoire accorde le progres que {@code advancement()} nomme : le serveur le a charge (l'octroi ignore sans bruit un
     * identifiant inconnu, comme l'Archonte dans {@code rewardsGoToParticipantsOnly}). Le participant l'a apres la mort, pas avant.
     */
    @GameTest(template = "empty7", timeoutTicks = 40)
    public static void leviathanAdvancementIsLoaded(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        TestPlayer a = joined(helper, leviathan, "boss_progres", 3);
        try {
            helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(Piko.id("void_leviathan")) != null,
                    "le serveur a charge le progres piko:void_leviathan");
            helper.assertTrue(leviathan.hurt(hit(helper, a), 6), "A frappe");
            helper.assertFalse(StellariaAdvancements.has(a, "void_leviathan"), "pas de progres avant la victoire");
            leviathan.die(hit(helper, a));
            helper.assertTrue(StellariaAdvancements.has(a, "void_leviathan"), "A, participant, a le progres piko:void_leviathan apres la mort du Leviathan");
        } finally {
            a.leave();
            leviathan.discard();
        }
        helper.succeed();
    }

    /** Sauvegarde puis relecture dans un Leviathan neuf : onze parties, un coup sur l'anneau 2 le blesse, le point d'attache reste. */
    @GameTest(template = "empty7", timeoutTicks = 60)
    public static void ringHitAfterSaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VoidLeviathan original = leviathan(helper);
        BlockPos home = original.home().offset(1, 0, 2);
        original.setHome(home);
        CompoundTag saved = original.saveWithoutId(new CompoundTag());
        original.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        VoidLeviathan copy = PikoEntities.VOID_LEVIATHAN.get().create(level);
        helper.assertTrue(copy != null, "un Leviathan neuf");
        copy.load(saved);
        helper.assertTrue(level.addFreshEntity(copy), "le Leviathan relu revient");
        helper.assertTrue(copy.getParts().length == LeviathanBody.RINGS + 1, "onze parties, pas " + copy.getParts().length);
        helper.assertTrue(copy.home().equals(home), "point d'attache " + home + ", pas " + copy.home());
        helper.runAfterDelay(5, () -> {
            PartEntity<?> ring = copy.getParts()[2];
            helper.assertTrue(level.getEntityOrPart(ring.getId()) == ring, "le niveau retrouve l'anneau 2 du Leviathan relu par son numero " + ring.getId()
                    + " (Leviathan " + copy.getId() + ", tick " + copy.tickCount + ", retire " + copy.isRemoved() + ") : il rend " + level.getEntityOrPart(ring.getId()));
            TestPlayer a = near(helper, copy, "anneau_relu", 3);
            helper.assertTrue(ring.hurt(hit(helper, a), 10), "le coup sur l'anneau 2 est accepte");
            helper.assertTrue(copy.getHealth() < 1200, "le Leviathan relu est blesse, PV " + copy.getHealth());
            helper.assertTrue(copy.home().equals(home), "point d'attache garde apres le coup");
            copy.discard();
            helper.succeed();
        });
    }

    /**
     * Il vole 240 ticks sans attaque : toujours a 40 blocs ou moins de son point d'attache a l'horizontale, et il tourne vraiment
     * (il a parcouru plus de 100 blocs, a 14 blocs du centre a quelques blocs pres sur la fin). Les neuf chunks autour sont
     * forces : un chunk qui n'est pas anime pour les entites fige un Leviathan qui y entre. Seul de son lot : il vole a travers
     * les tests voisins.
     */
    @GameTest(template = "empty", batch = "leviathan_flight", timeoutTicks = 260)
    public static void leviathanCirclesNearHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BOSS);
        int chunkX = spot.getX() >> 4, chunkZ = spot.getZ() >> 4;
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                level.setChunkForced(x, z, true);
            }
        }
        loadChunksAround(level, spot, 3);
        VoidLeviathan leviathan = leviathan(helper);
        Vec3 home = Vec3.atBottomCenterOf(leviathan.home());
        double[] travelled = {0};
        Vec3[] last = {leviathan.position()};
        helper.onEachTick(() -> {
            Vec3 now = leviathan.position();
            travelled[0] += now.distanceTo(last[0]);
            last[0] = now;
            double flat = Math.sqrt(now.subtract(home).multiply(1, 0, 1).lengthSqr());
            helper.assertTrue(flat <= 40, "a plus de 40 blocs de son point d'attache : " + flat);
        });
        helper.runAtTickTime(240, () -> {
            Vec3 now = leviathan.position();
            double flat = Math.sqrt(now.subtract(home).multiply(1, 0, 1).lengthSqr());
            double expectedHeight = leviathan.altar().getY() + VoidLeviathan.CIRCLE_HEIGHT;
            leviathan.discard();
            for (int x = chunkX - 1; x <= chunkX + 1; x++) {
                for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                    level.setChunkForced(x, z, false);
                }
            }
            helper.assertTrue(travelled[0] > 100, "il a vole, parcouru " + travelled[0]);
            helper.assertTrue(Math.abs(flat - VoidLeviathan.CIRCLE_RADIUS) <= 4, "il tourne a 14 blocs du centre, pas a " + flat);
            helper.assertTrue(Math.abs(now.y - expectedHeight) <= 3, "il tourne a " + expectedHeight + " de haut, pas a " + now.y);
            helper.succeed();
        });
    }

    /**
     * Ses valeurs : PV, armure, arene, musique (sa recompense : {@link #leviathanGivesHeartAndTrophy}) ; ni l'eau ni un joueur ne le
     * poussent ; les parties parlent pour lui.
     */
    @GameTest(template = "empty7")
    public static void leviathanStatsAndParts(GameTestHelper helper) {
        VoidLeviathan leviathan = leviathan(helper);
        helper.assertTrue(leviathan.getMaxHealth() == 1200 && leviathan.getHealth() == 1200, "1 200 PV, pas " + leviathan.getHealth() + " sur " + leviathan.getMaxHealth());
        helper.assertTrue(leviathan.getArmorValue() == 12, "armure 12, pas " + leviathan.getArmorValue());
        helper.assertTrue(leviathan.noPhysics && leviathan.isNoGravity(), "sans collision ni gravite");
        BlockPos altar = leviathan.home().below(VoidLeviathan.HOME_HEIGHT);
        helper.assertTrue(leviathan.altar().equals(altar), "l'autel est a 8 blocs sous son point d'attache : " + leviathan.altar());
        helper.assertTrue(leviathan.arenaFloorY() == altar.getY() - 1, "le sol de l'arene est sous l'autel : " + leviathan.arenaFloorY());
        helper.assertTrue(leviathan.returnPoint().equals(AbyssLayout.returnPoint(altar)), "le point de retour est a 3 blocs au sud de l'autel : " + leviathan.returnPoint());
        helper.assertTrue(leviathan.music() == PikoSounds.MUSIC_LEVIATHAN, "sa musique");
        helper.assertFalse(leviathan.isPushable(), "rien ne le pousse");
        Vec3 before = leviathan.getDeltaMovement();
        leviathan.push(5, 5, 5);
        helper.assertTrue(leviathan.getDeltaMovement().equals(before), "une poussee ne lui fait rien");
        for (int i = 0; i <= LeviathanBody.RINGS; i++) {
            LeviathanPart part = (LeviathanPart) leviathan.getParts()[i];
            float side = 1.8f * LeviathanBody.scale(i);
            helper.assertTrue(Math.abs(part.getBbWidth() - side) < 0.001 && Math.abs(part.getBbHeight() - side) < 0.001,
                    "la partie " + i + " fait " + side + " de cote, pas " + part.getBbWidth() + " sur " + part.getBbHeight());
            helper.assertTrue(part.isPickable(), "la partie " + i + " se vise");
            helper.assertTrue(part.getParent() == leviathan && part.is(leviathan) && part.is(part), "la partie " + i + " est son Leviathan");
            helper.assertFalse(part.shouldBeSaved(), "la partie " + i + " n'est pas sauvee");
        }
        helper.assertTrue(LeviathanBody.scale(0) == 1 && Math.abs(LeviathanBody.scale(LeviathanBody.RINGS - 1) - 0.45f) < 0.001,
                "de 1 au premier anneau a 0,45 au dernier");
        leviathan.discard();
        helper.succeed();
    }

    /**
     * Sa recompense : un coeur du neant et le trophee du Leviathan, un de chaque. Un Leviathan cree sans etre ajoute au niveau suffit
     * (le tirage de sa table ne lit rien du monde) : rien a retirer apres le test.
     */
    @GameTest(template = "empty")
    public static void leviathanGivesHeartAndTrophy(GameTestHelper helper) {
        VoidLeviathan leviathan = PikoEntities.VOID_LEVIATHAN.get().create(helper.getLevel());
        List<ItemStack> rewards = leviathan.rollRewards(new TestPlayer(helper.getLevel(), "leviathan_part"));
        helper.assertTrue(rewards.size() == 3, "trois piles (coeur, trophee, ecailles), pas " + rewards);
        helper.assertTrue(rewards.stream().filter(stack -> stack.is(PikoItems.VOID_HEART.get())).mapToInt(ItemStack::getCount).sum() == 1,
                "un coeur du neant : " + rewards);
        helper.assertTrue(rewards.stream().filter(stack -> stack.is(PikoItems.LEVIATHAN_TROPHY.get())).mapToInt(ItemStack::getCount).sum() == 1,
                "un trophee du Leviathan : " + rewards);
        helper.succeed();
    }

    /** Il laisse aussi deux ecailles du neant, de quoi tisser le voile. */
    @GameTest(template = "empty")
    public static void leviathanGivesTwoScales(GameTestHelper helper) {
        VoidLeviathan leviathan = PikoEntities.VOID_LEVIATHAN.get().create(helper.getLevel());
        List<ItemStack> rewards = leviathan.rollRewards(new TestPlayer(helper.getLevel(), "ecaille"));
        helper.assertTrue(rewards.stream().filter(stack -> stack.is(PikoItems.VOID_HEART.get())).mapToInt(ItemStack::getCount).sum() == 1,
                "un coeur du neant : " + rewards);
        helper.assertTrue(rewards.stream().filter(stack -> stack.is(PikoItems.LEVIATHAN_TROPHY.get())).mapToInt(ItemStack::getCount).sum() == 1,
                "un trophee du Leviathan : " + rewards);
        helper.assertTrue(rewards.stream().filter(stack -> stack.is(PikoItems.VOID_SCALE.get())).mapToInt(ItemStack::getCount).sum() == 2,
                "deux ecailles du neant : " + rewards);
        helper.succeed();
    }

    /** La recette sans forme : 4 ecailles et 4 lingots d'abyssium donnent 1 voile du neant. */
    @GameTest(template = "empty")
    public static void voidVeilRecipe(GameTestHelper helper) {
        ItemStack scale = new ItemStack(PikoItems.VOID_SCALE.get());
        ItemStack abyssium = new ItemStack(PikoItems.ABYSSIUM_INGOT.get());
        var level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(scale, abyssium, scale, abyssium, ItemStack.EMPTY, abyssium, scale, abyssium, scale));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("void_veil")), "la recette piko:void_veil : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.VOID_VEIL.get()) && result.getCount() == 1, "un voile du neant : " + result);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ l'appat du neant

    /**
     * L'autel des tests de l'appat : tres haut au-dessus du test, la ou rien d'autre ne se pose. Ces tests ont chacun leur lot, hors
     * du lot par defaut : un lot qui pose des autels et fait surgir des Leviathans ne se melange pas aux tests des boss.
     */
    private static BlockPos lureAltar(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /**
     * Pose, sur une table rase, l'autel, son sol de pierre et les {@code pedestals} premiers socles (nord, est, sud, ouest) : pas
     * l'Abime entier, seulement ce que l'appat regarde. Les socles sont a 22 blocs : le niveau charge leurs chunks a la pose.
     */
    private static void buildAltar(ServerLevel level, BlockPos altar, int pedestals) {
        clearAltar(level, altar);
        level.setBlock(altar.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(altar, PikoBlocks.VOID_ALTAR.get().defaultBlockState(), 3);
        List<BlockPos> sockets = AbyssLayout.pedestals(altar);
        for (int i = 0; i < pedestals; i++) {
            level.setBlock(sockets.get(i), PikoBlocks.ABYSS_PEDESTAL.get().defaultBlockState(), 3);
        }
    }

    /** Retire l'autel, son sol et les quatre socles : le test suivant, qui peut tomber au meme endroit, repart d'une table rase. */
    private static void clearAltar(ServerLevel level, BlockPos altar) {
        level.setBlock(altar.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(altar, Blocks.AIR.defaultBlockState(), 3);
        for (BlockPos pedestal : AbyssLayout.pedestals(altar)) {
            level.setBlock(pedestal, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Un clic droit de {@code player} sur {@code pos}, l'appat en main (au nombre de {@code count}), comme dans le jeu : le niveau de test n'est pas Stellaria. */
    private static InteractionResult useLure(ServerPlayer player, BlockPos pos, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.VOID_LURE.get(), count));
        return player.getMainHandItem().getItem().useOn(lureContext(player, pos));
    }

    /** Le contexte d'un clic droit de {@code player} sur {@code pos}, avec un appat en main. */
    private static UseOnContext lureContextWithLure(ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.VOID_LURE.get()));
        return lureContext(player, pos);
    }

    private static UseOnContext lureContext(ServerPlayer player, BlockPos pos) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static List<VoidLeviathan> leviathansAround(ServerLevel level, BlockPos altar) {
        return level.getEntitiesOfClass(VoidLeviathan.class, new AABB(altar).inflate(AbyssSummon.ALREADY_RANGE));
    }

    /** Hors de Stellaria (le niveau de test ne l'est pas), l'appat reste dans la main, et rien ne surgit. */
    @GameTest(template = "empty", batch = "leviathan_lure")
    public static void lureRefusedOutsideStellaria(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        TestPlayer player = new TestPlayer(level, "boss_appat_ciel");
        helper.assertTrue(AbyssSummon.checkArena(level, altar), "l'autel, son sol et ses quatre socles : une arene valide");
        AbyssSummon.Refusal refusal = AbyssSummon.check(level, player, altar);
        helper.assertTrue(refusal == AbyssSummon.Refusal.NOT_STELLARIA, "hors de Stellaria : refus NOT_STELLARIA, pas " + refusal);
        InteractionResult result = useLure(player, altar, 1);
        boolean kept = player.getMainHandItem().is(PikoItems.VOID_LURE.get()) && player.getMainHandItem().getCount() == 1;
        boolean quiet = leviathansAround(level, altar).isEmpty();
        clearAltar(level, altar);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "l'appat reste, pas " + player.getMainHandItem());
        helper.assertTrue(quiet, "aucun Leviathan ne surgit");
        helper.succeed();
    }

    /** Une machine (faux joueur) ne reveille rien, meme sur un autel parfait : refus MACHINE, l'appat reste. */
    @GameTest(template = "empty", batch = "leviathan_lure")
    public static void lureRefusedForMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "boss_appat_machine", GameType.SURVIVAL);
        AbyssSummon.Refusal refusal = AbyssSummon.check(level, machine, altar);
        helper.assertTrue(refusal == AbyssSummon.Refusal.MACHINE, "une machine : refus MACHINE, pas " + refusal);
        InteractionResult result = useLure(machine, altar, 1);
        boolean kept = machine.getMainHandItem().is(PikoItems.VOID_LURE.get()) && machine.getMainHandItem().getCount() == 1;
        boolean quiet = leviathansAround(level, altar).isEmpty();
        clearAltar(level, altar);
        helper.assertTrue(result == InteractionResult.FAIL, "le clic est refuse, pas " + result);
        helper.assertTrue(kept, "l'appat reste, pas " + machine.getMainHandItem());
        helper.assertTrue(quiet, "aucun Leviathan ne surgit");
        helper.succeed();
    }

    /** Un autel seul n'est pas un Abime : il lui faut son sol, et ses quatre socles (trois ne suffisent pas). */
    @GameTest(template = "empty", batch = "leviathan_lure")
    public static void altarNeedsItsPedestals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 0);
        boolean alone = AbyssSummon.checkArena(level, altar);
        List<BlockPos> pedestals = AbyssLayout.pedestals(altar);
        boolean[] steps = new boolean[5];
        for (int i = 0; i < 3; i++) {
            level.setBlock(pedestals.get(i), PikoBlocks.ABYSS_PEDESTAL.get().defaultBlockState(), 3);
        }
        steps[0] = AbyssSummon.checkArena(level, altar);
        level.setBlock(pedestals.get(3), PikoBlocks.ABYSS_PEDESTAL.get().defaultBlockState(), 3);
        steps[1] = AbyssSummon.checkArena(level, altar);
        // un autre bloc que l'autel, ou rien sous lui, ou un socle de moins : plus d'arene
        level.setBlock(altar.below(), Blocks.AIR.defaultBlockState(), 3);
        steps[2] = AbyssSummon.checkArena(level, altar);
        level.setBlock(altar.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(altar, Blocks.STONE.defaultBlockState(), 3);
        steps[3] = AbyssSummon.checkArena(level, altar);
        level.setBlock(altar, PikoBlocks.VOID_ALTAR.get().defaultBlockState(), 3);
        steps[4] = AbyssSummon.checkArena(level, altar);
        clearAltar(level, altar);
        helper.assertFalse(alone, "l'autel seul n'est pas une arene");
        helper.assertFalse(steps[0], "trois socles sur quatre : pas une arene");
        helper.assertTrue(steps[1], "les quatre socles : une arene");
        helper.assertFalse(steps[2], "sans sol sous l'autel : pas une arene");
        helper.assertFalse(steps[3], "sans l'autel du neant (de la pierre) : pas une arene");
        helper.assertTrue(steps[4], "l'autel revenu : une arene");
        helper.succeed();
    }

    /** Il surgit du vide, 20 blocs sous l'autel (sous la plateforme), chez lui 8 blocs au-dessus de l'autel, au plein de ses 1 200 PV. */
    @GameTest(template = "empty", batch = "leviathan_summon", timeoutTicks = 60)
    public static void summonRisesBelowThePlatform(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        VoidLeviathan leviathan = AbyssSummon.summon(level, altar);
        try {
            helper.assertTrue(leviathan.isAlive() && level.getEntity(leviathan.getUUID()) == leviathan, "il vit dans le niveau");
            helper.assertTrue(leviathan.getY() < altar.getY(), "il surgit sous la plateforme : y " + leviathan.getY() + " pour un autel en " + altar.getY());
            helper.assertTrue(Math.abs(leviathan.getY() - (altar.getY() - 20)) < 0.01, "20 blocs sous l'autel, pas en " + leviathan.getY());
            helper.assertTrue(Math.abs(leviathan.getX() - (altar.getX() + 0.5)) < 0.01 && Math.abs(leviathan.getZ() - (altar.getZ() + 0.5)) < 0.01,
                    "dans l'axe de l'autel, pas en " + leviathan.position());
            helper.assertTrue(leviathan.home().equals(altar.above(8)), "chez lui 8 blocs au-dessus de l'autel : " + altar.above(8) + ", pas " + leviathan.home());
            helper.assertTrue(leviathan.altar().equals(altar), "son autel est celui qu'on a clique : " + leviathan.altar());
            helper.assertTrue(leviathan.getMaxHealth() == 1200 && leviathan.getHealth() == 1200,
                    "1 200 PV sur 1 200, pas " + leviathan.getHealth() + " sur " + leviathan.getMaxHealth());
        } catch (RuntimeException e) {
            leviathan.discard();
            clearAltar(level, altar);
            throw e;
        }
        // quelques ticks plus tard, il est toujours la, et chez lui (l'arene ne le renvoie pas, rien ne l'efface)
        helper.runAfterDelay(5, () -> {
            boolean alive = leviathan.isAlive();
            BlockPos home = leviathan.home();
            leviathan.discard();
            clearAltar(level, altar);
            helper.assertTrue(alive, "il est toujours vivant apres 5 ticks");
            helper.assertTrue(home.equals(altar.above(8)), "il est toujours chez lui : " + home);
            helper.succeed();
        });
    }

    /** Tant qu'un Leviathan vit a 48 blocs de l'autel, un second appat est refuse : ALREADY (la dimension est celle de Stellaria, ici). */
    @GameTest(template = "empty", batch = "leviathan_summon", timeoutTicks = 60)
    public static void secondLureRefusedWhileAlive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        TestPlayer player = new TestPlayer(level, "boss_appat_deux");
        VoidLeviathan leviathan = AbyssSummon.summon(level, altar);
        AbyssSummon.Refusal refusal = AbyssSummon.check(level, player, altar, true);
        leviathan.discard();
        clearAltar(level, altar);
        helper.assertTrue(refusal == AbyssSummon.Refusal.ALREADY, "un Leviathan vivant : refus ALREADY, pas " + refusal);
        helper.succeed();
    }

    /**
     * Le clic jusqu'au bout, comme dans Stellaria (le niveau de test ne l'est pas) : le Leviathan surgit, et l'appat se consomme
     * (un sur deux). Seul de son lot : un autre Leviathan a 48 blocs de l'autel (celui d'un test voisin) lui ferait dire ALREADY. Les
     * entites des chunks autour sont dites chargees : le vrai test du niveau est {@link #lureAcceptsOnceEntitiesLoad}.
     */
    @GameTest(template = "empty", batch = "leviathan_lure_click", timeoutTicks = 60)
    public static void lureSummonsAndIsConsumed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        TestPlayer player = new TestPlayer(level, "boss_appat_clic");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.VOID_LURE.get(), 2));
        // les chunks a 48 blocs de l'autel ne sont pas charges ici : on dit que leurs entites le sont (le vrai test a son propre test)
        AbyssSummon.Refusal refusal = AbyssSummon.check(level, player, altar, true, chunk -> true);
        InteractionResult result = VoidLureItem.invoke(lureContext(player, altar), true, chunk -> true);
        List<VoidLeviathan> risen = leviathansAround(level, altar);
        boolean oneRisen = risen.size() == 1 && risen.get(0).isAlive() && risen.get(0).altar().equals(altar);
        risen.forEach(Entity::discard);
        clearAltar(level, altar);
        helper.assertTrue(refusal == null, "un autel valide, un vrai joueur, aucun Leviathan : rien ne s'y oppose, pas " + refusal);
        helper.assertTrue(result == InteractionResult.CONSUME, "le clic est accepte, pas " + result);
        helper.assertTrue(oneRisen, "un Leviathan, et un seul, surgit de cet autel : " + risen.size());
        helper.assertTrue(player.getMainHandItem().is(PikoItems.VOID_LURE.get()) && player.getMainHandItem().getCount() == 1,
                "un appat sur deux est consomme, pas " + player.getMainHandItem());
        helper.succeed();
    }

    /**
     * Les entites d'un chunk se chargent apres lui : tant que celles des chunks a 48 blocs de l'autel ne le sont pas, un Leviathan deja
     * la pourrait ne pas etre vu, et un second surgirait (deux recompenses). L'appat est refuse (LOADING) et reste dans la main. Le test
     * dit chunk par chunk ce qui est charge : un seul chunk du carre de 7 sur 7 qui manque suffit, et tous sont demandes. Une fois
     * tout charge, rien ne s'oppose.
     */
    @GameTest(template = "empty", batch = "leviathan_lure_wait", timeoutTicks = 40)
    public static void summonWaitsForEntities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        buildAltar(level, altar, 4);
        TestPlayer player = new TestPlayer(level, "boss_appat_chargement");
        int centerX = altar.getX() >> 4, centerZ = altar.getZ() >> 4;
        Set<Long> asked = new HashSet<>();
        AbyssSummon.Refusal allLoaded = AbyssSummon.check(level, player, altar, true, chunk -> {
            asked.add(chunk);
            return true;
        });
        List<AbyssSummon.Refusal> missing = new ArrayList<>();
        // un chunk manque : le centre, un coin, le bord le plus loin de chaque cote
        for (int[] at : new int[][] {{0, 0}, {-3, -3}, {3, 3}, {-3, 3}, {3, -3}, {3, 0}, {0, -3}}) {
            long absent = ChunkPos.asLong(centerX + at[0], centerZ + at[1]);
            missing.add(AbyssSummon.check(level, player, altar, true, chunk -> chunk != absent));
        }
        LongPredicate noneLoaded = chunk -> false;
        InteractionResult click = VoidLureItem.invoke(lureContextWithLure(player, altar), true, noneLoaded);
        boolean kept = player.getMainHandItem().is(PikoItems.VOID_LURE.get()) && player.getMainHandItem().getCount() == 1;
        List<VoidLeviathan> risen = leviathansAround(level, altar);
        risen.forEach(Entity::discard);
        clearAltar(level, altar);
        helper.assertTrue(allLoaded == null, "tout est charge, un autel valide : rien ne s'y oppose, pas " + allLoaded);
        Set<Long> square = new HashSet<>();
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                square.add(ChunkPos.asLong(x, z));
            }
        }
        helper.assertTrue(asked.equals(square), "les 49 chunks a 48 blocs de l'autel sont demandes, pas " + asked.size());
        for (AbyssSummon.Refusal refusal : missing) {
            helper.assertTrue(refusal == AbyssSummon.Refusal.LOADING, "un chunk dont les entites ne sont pas chargees : refus LOADING, pas " + refusal);
        }
        helper.assertTrue(click == InteractionResult.FAIL, "le clic est refuse, pas " + click);
        helper.assertTrue(kept, "l'appat reste, comme pour tout refus, pas " + player.getMainHandItem());
        helper.assertTrue(risen.isEmpty(), "aucun Leviathan ne surgit : " + risen.size());
        helper.succeed();
    }

    /**
     * Le vrai test du niveau ({@code ServerLevel.areEntitiesLoaded}) est celui de l'appat : autour d'un autel dont personne n'a charge
     * les chunks, il dit LOADING ; sur un autel dont les chunks a 48 blocs sont charges et gardes, les entites finissent par l'etre et
     * l'appat ne reste pas refuse pour toujours. Seul de son lot : il force 121 chunks.
     */
    @GameTest(template = "empty", batch = "leviathan_lure_loading", timeoutTicks = 200)
    public static void lureAcceptsOnceEntitiesLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = lureAltar(helper);
        TestPlayer player = new TestPlayer(level, "boss_appat_charge");
        // un autel que personne n'a charge autour (la pose charge son chunk et ceux des socles, pas le carre de 7 sur 7) : le vrai test du niveau dit non
        BlockPos lonely = altar.offset(1_000_000, 0, 1_000_000);
        buildAltar(level, lonely, 4);
        AbyssSummon.Refusal unloaded = AbyssSummon.check(level, player, lonely, true);
        clearAltar(level, lonely);
        helper.assertTrue(unloaded == AbyssSummon.Refusal.LOADING, "autour d'un autel dont les chunks ne sont pas charges, le niveau dit LOADING, pas " + unloaded);
        buildAltar(level, altar, 4);
        forceChunks(level, altar, 3, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    AbyssSummon.Refusal refusal = AbyssSummon.check(level, player, altar, true);
                    helper.assertTrue(refusal == null, "les entites des chunks autour de l'autel se chargent : " + refusal);
                })
                .thenExecute(() -> {
                    forceChunks(level, altar, 3, false);
                    clearAltar(level, altar);
                })
                .thenSucceed();
    }

    /** La recette sans forme : 4 lingots d'aurorium, 1 halo de l'Archonte et 4 abyssites brutes donnent 1 appat du neant. */
    @GameTest(template = "empty", batch = "leviathan_lure")
    public static void voidLureRecipe(GameTestHelper helper) {
        ItemStack aurorium = new ItemStack(PikoItems.AURORIUM_INGOT.get());
        ItemStack halo = new ItemStack(PikoItems.ARCHON_HALO.get());
        ItemStack abyssite = new ItemStack(PikoItems.RAW_ABYSSITE.get());
        var level = helper.getLevel();
        CraftingInput full = CraftingInput.of(3, 3, List.of(aurorium, abyssite, aurorium, abyssite, halo, abyssite, aurorium, abyssite, aurorium));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, full, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("void_lure")), "la recette piko:void_lure : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(full, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.VOID_LURE.get()) && result.getCount() == 1, "un appat du neant : " + result);

        CraftingInput short3 = CraftingInput.of(3, 3, List.of(aurorium, abyssite, aurorium, abyssite, halo, abyssite, aurorium, abyssite, ItemStack.EMPTY));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, short3, level).filter(r -> r.id().equals(Piko.id("void_lure"))).isEmpty(),
                "trois lingots d'aurorium ne suffisent pas");
        CraftingInput noHalo = CraftingInput.of(3, 3, List.of(aurorium, abyssite, aurorium, abyssite, ItemStack.EMPTY, abyssite, aurorium, abyssite, aurorium));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, noHalo, level).filter(r -> r.id().equals(Piko.id("void_lure"))).isEmpty(),
                "sans le halo, pas d'appat");
        helper.succeed();
    }

    /**
     * Une tete qui attend (l'annonce d'une plongee dure 30 ticks) ne pousse pas de doublons dans le chemin du corps : le tampon
     * garde 64 positions, et rempli de la meme position il redresserait la queue au nord. Apres 200 ticks sur place (avec un tremblement
     * de moins de 0,01 bloc), chaque segment est ou il etait.
     */
    @GameTest(template = "empty")
    public static void bodyKeepsShapeWhenHeadHovers(GameTestHelper helper) {
        LeviathanBody body = new LeviathanBody();
        for (int i = 0; i < 40; i++) {
            body.push(new Vec3(i * 0.6, 5, 2));
        }
        Vec3 head = new Vec3(39 * 0.6, 5, 2);
        Vec3[] before = new Vec3[LeviathanBody.RINGS + 1];
        for (int i = 0; i < before.length; i++) {
            before[i] = body.segment(i);
        }
        for (int tick = 0; tick < 200; tick++) {
            body.push(head.add((tick % 3) * 0.004, 0, 0));
        }
        for (int i = 0; i < before.length; i++) {
            double moved = body.segment(i).distanceTo(before[i]);
            helper.assertTrue(moved < 0.02, "le segment " + i + " a bouge de " + moved + " pendant que la tete attendait");
        }
        helper.succeed();
    }
}
