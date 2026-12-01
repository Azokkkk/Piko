package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.DialPiece;
import fr.piko.stellaria.boss.chronarch.Chronarch;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Aides communes aux tests du Chronarque : un Chronarque neuf dans la boite du test, et le Cadran pose tres haut au-dessus. */
final class ChronarchTestKit {
    private ChronarchTestKit() {}

    /** Les chunks a charger autour du centre du Cadran : il tient dans 21 blocs de chaque cote, soit 2 chunks et une marge. */
    static final int LOADED_RADIUS = 3;

    /**
     * Ou naissent les Chronarques des tests sans Cadran : dans la boite de {@code empty7}, comme l'Etoile (le niveau doit suivre l'entite,
     * donc son chunk doit etre charge).
     */
    static final BlockPos BOSS = new BlockPos(3, 2, 3);

    /** Un Chronarque neuf a {@link #BOSS}, qui doit etre suivi par le niveau (sinon le test n'est pas isole). */
    static Chronarch chronarch(GameTestHelper helper) {
        Chronarch chronarch = helper.spawn(PikoEntities.CHRONARCH.get(), BOSS);
        helper.assertTrue(helper.getLevel().getEntity(chronarch.getUUID()) == chronarch,
                "le niveau suit le Chronarque, donc son chunk est charge ; pas le cas en " + chronarch.blockPosition());
        return chronarch;
    }

    /** Le centre du Cadran des tests (le bloc au milieu du dessus du disque) : tres haut au-dessus du test, la ou rien d'autre ne se pose. */
    static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Le milieu du bloc central, au niveau ou l'on se tient (un bloc au-dessus du disque) : l'axe du Cadran. */
    static Vec3 axis(BlockPos center) {
        return new Vec3(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
    }

    /** La distance a l'horizontale entre deux points. */
    static double flat(Vec3 a, Vec3 b) {
        return Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
    }

    /** Charge les chunks, repart d'une table rase et pose le Cadran entier (disque, marques, socles de sablier, socle du cadran). */
    static void build(ServerLevel level, BlockPos center) {
        loadChunksAround(level, center, LOADED_RADIUS);
        clear(level, center);
        DialLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
    }

    /** Retire tout ce que le Cadran pose : le test suivant, qui peut tomber au meme endroit, repart d'une table rase. */
    static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = DialPiece.box(center);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
