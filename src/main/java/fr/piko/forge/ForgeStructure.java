package fr.piko.forge;

import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Forme de la Forge Stellaire : interieur vide de 3x3 et 1 a 4 etages, derriere le controleur.
 * Murs = pourtour 5x5 de chaque etage sans les coins (briques refractaires, verre de forge, drains, le controleur) ;
 * sol = 3x3 sous l'interieur (briques refractaires et au moins un chauffage : un chauffage a induction ou un bloc chauffant d'addon).
 */
public final class ForgeStructure {
    public static final int MAX_HEIGHT = 4;
    public static final int CAPACITY_PER_LAYER = 4_000;

    /** Forge formee : coin bas de l'interieur, nombre d'etages, chauffages et drains. */
    public record Formed(BlockPos interiorMin, int height, List<BlockPos> heaters, List<BlockPos> drains) {
        public int capacity() {
            return height * CAPACITY_PER_LAYER;
        }
    }

    private ForgeStructure() {}

    @Nullable
    public static Formed detect(Level level, BlockPos controller, Direction facing) {
        BlockPos center = controller.relative(facing.getOpposite(), 2);
        if (!wallLayer(level, center, controller, null)) {
            return null;
        }
        int bottom = center.getY();
        while (center.getY() - bottom < MAX_HEIGHT && wallLayer(level, center.atY(bottom - 1), controller, null)) {
            bottom--;
        }
        int top = center.getY();
        while (top - bottom + 1 < MAX_HEIGHT && wallLayer(level, center.atY(top + 1), controller, null)) {
            top++;
        }
        List<BlockPos> heaters = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos floor = center.atY(bottom - 1).offset(dx, 0, dz);
                BlockState state = level.getBlockState(floor);
                // un chauffage : tout bloc qui a une source de chaleur de bloc (piko:forge_heat_source)
                if (fr.piko.api.forge.ForgeHeatSource.ofBlock(state).isPresent()) {
                    heaters.add(floor.immutable());
                } else if (!state.is(PikoBlocks.FORGE_BRICKS.get())) {
                    return null;
                }
            }
        }
        if (heaters.isEmpty()) {
            return null;
        }
        List<BlockPos> drains = new ArrayList<>();
        for (int y = bottom; y <= top; y++) {
            wallLayer(level, center.atY(y), controller, drains);
        }
        return new Formed(center.atY(bottom).offset(-1, 0, -1), top - bottom + 1, List.copyOf(heaters), List.copyOf(drains));
    }

    /** Un etage valide : interieur vide, pourtour sans les coins en blocs de forge (le seul controleur admis est le notre). */
    private static boolean wallLayer(Level level, BlockPos center, BlockPos controller, @Nullable List<BlockPos> drains) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.getBlockState(center.offset(dx, 0, dz)).isAir()) {
                    return false;
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2 || Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = level.getBlockState(pos);
                if (state.is(PikoBlocks.FORGE_DRAIN.get())) {
                    if (drains != null) {
                        drains.add(pos.immutable());
                    }
                } else if (state.is(PikoBlocks.FORGE_CONTROLLER.get())) {
                    if (!pos.equals(controller)) {
                        return false;
                    }
                } else if (!state.is(PikoBlocks.FORGE_BRICKS.get()) && !state.is(PikoBlocks.FORGE_GLASS.get())) {
                    return false;
                }
            }
        }
        return true;
    }
}
