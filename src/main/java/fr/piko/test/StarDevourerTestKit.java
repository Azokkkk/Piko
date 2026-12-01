package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.loadChunksAround;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;

import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.WellPiece;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.devourer.DevourerLastPhase;
import fr.piko.stellaria.boss.devourer.DevourerMemories;
import fr.piko.stellaria.boss.devourer.DevourerPull;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import fr.piko.stellaria.boss.devourer.VoidEater;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Aides communes aux tests du Devoreur d'etoiles : un Devoreur neuf dans la boite du test, et le Puits pose tres haut au-dessus. */
final class StarDevourerTestKit {
    private StarDevourerTestKit() {}

    /** Les chunks a charger autour du centre du Puits : il tient dans 19 blocs de chaque cote, soit 2 chunks et une marge. */
    static final int LOADED_RADIUS = 3;

    /**
     * Ou naissent les Devoreurs des tests sans Puits : dans la boite de {@code empty7}, comme le Chronarque (le niveau doit suivre l'entite,
     * donc son chunk doit etre charge).
     */
    static final BlockPos BOSS = new BlockPos(3, 2, 3);

    /** La colonne d'anneau 10 au sud-est (7, 7) et au nord-ouest (-7, -7) du centre : aucun pylone entre elles et la gueule. */
    static final Vec3 SOUTH_EAST = new Vec3(7, 0, 7);
    static final Vec3 NORTH_WEST = new Vec3(-7, 0, -7);

    /** Un Devoreur neuf a {@link #BOSS}, qui doit etre suivi par le niveau (sinon le test n'est pas isole). */
    static StarDevourer devourer(GameTestHelper helper) {
        StarDevourer devourer = helper.spawn(PikoEntities.STAR_DEVOURER.get(), BOSS);
        helper.assertTrue(helper.getLevel().getEntity(devourer.getUUID()) == devourer,
                "le niveau suit le Devoreur, donc son chunk est charge ; pas le cas en " + devourer.blockPosition());
        return devourer;
    }

    /** Le centre du Puits des tests (le bloc au milieu du dessus de la plateforme) : tres haut au-dessus du test, la ou rien d'autre ne se pose. */
    static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Le milieu du bloc central, au niveau ou l'on se tient (un bloc au-dessus de la plateforme) : l'axe du Puits. */
    static Vec3 axis(BlockPos center) {
        return new Vec3(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
    }

    /** La distance a l'horizontale entre deux points. */
    static double flat(Vec3 a, Vec3 b) {
        return Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
    }

    /** Les Devoreurs a 48 blocs ou moins de {@code pos}. */
    static List<StarDevourer> devourersAround(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(StarDevourer.class, new AABB(pos).inflate(StarDevourer.ARENA_RANGE));
    }

    /** Charge les chunks, repart d'une table rase et pose le Puits entier (plateforme, horizon, pylones, autel). */
    static void build(ServerLevel level, BlockPos center) {
        loadChunksAround(level, center, LOADED_RADIUS);
        clear(level, center);
        WellLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
    }

    /** Retire tout ce que le Puits pose : le test suivant, qui peut tomber au meme endroit, repart d'une table rase. */
    static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = WellPiece.box(center);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Pose le Puits au-dessus du test et force ses chunks : le Devoreur doit y etre anime a chaque tick. */
    static BlockPos well(GameTestHelper helper) {
        BlockPos center = center(helper);
        build(helper.getLevel(), center);
        forceChunks(helper.getLevel(), center, 2, true);
        return center;
    }

    /**
     * Retire les ecouteurs, les joueurs, les Devoreurs, leurs aiguilles fantomes et leurs mangeurs, et le Puits, et libere les chunks.
     * Plusieurs appels ne font rien de plus ; un Devoreur null est saute.
     */
    static Runnable cleanUp(GameTestHelper helper, BlockPos center, List<TestPlayer> players, StarDevourer... devourers) {
        return () -> {
            StarDevourer.onStrike = null;
            DevourerPull.onPull = null;
            DevourerMemories.onMemory = null;
            DevourerLastPhase.onWave = null;
            for (StarDevourer devourer : devourers) {
                if (devourer != null) {
                    devourer.onGesture(null);
                }
            }
            players.forEach(TestPlayer::leave);
            for (StarDevourer devourer : devourers) {
                if (devourer != null) {
                    devourer.discard();
                }
            }
            helper.getLevel().getEntitiesOfClass(DialHand.class, new AABB(center).inflate(WellLayout.RADIUS + 4)).forEach(Entity::discard);
            helper.getLevel().getEntitiesOfClass(VoidEater.class, new AABB(center).inflate(StarDevourer.ARENA_RANGE)).forEach(Entity::discard);
            clear(helper.getLevel(), center);
            forceChunks(helper.getLevel(), center, 2, false);
        };
    }

    /** Un joueur du combat, en survie, a 1 000 PV, debout sur la colonne {@code column} (dx, 0, dz) de l'axe du Puits. */
    static TestPlayer fighter(GameTestHelper helper, BlockPos center, String name, Vec3 column) {
        TestPlayer player = sturdy(fighterAt(helper, name, axis(center).add(column)));
        player.setOnGround(true);
        return player;
    }

    /** Un test qui ne finit pas avant {@code tick} echoue la, apres avoir tout retire : il ne laisse rien aux suivants en expirant. */
    static void deadline(GameTestHelper helper, Runnable cleanUp, long tick, Supplier<String> what) {
        helper.runAtTickTime(tick, () -> orCleanUp(cleanUp, () -> helper.fail(what.get())));
    }
}
