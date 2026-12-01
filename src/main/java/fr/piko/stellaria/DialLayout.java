package fr.piko.stellaria;

import fr.piko.registry.PikoBlocks;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Plan du Cadran, l'arene du Chronarque : un disque de pierre de 20 blocs de rayon (polie dessus, en briques dessous), cercle d'or, avec
 * douze marques d'heure sur le bord (l'heure 0 au nord, puis dans le sens des aiguilles d'une montre), des rayons de celestium entre
 * les secteurs, un anneau de celestium a 3 blocs, trois socles de sablier a 14 blocs du centre et le socle d'invocation a 19 blocs au
 * nord. Toutes les positions se comptent depuis {@code center}, le bloc au milieu du disque, au niveau du dessus : on se tient un bloc
 * plus haut. Le Cadran tient dans la boite de {@link DialPiece}.
 */
public final class DialLayout {
    public static final int RADIUS = 20;
    public static final int SOCKET_DISTANCE = 14;
    public static final int SOCLE_DISTANCE = 19;
    public static final int RETURN_OFFSET = 3;
    /** Le disque : dx^2 + dz^2 au plus 420 ; l'or au-dela de 361 (19^2). */
    private static final int DISK_SQUARED = 420;
    private static final int RIM_SQUARED = 361;
    private static final int HOURS = 12;
    private static final double SECTOR = Math.PI / 6;
    /** Les rayons de celestium vont de 4 a 18 blocs ; l'anneau est a 3. */
    private static final int RAY_FROM = 4;
    private static final int RAY_TO = 18;
    private static final double CELESTIUM_RING = 3.0;

    private DialLayout() {}

