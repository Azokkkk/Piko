package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.CrownPiece;
import fr.piko.stellaria.boss.star.DyingStar;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Aides communes aux tests de l'Etoile mourante : une Etoile neuve dans la boite du test, et la Couronne posee tres haut au-dessus. */
final class StarTestKit {
    private StarTestKit() {}

    /** Les chunks a charger autour du centre de la Couronne : elle tient dans 17 blocs de chaque cote, soit 2 chunks et une marge. */
    static final int LOADED_RADIUS = 3;

    /**
     * Ou naissent les Etoiles des tests : dans la boite de {@code empty7}, comme le Leviathan (le niveau doit suivre l'entite, donc son
     * chunk doit etre charge ; pas de {@code empty}, dont ce point est dehors).
     */
    static final BlockPos BOSS = new BlockPos(3, 2, 3);

    /** Une Etoile neuve a {@link #BOSS}, qui doit etre suivie par le niveau (sinon le test n'est pas isole). */
    static DyingStar star(GameTestHelper helper) {
        DyingStar star = helper.spawn(PikoEntities.DYING_STAR.get(), BOSS);
        helper.assertTrue(helper.getLevel().getEntity(star.getUUID()) == star,
                "le niveau suit l'Etoile, donc son chunk est charge ; pas le cas en " + star.blockPosition());
        return star;
    }

    /** Le centre de la Couronne des tests : tres haut au-dessus du test, la ou rien d'autre ne se pose. */
    static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Charge les chunks, repart d'une table rase et pose la Couronne entiere (anneau, piliers, socle). */
    static void build(ServerLevel level, BlockPos center) {
        loadChunksAround(level, center, LOADED_RADIUS);
        clear(level, center);
        CrownLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
    }

    /** Retire tout ce que la Couronne pose : le test suivant, qui peut tomber au meme endroit, repart d'une table rase. */
    static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = CrownPiece.box(center);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
