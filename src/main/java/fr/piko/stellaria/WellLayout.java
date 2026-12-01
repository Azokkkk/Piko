package fr.piko.stellaria;

import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Plan du Puits, l'arene du Devoreur d'etoiles : une plateforme ronde de pierre d'horizon de 18 blocs de rayon, dont les anneaux 0 a 3
 * (l'horizon) sont ronges, quatre pylones d'ancrage de 2 x 2 x 4 en moulinet a 6,5 blocs du centre, et l'autel du puits a 17 blocs au
 * sud. Toutes les positions se comptent depuis {@code center}, le bloc au milieu de la plateforme, au niveau de son dessus (Y 24 dans le
 * monde) : on se tient un bloc plus haut. Le Puits tient dans la boite de {@link WellPiece}.
 *
 * <p>Un anneau est la distance horizontale d'un bloc au bloc central, arrondie ({@link #ring}) : la zone se lit sur l'anneau, qu'il y ait
 * un bloc ou non. {@link #RADIUS} et {@link #MIN_SAFE} sont la source unique de ces deux mesures pour tout le combat.
 */
public final class WellLayout {
    public static final int RADIUS = 18;
    public static final int HORIZON_RADIUS = 3;
    public static final int PYLON_HEIGHT = 4;
    public static final int ALTAR_DISTANCE = 17;
    /** Le plus petit rayon sur ou le bord ronge s'arrete : le point de retour est dans cet anneau. */
    public static final int MIN_SAFE = 8;
    /** Le dessus est a Y, l'epaisseur de pierre d'horizon va jusqu'a Y - 1 (anneau 17), les briques jusqu'a Y - 2 (anneau 13) et Y - 3 (anneau 7). */
    private static final int SECOND_LAYER_RING = 17;
    private static final int BRICKS_RING = 13;
    private static final int LENS_RING = 7;
    private static final int PYLON_SIZE = 2;
    private static final int RETURN_X = 3;
    private static final int RETURN_Z = 7;
    /** Les coins bas des pylones, N, E, S, O, par rapport au bloc central (x, y, z) : un moulinet, un quart de tour d'un a l'autre. */
    private static final int[][] PYLONS = {{0, 1, -7}, {6, 1, 0}, {-1, 1, 6}, {-7, 1, -1}};

    private WellLayout() {}

    /**
     * Pose le Puits autour de {@code center}, seulement dans {@code box} (le troncon en cours de generation). Les blocs ne dependent
     * que de la position : le meme plan quel que soit le decoupage ({@code random} n'est pas utilise, il garde la forme de l'Abime).
     */
    public static void place(WorldGenLevel level, BlockPos center, BoundingBox box, RandomSource random) {
        Pen pen = new Pen(level, box);
        BlockState intact = PikoBlocks.HORIZON_STONE.get().defaultBlockState();
        BlockState eroded = intact.setValue(HorizonStoneBlock.ERODE, HorizonStoneBlock.ERODED);
        BlockState bricks = PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int ring = ring(dx, dz);
                if (ring > RADIUS) {
                    continue;
                }
                BlockState stone = ring <= HORIZON_RADIUS ? eroded : intact;
                int x = center.getX() + dx, z = center.getZ() + dz;
                pen.set(x, center.getY(), z, stone);
                if (ring <= SECOND_LAYER_RING) {
                    pen.set(x, center.getY() - 1, z, stone);
                }
                if (ring <= BRICKS_RING) {
                    pen.set(x, center.getY() - 2, z, bricks);
                }
                if (ring <= LENS_RING) {
                    pen.set(x, center.getY() - 3, z, bricks);
                }
            }
        }
        BlockState pylon = PikoBlocks.ANCHOR_PYLON.get().defaultBlockState();
        for (BlockPos corner : pylons(center)) {
            for (BlockPos block : pylonBlocks(corner)) {
                pen.set(block, pylon);
            }
        }
        pen.set(altar(center), PikoBlocks.WELL_ALTAR.get().defaultBlockState());
    }

    /** L'anneau du bloc ({@code dx}, {@code dz}) par rapport au bloc central : sa distance horizontale, arrondie. */
    public static int ring(int dx, int dz) {
        return (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz));
    }

    /** La distance horizontale de {@code pos} au milieu du bloc central (x + 0,5 ; z + 0,5). */
    public static double flat(BlockPos center, Vec3 pos) {
        return Math.hypot(pos.x - (center.getX() + 0.5), pos.z - (center.getZ() + 0.5));
    }

    /** Le coin bas (x et z les plus petits) de chaque pylone, dans l'ordre nord, est, sud, ouest. */
    public static List<BlockPos> pylons(BlockPos center) {
        List<BlockPos> corners = new ArrayList<>(PYLONS.length);
        for (int[] offset : PYLONS) {
            corners.add(center.offset(offset[0], offset[1], offset[2]));
        }
        return corners;
    }

    /** Les 16 blocs d'un pylone (2 x 4 x 2) dont {@code corner} est le coin bas. */
    public static List<BlockPos> pylonBlocks(BlockPos corner) {
        List<BlockPos> blocks = new ArrayList<>(PYLON_SIZE * PYLON_SIZE * PYLON_HEIGHT);
        for (int dy = 0; dy < PYLON_HEIGHT; dy++) {
            for (int dx = 0; dx < PYLON_SIZE; dx++) {
                for (int dz = 0; dz < PYLON_SIZE; dz++) {
                    blocks.add(corner.offset(dx, dy, dz));
                }
            }
        }
        return blocks;
    }

    /** La distance horizontale de {@code pos} a l'emprise 2 x 2 du pylone dont {@code corner} est le coin bas : 0 dedans. */
    public static double distanceToPylon(BlockPos corner, Vec3 pos) {
        double dx = Math.max(0, Math.max(corner.getX() - pos.x, pos.x - (corner.getX() + PYLON_SIZE)));
        double dz = Math.max(0, Math.max(corner.getZ() - pos.z, pos.z - (corner.getZ() + PYLON_SIZE)));
        return Math.hypot(dx, dz);
    }

    /** L'autel du puits : sur l'anneau 17, au sud, un bloc au-dessus de la plateforme. */
    public static BlockPos altar(BlockPos center) {
        return center.offset(0, 1, ALTAR_DISTANCE);
    }

    /** Le centre du Puits dont l'autel est en {@code altar}. */
    public static BlockPos centerFromAltar(BlockPos altar) {
        return altar.offset(0, -1, -ALTAR_DISTANCE);
    }

    /** Ou l'on ramene qui tombe du Puits : en (+3, +1, +7), anneau 8, a l'abri des pylones et loin de l'horizon. */
    public static BlockPos returnPoint(BlockPos center) {
        return center.offset(RETURN_X, 1, RETURN_Z);
    }

    /**
     * Regle l'etat des pierres d'horizon : les anneaux 0 a 3 et ceux au-dela de {@code safe} sont rongees, l'anneau {@code cracking}
     * (0 : aucun) craque, les autres sont intactes. Seules les pierres d'horizon changent, et seulement ou le niveau est charge.
     */
    public static void setRings(Level level, BlockPos center, int safe, int cracking) {
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int ring = ring(dx, dz);
                if (ring > RADIUS) {
                    continue;
                }
                int erode = ring <= HORIZON_RADIUS || ring > safe ? HorizonStoneBlock.ERODED
                        : ring == cracking ? HorizonStoneBlock.CRACKING : HorizonStoneBlock.INTACT;
                setErode(level, center.offset(dx, 0, dz), erode);
                if (ring <= SECOND_LAYER_RING) {
                    setErode(level, center.offset(dx, -1, dz), erode);
                }
            }
        }
    }

    private static void setErode(Level level, BlockPos pos, int erode) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(PikoBlocks.HORIZON_STONE.get()) && state.getValue(HorizonStoneBlock.ERODE) != erode) {
            level.setBlock(pos, state.setValue(HorizonStoneBlock.ERODE, erode), 2);
        }
    }

    /** Allume ({@code lit}) ou eteint le pylone {@code index} (0 nord, 1 est, 2 sud, 3 ouest) ; ce qui n'est pas un pylone reste tel quel. */
    public static void lightPylon(Level level, BlockPos center, int index, boolean lit) {
        for (BlockPos block : pylonBlocks(pylons(center).get(index))) {
            setLit(level, block, lit);
        }
    }

    /** Eteint les quatre pylones. */
    public static void unlightPylons(Level level, BlockPos center) {
        for (int index = 0; index < PYLONS.length; index++) {
            lightPylon(level, center, index, false);
        }
    }

    private static void setLit(Level level, BlockPos pos, boolean lit) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(PikoBlocks.ANCHOR_PYLON.get()) && state.getValue(AnchorPylonBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(AnchorPylonBlock.LIT, lit), 2);
        }
    }

    /** Pose de blocs limitee au troncon en cours de generation. */
    private record Pen(WorldGenLevel level, BoundingBox box) {
        void set(int x, int y, int z, BlockState state) {
            if (box.isInside(x, y, z)) {
                level.setBlock(new BlockPos(x, y, z), state, 2);
            }
        }

        void set(BlockPos pos, BlockState state) {
            set(pos.getX(), pos.getY(), pos.getZ(), state);
        }
    }
}