    /**
     * Pose le Cadran autour de {@code center}, seulement dans {@code box} (le troncon en cours de generation). Les blocs ne dependent
     * que de la position : le meme plan quel que soit le decoupage ({@code random} n'est pas utilise, il garde la forme de l'Abime).
     */
    public static void place(WorldGenLevel level, BlockPos center, BoundingBox box, RandomSource random) {
        Pen pen = new Pen(level, box);
        BlockState top = PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState();
        BlockState under = PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState celestium = PikoBlocks.CELESTIUM_BLOCK.get().defaultBlockState();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance <= DISK_SQUARED) {
                    pen.set(center.getX() + dx, center.getY(), center.getZ() + dz, distance > RIM_SQUARED ? gold : top);
                    pen.set(center.getX() + dx, center.getY() - 1, center.getZ() + dz, under);
                }
            }
        }
        // l'anneau de celestium a 3 blocs et le bloc du centre, sous l'axe
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(Math.hypot(dx, dz) - CELESTIUM_RING) < 0.5) {
                    pen.set(center.getX() + dx, center.getY(), center.getZ() + dz, celestium);
                }
            }
        }
        pen.set(center, celestium);
        // les rayons, au bord de chaque secteur : 15 degres + k x 30 degres
        for (int k = 0; k < HOURS; k++) {
            double angle = SECTOR / 2 + k * SECTOR;
            for (int t = RAY_FROM; t <= RAY_TO; t++) {
                pen.set(center.getX() + (int) Math.round(t * Math.sin(angle)), center.getY(), center.getZ() - (int) Math.round(t * Math.cos(angle)), celestium);
            }
        }
        BlockState unlit = PikoBlocks.HOUR_MARK.get().defaultBlockState();
        for (int hour = 0; hour < HOURS; hour++) {
            pen.set(hourMark(center, hour), unlit);
        }
        BlockState socket = PikoBlocks.HOURGLASS_SOCKET.get().defaultBlockState();
        for (BlockPos spot : sockets(center)) {
            pen.set(spot, socket);
        }
        pen.set(socle(center), PikoBlocks.DIAL_SOCLE.get().defaultBlockState());
    }

    /** La marque de l'heure {@code hour} (0 au nord, puis dans le sens des aiguilles d'une montre) : sur le bord, a 20 blocs, au niveau du disque. */
    public static BlockPos hourMark(BlockPos center, int hour) {
        double angle = Math.floorMod(hour, HOURS) * SECTOR;
        return center.offset((int) Math.round(RADIUS * Math.sin(angle)), 0, -(int) Math.round(RADIUS * Math.cos(angle)));
    }

    /** Les trois socles de sablier, a 14 blocs du centre, sur le disque, a 60, 180 et 300 degres : (12, +1, -7), (0, +1, 14) et (-12, +1, -7). */
    public static List<BlockPos> sockets(BlockPos center) {
        return List.of(60, 180, 300).stream().map(degrees -> {
            double angle = Math.toRadians(degrees);
            return center.offset((int) Math.round(SOCKET_DISTANCE * Math.sin(angle)), 1, -(int) Math.round(SOCKET_DISTANCE * Math.cos(angle)));
        }).toList();
    }

    /** Le socle de l'invocation : a 19 blocs au nord du centre, sur le disque. */
    public static BlockPos socle(BlockPos center) {
        return center.offset(0, 1, -SOCLE_DISTANCE);
    }

    /** Ou l'on ramene qui tombe du Cadran : trois blocs a l'est du socle. */
    public static BlockPos returnPoint(BlockPos center) {
        return socle(center).east(RETURN_OFFSET);
    }

    /** Le centre du Cadran dont le socle est en {@code socle}. */
    public static BlockPos centerFromSocle(BlockPos socle) {
        return socle.offset(0, -1, SOCLE_DISTANCE);
    }

    /** Allume ({@code lit}) ou eteint les marques des heures {@code hours} ; ce qui n'est pas une marque reste tel quel. */
    public static void light(Level level, BlockPos center, Collection<Integer> hours, boolean lit) {
        for (int hour : hours) {
            setLit(level, hourMark(center, hour), lit);
        }
    }

    /** Eteint les douze marques. */
    public static void unlightAll(Level level, BlockPos center) {
        for (int hour = 0; hour < HOURS; hour++) {
            setLit(level, hourMark(center, hour), false);
        }
    }

    private static void setLit(Level level, BlockPos pos, boolean lit) {
        BlockState state = level.getBlockState(pos);
        if (state.is(PikoBlocks.HOUR_MARK.get()) && state.getValue(HourMarkBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(HourMarkBlock.LIT, lit), 2);
        }
    }

    /**
     * L'angle de {@code pos} vu du centre, en radians de 0 a 2 pi : 0 au nord (-Z), puis dans le sens des aiguilles d'une montre (l'est est
     * a pi / 2). Le pole est le milieu du bloc central (x + 0,5 ; z + 0,5), autour duquel le disque, les marques et les rayons sont batis.
     */
    public static float angleOf(BlockPos center, Vec3 pos) {
        double angle = Math.atan2(pos.x - (center.getX() + 0.5), -(pos.z - (center.getZ() + 0.5)));
        if (angle < 0) {
            angle += 2 * Math.PI;
        }
        return (float) angle;
    }

    /** Le secteur de {@code pos} : l'heure la plus proche, de 0 a 11 ; le changement d'heure est a 15 degres. */
    public static int sector(BlockPos center, Vec3 pos) {
        return Math.floorMod(Math.round(angleOf(center, pos) / (float) SECTOR), HOURS);
    }

    /**
     * Le point a l'angle {@code angle} (radians, comme {@link #angleOf}) et a {@code radius} blocs du milieu du bloc central (x + 0,5 ;
     * z + 0,5), au niveau ou l'on se tient (un bloc au-dessus du disque).
     */
    public static Vec3 at(BlockPos center, float angle, double radius) {
        return new Vec3(center.getX() + 0.5 + radius * Math.sin(angle), center.getY() + 1, center.getZ() + 0.5 - radius * Math.cos(angle));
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
