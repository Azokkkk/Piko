package fr.pikofarm.logic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * La forme de l'usine universelle, un cube de 5 x 5 x 5 autour de son centre : les 8 coins et les 36 places d'arete (deux
 * coordonnees au bord) sont des coeurs, les 54 places de face (une seule au bord) des boitiers, des vitres et le controleur, et le dedans
 * de 3 x 3 x 3 reste vide.
 */
public final class FactoryShape {
    public static final int RADIUS = 2;

    /** Ce qu'une place du cube doit porter. */
    public enum Role {
        CORE, FACE, INSIDE, OUTSIDE
    }

    private FactoryShape() {}

    /** La place de {@code pos} dans le cube de centre {@code center}. */
    public static Role role(BlockPos center, BlockPos pos) {
        int dx = Math.abs(pos.getX() - center.getX());
        int dy = Math.abs(pos.getY() - center.getY());
        int dz = Math.abs(pos.getZ() - center.getZ());
        if (dx > RADIUS || dy > RADIUS || dz > RADIUS) {
            return Role.OUTSIDE;
        }
        int onEdge = (dx == RADIUS ? 1 : 0) + (dy == RADIUS ? 1 : 0) + (dz == RADIUS ? 1 : 0);
        return switch (onEdge) {
            case 0 -> Role.INSIDE;
            case 1 -> Role.FACE;
            default -> Role.CORE;
        };
    }

    /** Les 125 places du cube, x puis y puis z croissants : l'ordre ou l'on cherche le premier defaut. */
    public static List<BlockPos> positions(BlockPos center) {
        List<BlockPos> all = new ArrayList<>(125);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int y = -RADIUS; y <= RADIUS; y++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    all.add(center.offset(x, y, z));
                }
            }
        }
        return List.copyOf(all);
    }

    /** Les 98 places de la coque (coeurs et faces, controleur compris), sans le dedans. */
    public static List<BlockPos> shell(BlockPos center) {
        return positions(center).stream().filter(pos -> role(center, pos) != Role.INSIDE).toList();
    }
}
