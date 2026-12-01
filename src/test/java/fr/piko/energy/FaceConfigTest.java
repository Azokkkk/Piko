package fr.piko.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class FaceConfigTest {
    @Test
    void relativeSidesCoverEveryFaceForEveryFacing() {
        for (Direction facing : Direction.values()) {
            Set<Direction> seen = EnumSet.noneOf(Direction.class);
            for (RelativeSide side : RelativeSide.values()) {
                Direction world = side.direction(facing);
                seen.add(world);
                assertEquals(side, RelativeSide.of(facing, world), facing + " " + side);
            }
            assertEquals(6, seen.size(), "six faces differentes pour " + facing);
        }
    }

    @Test
    void leftIsTheLeftOfWhoLooksAtTheFront() {
        // l'avant regarde le nord : le joueur est au nord et regarde le sud, sa gauche est a l'est
        assertEquals(Direction.EAST, RelativeSide.LEFT.direction(Direction.NORTH));
        assertEquals(Direction.WEST, RelativeSide.RIGHT.direction(Direction.NORTH));
        assertEquals(Direction.UP, RelativeSide.TOP.direction(Direction.EAST));
    }

    @Test
    void defaultOutputsOnlyThroughTheFront() {
        for (Direction facing : Direction.values()) {
            assertEquals(List.of(facing), FaceConfig.DEFAULT.givingSides(facing));
            assertEquals(FaceMode.INPUT, FaceConfig.DEFAULT.mode(facing, facing.getOpposite()));
        }
    }

    @Test
    void packRoundTripsEveryMode() {
        FaceConfig config = FaceConfig.DEFAULT;
        RelativeSide[] sides = RelativeSide.values();
        for (int i = 0; i < sides.length; i++) {
            config = config.with(sides[i], FaceMode.values()[i % FaceMode.values().length]);
        }
        assertEquals(config, FaceConfig.unpack(config.pack()));
        assertEquals(FaceConfig.DEFAULT, FaceConfig.of(List.of(FaceMode.OFF)), "une liste trop courte redonne le reglage par defaut");
    }

    @Test
    void modesCycleBothWays() {
        for (FaceMode mode : FaceMode.values()) {
            assertEquals(mode, mode.next().previous());
        }
        assertEquals(FaceMode.INPUT, FaceMode.OFF.next());
        assertTrue(FaceMode.BOTH.receives() && FaceMode.BOTH.gives());
        assertFalse(FaceMode.OFF.receives() || FaceMode.OFF.gives());
    }

    @Test
    void ruleFollowsTheBlockWhenItTurns() {
        FaceConfig config = FaceConfig.DEFAULT.with(RelativeSide.LEFT, FaceMode.OUTPUT);
        assertEquals(FaceMode.OUTPUT, config.mode(Direction.NORTH, Direction.EAST));
        assertEquals(FaceMode.OUTPUT, config.mode(Direction.SOUTH, Direction.WEST), "tournee vers le sud, sa gauche est a l'ouest");
    }
}
