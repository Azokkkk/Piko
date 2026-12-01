package fr.piko.stellaria;

import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Plan de l'Abime, l'arene du Leviathan : une plateforme ronde de 17 blocs au centre, avec l'autel du neant, quatre plateformes de
 * 9 blocs aux points cardinaux, reliees par des ponts de 2 blocs, et au-dessus un rocher renverse d'ou pendent des chaines ; le
 * vide partout ailleurs. Toutes les positions se comptent depuis {@code altar}, le bloc de l'autel (le sol des plateformes est
 * le bloc d'en dessous). L'Abime tient dans la boite de {@link AbyssPiece}.
 */
public final class AbyssLayout {
    public static final int PLATFORM_RADIUS = 8;
    public static final int SIDE_DISTANCE = 22;
    public static final int SIDE_RADIUS = 4;
    public static final int BRIDGE_WIDTH = 2;
    /** Hauteur, au-dessus de l'autel, du dessous plat du rocher renverse. */
    public static final int ROCK_HEIGHT = 25;
    /** Le retour d'arene est trois blocs au sud de l'autel, sur la plateforme centrale. */
    public static final int RETURN_OFFSET = 3;
    public static final int CHAIN_MIN = 4;
    public static final int CHAIN_MAX = 10;
    private static final int ROCK_RADIUS = 13;
    private static final int ROCK_THICKNESS = 8;
    /** Une colonne du dessous du rocher sur 12 porte une chaine. */
    private static final int CHAIN_ODDS = 12;
    /** Nord, est, sud, ouest : l'ordre des socles et des plateformes laterales. */
    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private AbyssLayout() {}

    /**
     * Pose l'Abime autour de {@code altar}, seulement dans {@code box} (le troncon en cours de generation). Les blocs ne dependent
     * que de la position, sauf les chaines, tirees au hasard : la meme graine donne le meme Abime, quel que soit le decoupage.
     */
    public static void place(WorldGenLevel level, BlockPos altar, BoundingBox box, RandomSource random) {
        Pen pen = new Pen(level, box);
        platform(pen, altar.below(), PLATFORM_RADIUS);
        for (BlockPos pedestal : pedestals(altar)) {
            platform(pen, pedestal.below(), SIDE_RADIUS);
        }
        bridges(pen, altar.below());
        pen.set(altar, PikoBlocks.VOID_ALTAR.get().defaultBlockState());
        for (BlockPos pedestal : pedestals(altar)) {
            pen.set(pedestal, PikoBlocks.ABYSS_PEDESTAL.get().defaultBlockState());
        }
        rock(pen, altar, random);
    }

    /** Les socles des cristaux, au centre des plateformes laterales : nord, est, sud, ouest. */
    public static List<BlockPos> pedestals(BlockPos altar) {
        return SIDES.stream().map(side -> altar.relative(side, SIDE_DISTANCE)).toList();
    }

    /** Le sol au centre de chaque plateforme (sous l'autel ou sous un socle) : la centrale d'abord, puis nord, est, sud, ouest. */
    public static List<BlockPos> platformCenters(BlockPos altar) {
        List<BlockPos> centers = new ArrayList<>();
        centers.add(altar.below());
        pedestals(altar).forEach(pedestal -> centers.add(pedestal.below()));
        return centers;
    }

    /** Ou l'on ramene qui tombe dans le vide : trois blocs au sud de l'autel. */
    public static BlockPos returnPoint(BlockPos altar) {
        return altar.south(RETURN_OFFSET);
    }

    /** Vrai si aucun bloc de la colonne n'est solide de {@code fromY} a {@code toY} (bornes comprises) : le ciel y est libre. */
    public static boolean openColumn(BlockColumn column, int fromY, int toY) {
        for (int y = fromY; y <= toY; y++) {
            if (column.getBlock(y).isSolid()) {
                return false;
            }
        }
        return true;
    }

    /** Un disque de blocs : sa surface en pierre polie bordee d'un anneau de briques de l'abime, un dessous de pierre plus petit. */
    private static void platform(Pen pen, BlockPos center, int radius) {
        BlockState top = PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState();
        BlockState rim = PikoBlocks.ABYSS_BRICKS.get().defaultBlockState();
        BlockState under = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        int lower = radius - Math.max(1, radius / 4);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (inDisc(dx, dz, radius)) {
                    pen.set(center.getX() + dx, center.getY(), center.getZ() + dz, inDisc(dx, dz, radius - 1) ? top : rim);
                }
                if (inDisc(dx, dz, lower)) {
                    pen.set(center.getX() + dx, center.getY() - 1, center.getZ() + dz, under);
                }
            }
        }
    }

    /** Un disque d'un peu plus que le cercle de rayon {@code radius} : 17 blocs de large pour 8, 9 pour 4, bords arrondis. */
    private static boolean inDisc(int dx, int dz, int radius) {
        return dx * dx + dz * dz <= radius * radius + radius;
    }

    /**
     * Les ponts au niveau du sol entre la plateforme centrale et chaque plateforme laterale : 2 blocs de large, qui couvrent l'axe
     * et le bloc d'a cote (de 0 a +1 sur l'autre axe), une rangee de briques de l'abime tous les 4 blocs.
     */
    private static void bridges(Pen pen, BlockPos floor) {
        BlockState deck = PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState();
        BlockState rung = PikoBlocks.ABYSS_BRICKS.get().defaultBlockState();
        for (Direction side : SIDES) {
            Direction across = side.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            for (int along = PLATFORM_RADIUS + 1; along < SIDE_DISTANCE - SIDE_RADIUS; along++) {
                for (int width = 0; width < BRIDGE_WIDTH; width++) {
                    pen.set(floor.relative(side, along).relative(across, width), along % 4 == 0 ? rung : deck);
                }
            }
        }
    }

    /**
     * Le rocher renverse : une petite ile tete en bas, plate dessous a {@link #ROCK_HEIGHT} au-dessus de l'autel et qui s'amincit en
     * montant ; le dessous est en briques astrales. Des chaines de 4 a 10 blocs pendent de son dessous.
     */
    private static void rock(Pen pen, BlockPos altar, RandomSource random) {
        BlockState stone = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        BlockState bricks = PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        int baseY = altar.getY() + ROCK_HEIGHT;
        for (int dx = -ROCK_RADIUS; dx <= ROCK_RADIUS; dx++) {
            for (int dz = -ROCK_RADIUS; dz <= ROCK_RADIUS; dz++) {
                int x = altar.getX() + dx, z = altar.getZ() + dz;
                // Le relief ne depend que de la position : le rocher se raccorde d'un troncon a l'autre
                double bump = Mth.sin(x * 0.45f) * 0.9 + Mth.cos(z * 0.4f) * 0.9;
                int thickness = (int) Math.min(ROCK_THICKNESS, Math.max(0, (ROCK_RADIUS - Math.sqrt(dx * dx + dz * dz)) * 0.65 + bump));
                for (int k = 0; k < thickness; k++) {
                    pen.set(x, baseY + k, z, k == 0 ? bricks : stone);
                }
                if (thickness > 0 && random.nextInt(CHAIN_ODDS) == 0) {
                    int length = CHAIN_MIN + random.nextInt(CHAIN_MAX - CHAIN_MIN + 1);
                    for (int k = 1; k <= length; k++) {
                        pen.set(x, baseY - k, z, chain);
                    }
                }
            }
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
