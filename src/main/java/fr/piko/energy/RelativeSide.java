package fr.piko.energy;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * Une face d'un bloc oriente, vue depuis son avant : elle tourne avec le bloc. Gauche et droite sont celles du joueur qui regarde l'avant.
 * Repris de {@code mekanism.api.RelativeSide} (Mekanism 10.7, licence MIT, (c) Aidan C. Brady) : un bloc tourne vers le haut ou le bas se
 * lit comme s'il regardait le nord, tourne autour de l'axe est-ouest.
 */
public enum RelativeSide implements StringRepresentable {
    FRONT, LEFT, RIGHT, BACK, TOP, BOTTOM;

    public static final Codec<RelativeSide> CODEC = StringRepresentable.fromEnum(RelativeSide::values);

    /** La face du monde que represente cette face, pour un bloc dont l'avant regarde {@code facing}. */
    public Direction direction(Direction facing) {
        boolean vertical = facing == Direction.DOWN || facing == Direction.UP;
        return switch (this) {
            case FRONT -> facing;
            case BACK -> facing.getOpposite();
            case LEFT -> vertical ? Direction.EAST : facing.getClockWise();
            case RIGHT -> vertical ? Direction.WEST : facing.getCounterClockWise();
            case TOP -> switch (facing) {
                case DOWN -> Direction.NORTH;
                case UP -> Direction.SOUTH;
                default -> Direction.UP;
            };
            case BOTTOM -> switch (facing) {
                case DOWN -> Direction.SOUTH;
                case UP -> Direction.NORTH;
                default -> Direction.DOWN;
            };
        };
    }

    /** La face relative de la face du monde {@code side}, pour un bloc dont l'avant regarde {@code facing}. */
    public static RelativeSide of(Direction facing, Direction side) {
        for (RelativeSide relative : values()) {
            if (relative.direction(facing) == side) {
                return relative;
            }
        }
        return FRONT; // jamais : les six faces relatives couvrent les six faces du monde
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
