package fr.piko.stellaria;

import fr.piko.registry.PikoBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Plan de la Couronne celeste, l'arene de l'Etoile mourante : un anneau de pierre flottant dans le ciel de Stellaria (de 9 a 16 blocs du
 * centre, sur deux couches), quatre piliers de 3 x 3 x 8 a 12 blocs du centre sur les quatre axes (des abris contre l'etoile), et le
 * socle ou l'on invoque, a 15 blocs au sud. Toutes les positions se comptent depuis {@code center}, le bloc au milieu de l'anneau, au
 * niveau du dessus de l'anneau : on se tient un bloc plus haut. La Couronne tient dans la boite de {@link CrownPiece}.
 */
public final class CrownLayout {
    public static final int RING_INNER = 9;
    public static final int RING_OUTER = 16;
    /** Distance du centre au milieu de chaque pilier, sur les quatre axes. */
    public static final int PILLAR_DISTANCE = 12;
    public static final int PILLAR_HEIGHT = 8;
    /** Le socle est a 15 blocs au sud du centre, un bloc au-dessus de l'anneau. */
    public static final int SOCLE_DISTANCE = 15;
    public static final int RETURN_OFFSET = 3;
    /** Nord, est, sud, ouest : l'ordre des piliers. */
    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private CrownLayout() {}

    /**
     * Pose la Couronne autour de {@code center}, seulement dans {@code box} (le troncon en cours de generation). Les blocs ne dependent
     * que de la position : le meme plan quel que soit le decoupage ({@code random} n'est pas utilise, il garde la forme de l'Abime).
     */
    public static void place(WorldGenLevel level, BlockPos center, BoundingBox box, RandomSource random) {
        Pen pen = new Pen(level, box);
        BlockState top = PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState();
        BlockState under = PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        for (int dx = -RING_OUTER; dx <= RING_OUTER; dx++) {
            for (int dz = -RING_OUTER; dz <= RING_OUTER; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance >= RING_INNER * RING_INNER && distance <= RING_OUTER * RING_OUTER) {
                    pen.set(center.getX() + dx, center.getY(), center.getZ() + dz, top);
                    pen.set(center.getX() + dx, center.getY() - 1, center.getZ() + dz, under);
                }
            }
        }
        BlockState pillar = PikoBlocks.CROWN_PILLAR.get().defaultBlockState();
        for (BlockPos foot : pillars(center)) {
            for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, PILLAR_HEIGHT - 1, 1))) {
                pen.set(pos, pillar);
            }
        }
        pen.set(socle(center), PikoBlocks.CROWN_SOCLE.get().defaultBlockState());
    }

    /** Le pied (au sol, au milieu) de chaque pilier : nord, est, sud, ouest, a 12 blocs du centre. Le pilier monte de 8 blocs, sur 3 de large. */
    public static List<BlockPos> pillars(BlockPos center) {
        return SIDES.stream().map(side -> center.above().relative(side, PILLAR_DISTANCE)).toList();
    }

    /** Le socle de l'invocation : a 15 blocs au sud du centre, sur l'anneau. */
    public static BlockPos socle(BlockPos center) {
        return center.offset(0, 1, SOCLE_DISTANCE);
    }

    /** Ou l'on ramene qui tombe de la Couronne : trois blocs a l'est du socle. */
    public static BlockPos returnPoint(BlockPos center) {
        return socle(center).east(RETURN_OFFSET);
    }

    /** Le centre de la Couronne dont le socle est en {@code socle}. */
    public static BlockPos centerFromSocle(BlockPos socle) {
        return socle.offset(0, -1, -SOCLE_DISTANCE);
    }

    /** Le numero du pilier (0 nord, 1 est, 2 sud, 3 ouest) dont {@code pos} est un bloc, ou -1. */
    public static int pillarAt(BlockPos center, BlockPos pos) {
        List<BlockPos> feet = pillars(center);
        for (int i = 0; i < feet.size(); i++) {
            BlockPos foot = feet.get(i);
            int height = pos.getY() - foot.getY();
            if (Math.abs(pos.getX() - foot.getX()) <= 1 && Math.abs(pos.getZ() - foot.getZ()) <= 1 && height >= 0 && height < PILLAR_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    /** Met les 72 blocs du pilier {@code pillar} (de 0 a 3) a l'etat de fissure {@code cracks} (de 0 a 2) ; ce qui n'est pas un bloc de pilier reste tel quel. */
    public static void setCracks(Level level, BlockPos center, int pillar, int cracks) {
        BlockPos foot = pillars(center).get(pillar);
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, PILLAR_HEIGHT - 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(PikoBlocks.CROWN_PILLAR.get()) && state.getValue(CrownPillarBlock.CRACKS) != cracks) {
                level.setBlock(pos.immutable(), state.setValue(CrownPillarBlock.CRACKS, cracks), 2);
            }
        }
    }

    /** Les quatre piliers reviennent a l'etat intact. */
    public static void restorePillars(Level level, BlockPos center) {
        for (int pillar = 0; pillar < SIDES.size(); pillar++) {
            setCracks(level, center, pillar, 0);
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
