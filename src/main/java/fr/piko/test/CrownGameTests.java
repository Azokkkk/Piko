package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.CrownPiece;
import fr.piko.stellaria.CrownPillarBlock;
import fr.piko.stellaria.CrownStructure;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.PikoBossCommand;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La Couronne celeste, l'arene de l'Etoile mourante : un anneau de pierre flottant, quatre piliers qui servent d'abri, un socle.
 * Le niveau de test n'a pas Stellaria : on pose la Couronne par sa fonction de pose, tres haut au-dessus du test. Chaque test qui
 * la pose a son propre {@code batch} et la retire avant de finir.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CrownGameTests {
    /** Les chunks a charger autour du centre : la Couronne tient dans 17 blocs de chaque cote, soit 2 chunks et une marge. */
    private static final int LOADED_RADIUS = 3;

    private static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Tout ce que la Couronne peut poser : retire apres le test, pour que les autres ne voient pas ses blocs. */
    private static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = CrownPiece.box(center);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Une colonne de bruit d'air, avec un bloc de pierre aux hauteurs {@code stoneAt}. */
    private static NoiseColumn column(int... stoneAt) {
        BlockState[] states = new BlockState[320];
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        for (int y : stoneAt) {
            states[y] = Blocks.STONE.defaultBlockState();
        }
        return new NoiseColumn(0, states);
    }

    /**
     * La Couronne posee : les quatre pieds de pilier (en {@code CROWN_PILLAR}, sur 8 de haut, intacts), le socle, un anneau de pierre
     * de 9 a 16 blocs du centre (de l'air a 8 et a 17) et de l'air au centre.
     */
    @GameTest(template = "empty", batch = "crown_layout", timeoutTicks = 100)
    public static void crownLayoutHasPillarsAndSocle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            CrownLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));

            List<BlockPos> pillars = CrownLayout.pillars(center);
            helper.assertTrue(pillars.equals(List.of(center.above().north(12), center.above().east(12), center.above().south(12), center.above().west(12))),
                    "les pieds sont au sol, au nord, a l'est, au sud et a l'ouest, a 12 blocs : " + pillars);
            for (BlockPos foot : pillars) {
                for (int dy = 0; dy < 8; dy++) {
                    BlockState state = level.getBlockState(foot.above(dy));
                    helper.assertTrue(state.is(PikoBlocks.CROWN_PILLAR.get()) && state.getValue(CrownPillarBlock.CRACKS) == 0,
                            "un pilier intact en " + foot.above(dy) + " : " + state);
                }
                helper.assertTrue(!level.getBlockState(foot.above(8)).is(PikoBlocks.CROWN_PILLAR.get()), "un pilier fait 8 de haut");
                helper.assertTrue(level.getBlockState(foot.east()).is(PikoBlocks.CROWN_PILLAR.get())
                        && level.getBlockState(foot.west().north()).is(PikoBlocks.CROWN_PILLAR.get()), "un pilier fait 3 de large");
            }
            BlockPos socle = CrownLayout.socle(center);
            helper.assertTrue(socle.equals(center.offset(0, 1, 15)), "le socle est en (0, +1, +15) : " + socle);
            helper.assertTrue(level.getBlockState(socle).is(PikoBlocks.CROWN_SOCLE.get()), "le socle est pose");
            helper.assertTrue(CrownLayout.returnPoint(center).equals(socle.east(3)), "le retour est trois blocs a l'est du socle");
            helper.assertTrue(CrownLayout.centerFromSocle(socle).equals(center), "on retrouve le centre depuis le socle");

            for (int[] spot : new int[][] {{9, 0}, {16, 0}, {-9, 0}, {-16, 0}, {0, 9}, {0, 16}, {0, -9}, {0, -16}}) {
                helper.assertTrue(level.getBlockState(center.offset(spot[0], 0, spot[1])).isSolid(), "de la pierre en " + spot[0] + ", " + spot[1]);
            }
            for (int[] spot : new int[][] {{8, 0}, {17, 0}, {-8, 0}, {-17, 0}, {0, 8}, {0, 17}, {0, -8}, {0, -17}, {0, 0}}) {
                helper.assertTrue(level.getBlockState(center.offset(spot[0], 0, spot[1])).isAir(), "de l'air en " + spot[0] + ", " + spot[1]);
            }
            helper.assertTrue(level.getBlockState(center.below(3)).isAir(), "l'anneau est mince : du vide dessous");
            helper.assertTrue(level.getBlockState(pillars.get(0)).getDestroySpeed(level, pillars.get(0)) == -1f, "un pilier est incassable");
            helper.assertTrue(level.getBlockState(socle).getDestroySpeed(level, socle) == -1f, "le socle est incassable");
            for (int i = 0; i < 4; i++) {
                helper.assertTrue(CrownLayout.pillarAt(center, pillars.get(i).above(3).east()) == i, "le pilier " + i + " se reconnait");
            }
            helper.assertTrue(CrownLayout.pillarAt(center, center) == -1 && CrownLayout.pillarAt(center, pillars.get(0).above(8)) == -1,
                    "ni le centre ni le dessus d'un pilier n'en font partie");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** La Couronne ne se pose que si le ciel est libre de Y 215 a Y 250 au centre et en 8 points a 16 blocs : un bloc plein dans cette plage la ferme. */
    @GameTest(template = "empty")
    public static void crownNeedsEmptyColumns(GameTestHelper helper) {
        BlockPos middle = new BlockPos(40, CrownStructure.RING_Y, -88);
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> column()).equals(Optional.of(middle)), "tout est libre : le centre est le milieu de la case");
        helper.assertTrue(CrownStructure.OPEN_FROM_Y == 215 && CrownStructure.OPEN_TO_Y == 250 && CrownStructure.RING_Y == 231, "les hauteurs de la Couronne");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -88 ? column(240) : column()).isEmpty(), "le centre bouche");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 56 && z == -88 ? column(240) : column()).isEmpty(),
                "une colonne pleine a 16 blocs a l'est ferme la Couronne");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -104 ? column(215) : column()).isEmpty(), "une colonne pleine a 16 blocs au nord, a Y 215");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 51 && z == -77 ? column(250) : column()).isEmpty(), "une colonne pleine en diagonale, a Y 250");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 56 && z == -88 ? column(214, 251) : column()).isPresent(),
                "un bloc juste sous et un juste au-dessus ne la ferment pas");
        helper.assertTrue(CrownStructure.pickCenter(40, -88, (x, z) -> x == 60 && z == -88 ? column(240) : column()).isPresent(), "une colonne a 20 blocs ne compte pas");
        helper.succeed();
    }

    /** Un mur de pierre n'abrite pas de l'etoile, un pilier si, sauf une fois fondu (CRACKS = 2). */
    @GameTest(template = "empty", batch = "crown_cover", timeoutTicks = 100)
    public static void wallDoesNotCoverButPillarDoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, 1);
        try {
            Vec3 from = Vec3.atCenterOf(center), to = Vec3.atCenterOf(center.east(6));
            helper.assertFalse(BossCover.sightBlocked(level, from, to), "rien entre les deux points");
            level.setBlock(center.east(3), Blocks.STONE.defaultBlockState(), 2);
            helper.assertFalse(BossCover.sightBlocked(level, from, to), "un mur de pierre ne couvre pas");
            helper.assertTrue(BossCover.coverOnSight(level, from, to).isEmpty(), "pas de couverture dans le mur");
            BlockState pillar = PikoBlocks.CROWN_PILLAR.get().defaultBlockState();
            level.setBlock(center.east(4), pillar, 2);
            helper.assertTrue(BossCover.covers(pillar), "un pilier intact couvre");
            helper.assertTrue(BossCover.sightBlocked(level, from, to), "un pilier couvre");
            helper.assertTrue(BossCover.coverOnSight(level, from, to).equals(Optional.of(center.east(4))), "le bloc qui couvre est le pilier");
            helper.assertTrue(BossCover.sightBlocked(level, to, from), "dans l'autre sens aussi");
            BlockState cracked = pillar.setValue(CrownPillarBlock.CRACKS, 1);
            level.setBlock(center.east(4), cracked, 2);
            helper.assertTrue(BossCover.covers(cracked) && BossCover.sightBlocked(level, from, to), "un pilier fele couvre encore");
            BlockState molten = pillar.setValue(CrownPillarBlock.CRACKS, 2);
            level.setBlock(center.east(4), molten, 2);
            helper.assertFalse(BossCover.covers(molten), "un pilier fondu ne couvre plus");
            helper.assertFalse(BossCover.sightBlocked(level, from, to), "un pilier fondu laisse passer");
            helper.assertTrue(molten.getLightEmission() == 12 && pillar.getLightEmission() == 0, "fondu, il eclaire a 12");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Un pilier se fele par ses 72 blocs d'un coup, et revient a zero. */
    @GameTest(template = "empty", batch = "crown_cracks", timeoutTicks = 100)
    public static void pillarCracksAndRestores(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            CrownLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
            CrownLayout.setCracks(level, center, 2, 2);
            helper.assertTrue(cracked(level, CrownLayout.pillars(center).get(2), 2) == 72, "les 72 blocs du pilier sud sont fondus : " + cracked(level, CrownLayout.pillars(center).get(2), 2));
            for (int other : new int[] {0, 1, 3}) {
                helper.assertTrue(cracked(level, CrownLayout.pillars(center).get(other), 0) == 72, "le pilier " + other + " est intact");
            }
            CrownLayout.setCracks(level, center, 0, 1);
            helper.assertTrue(cracked(level, CrownLayout.pillars(center).get(0), 1) == 72, "le pilier nord est fele");
            CrownLayout.restorePillars(level, center);
            for (BlockPos foot : CrownLayout.pillars(center)) {
                helper.assertTrue(cracked(level, foot, 0) == 72, "tous les piliers reviennent a 0 : " + foot);
            }
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Le nombre de blocs du pilier dont le pied est {@code foot} qui sont a l'etat de fissure {@code cracks}. */
    private static int cracked(ServerLevel level, BlockPos foot, int cracks) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, 7, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(PikoBlocks.CROWN_PILLAR.get()) && state.getValue(CrownPillarBlock.CRACKS) == cracks) {
                count++;
            }
        }
        return count;
    }

    /** La commande pose le socle sous les pieds (et la Couronne autour), dans Stellaria seulement. */
    @GameTest(template = "empty", batch = "crown_command", timeoutTicks = 100)
    public static void commandPlacesCrownUnderFeet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = center(helper).offset(0, 1, 15);
        BlockPos center = CrownLayout.centerFromSocle(feet.below());
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            helper.assertFalse(PikoBossCommand.placeCrown(level, feet, false), "hors de Stellaria, la commande refuse");
            helper.assertTrue(level.getBlockState(feet.below()).isAir() && level.getBlockState(center.east(9)).isAir(), "et ne pose rien");
            helper.assertTrue(PikoBossCommand.placeCrown(level, feet, true), "dans Stellaria, la commande pose la Couronne");
            helper.assertTrue(level.getBlockState(feet.below()).is(PikoBlocks.CROWN_SOCLE.get()), "le socle est sous les pieds");
            helper.assertTrue(level.getBlockState(center.east(9)).isSolid() && level.getBlockState(CrownLayout.pillars(center).get(0)).is(PikoBlocks.CROWN_PILLAR.get()),
                    "l'anneau et les piliers sont autour");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }
}
