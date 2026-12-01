package fr.pikofarm.machine;

import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * La prise d'une machine a modules : la face ou sa baie reliee la touche, ou aucune. Une machine n'a qu'une baie, donc une seule
 * prise ; une propriete a sept valeurs remplace les six booleens (64 combinaisons).
 */
public enum MachinePort implements StringRepresentable {
    NONE("none", null),
    DOWN("down", Direction.DOWN),
    UP("up", Direction.UP),
    NORTH("north", Direction.NORTH),
    SOUTH("south", Direction.SOUTH),
    WEST("west", Direction.WEST),
    EAST("east", Direction.EAST);

    private final String name;
    @Nullable
    private final Direction direction;

    MachinePort(String name, @Nullable Direction direction) {
        this.name = name;
        this.direction = direction;
    }

    public Optional<Direction> direction() {
        return Optional.ofNullable(direction);
    }

    public static MachinePort of(Direction direction) {
        for (MachinePort port : values()) {
            if (port.direction == direction) {
                return port;
            }
        }
        return NONE;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
