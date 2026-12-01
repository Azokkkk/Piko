package fr.pikofarm.logic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * La forme de la chambre de fusion, un cube de 3 x 3 x 3 autour de son centre : les 8 coins et les 12 aretes sont des coeurs,
 * les 6 centres de face le controleur et les vitres, et le centre reste vide.
 */
public final class ChamberShape {
    /** Ce qu'une place du cube doit porter. */
    public enum Role {
        CORE, FACE, CENTER, OUTSIDE
    }

    private ChamberShape() {}

    /** La place de {@code pos} dans le cube de centre {@code center}. */
    public static Role role(BlockPos center, BlockPos pos) {
        int dx = Math.abs(pos.getX() - center.getX());
        int dy = Math.abs(pos.getY() - center.getY());
        int dz = Math.abs(pos.getZ() - center.getZ());
        if (dx > 1 || dy > 1 || dz > 1) {
            return Role.OUTSIDE;
        }
        return switch (dx + dy + dz) {
            case 0 -> Role.CENTER;
            case 1 -> Role.FACE;
            default -> Role.CORE;
        };
    }

    /** Les 27 places du cube, x puis y puis z croissants : l'ordre ou l'on cherche le premier defaut. */
    public static List<BlockPos> positions(BlockPos center) {
        List<BlockPos> all = new ArrayList<>(27);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    all.add(center.offset(x, y, z));
                }
            }
        }
        return List.copyOf(all);
    }
}
