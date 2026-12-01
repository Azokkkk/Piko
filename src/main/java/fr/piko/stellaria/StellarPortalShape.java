package fr.piko.stellaria;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Le cadre du portail stellaire : un anneau vertical de 5 x 5 blocs (16 avec le controleur, au milieu de la rangee
 * du bas) autour d'une ouverture de 3 x 3. L'anneau peut etre tourne dans les deux sens, on essaie les deux axes.
 */
public final class StellarPortalShape {
    /** Blocs de cadre (sans le controleur). */
    public static final int FRAME_BLOCKS = 15;

    private StellarPortalShape() {}

    /** Axe le long duquel l'anneau est complet, ou null. */
    @Nullable
    public static Direction.Axis find(Level level, BlockPos controller) {
        for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
            if (missing(level, controller, axis) == 0) {
                return axis;
            }
        }
        return null;
    }

    /** Blocs de cadre qui manquent a l'orientation la plus avancee (affiche dans l'ecran du controleur). */
    public static int missing(Level level, BlockPos controller) {
        return Math.min(missing(level, controller, Direction.Axis.X), missing(level, controller, Direction.Axis.Z));
    }

    public static int missing(Level level, BlockPos controller, Direction.Axis axis) {
        int missing = 0;
        for (BlockPos pos : frame(controller, axis)) {
            if (!level.getBlockState(pos).is(PikoBlocks.STELLAR_PORTAL_FRAME.get())) {
                missing++;
            }
        }
        return missing;
    }

    public static List<BlockPos> frame(BlockPos controller, Direction.Axis axis) {
        Direction right = right(axis);
        List<BlockPos> out = new ArrayList<>(FRAME_BLOCKS);
        for (int a = -2; a <= 2; a++) {
            for (int b = 0; b <= 4; b++) {
                boolean border = Math.abs(a) == 2 || b == 0 || b == 4;
                if (border && !(a == 0 && b == 0)) {
                    out.add(controller.relative(right, a).above(b));
                }
            }
        }
        return out;
    }

    public static List<BlockPos> interior(BlockPos controller, Direction.Axis axis) {
        Direction right = right(axis);
        List<BlockPos> out = new ArrayList<>(9);
        for (int a = -1; a <= 1; a++) {
            for (int b = 1; b <= 3; b++) {
                out.add(controller.relative(right, a).above(b));
            }
        }
        return out;
    }

    /** L'ouverture est vide (air, ou deja le portail). */
    public static boolean interiorFree(Level level, BlockPos controller, Direction.Axis axis) {
        for (BlockPos pos : interior(controller, axis)) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(PikoBlocks.STELLAR_PORTAL.get())) {
                return false;
            }
        }
        return true;
    }

    private static Direction right(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
    }

    /**
     * Construit la plateforme d'arrivee dans Stellaria : un dallage de 9 x 9 en briques astrales borde de pierre polie
     * et d'un rebord de murets, pose sur un cone de pierre d'ou pendent des vignes d'aurore, une lanterne coiffee d'un
     * cristal a chaque angle, et l'anneau du portail (controleur compris) face a {@code facing}.
     * Rend la position du controleur.
     */
    public static BlockPos buildArrival(Level level, BlockPos controller, Direction facing) {
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 1; dy <= 6; dy++) {
                    level.setBlock(controller.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                }
                boolean ring = Math.abs(dx) == 4 || Math.abs(dz) == 4;
                level.setBlock(controller.offset(dx, 0, dz), (ring ? PikoBlocks.POLISHED_ASTRAL_STONE : PikoBlocks.ASTRAL_BRICKS).get()
                        .defaultBlockState(), flags);
                // Le dessous en cone, pour que la plateforme ait l'air d'une petite ile
                for (int dy = 1; dy <= 3; dy++) {
                    int r = 4 - dy;
                    if (Math.abs(dx) <= r && Math.abs(dz) <= r && level.getBlockState(controller.offset(dx, -dy, dz)).isAir()) {
                        level.setBlock(controller.offset(dx, -dy, dz), PikoBlocks.ASTRAL_STONE.get().defaultBlockState(), flags);
                    }
                }
            }
        }
        // Rebord de murets ouvert au milieu de chaque cote, lanterne et cristal a chaque angle, vignes sous le cone
        java.util.List<BlockPos> rim = new java.util.ArrayList<>();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean ring = Math.abs(dx) == 4 || Math.abs(dz) == 4;
                boolean corner = Math.abs(dx) == 4 && Math.abs(dz) == 4;
                boolean gap = (Math.abs(dz) == 4 && Math.abs(dx) <= 1) || (Math.abs(dx) == 4 && Math.abs(dz) <= 1);
                if (ring && !corner && !gap) {
                    BlockPos pos = controller.offset(dx, 1, dz);
                    level.setBlock(pos, PikoBlocks.ASTRAL_BRICK_WALL.get().defaultBlockState(), flags);
                    rim.add(pos);
                }
            }
        }
        for (int dx : new int[] {-4, 4}) {
            for (int dz : new int[] {-4, 4}) {
                level.setBlock(controller.offset(dx, 1, dz), PikoBlocks.STELLAR_LANTERN.get().defaultBlockState(), flags);
                level.setBlock(controller.offset(dx, 2, dz), PikoBlocks.SKY_CRYSTAL.get().defaultBlockState()
                        .setValue(AmethystClusterBlock.FACING, Direction.UP), flags);
            }
        }
        for (BlockPos pos : rim) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), flags);
        }
        for (int[] v : new int[][] {{-1, -2, 3}, {2, 1, 4}, {0, 2, 2}, {-2, 0, 5}}) {
            // juste sous le cone (il s'evase : 3 blocs de profondeur au centre, 1 sur les bords)
            BlockPos top = controller.offset(v[0], -(4 - Math.max(Math.abs(v[0]), Math.abs(v[1]))) - 1, v[1]);
            for (int k = 0; k < v[2] && level.getBlockState(top.below(k)).isAir(); k++) {
                boolean tip = k == v[2] - 1 || !level.getBlockState(top.below(k + 1)).isAir();
                level.setBlock(top.below(k), PikoBlocks.AURORA_VINES.get().defaultBlockState().setValue(AuroraVinesBlock.TIP, tip), flags);
            }
        }
        Direction.Axis axis = facing.getClockWise().getAxis();
        for (BlockPos pos : frame(controller, axis)) {
            level.setBlock(pos, PikoBlocks.STELLAR_PORTAL_FRAME.get().defaultBlockState(), flags);
        }
        level.setBlock(controller, PikoBlocks.STELLAR_PORTAL_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, facing),
                Block.UPDATE_ALL);
        return controller;
    }
}
