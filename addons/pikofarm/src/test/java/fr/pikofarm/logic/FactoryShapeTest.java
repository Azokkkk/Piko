package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.pikofarm.logic.FactoryShape.Role;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class FactoryShapeTest {
    private static final BlockPos CENTER = new BlockPos(10, 64, -3);

    private static long count(List<BlockPos> positions, Role role) {
        return positions.stream().filter(pos -> FactoryShape.role(CENTER, pos) == role).count();
    }

    @Test
    void cubeHasCoresFacesAndInside() {
        List<BlockPos> all = FactoryShape.positions(CENTER);
        assertEquals(125, all.size(), "5 x 5 x 5");
        assertEquals(44, count(all, Role.CORE), "8 coins et 36 places d'arete");
        assertEquals(54, count(all, Role.FACE), "9 places par face");
        assertEquals(27, count(all, Role.INSIDE), "le dedans de 3 x 3 x 3");
        assertEquals(CENTER.offset(-2, -2, -2), all.get(0), "x, y puis z croissants");
    }

    @Test
    void rolesByPlace() {
        assertEquals(Role.FACE, FactoryShape.role(CENTER, CENTER.offset(0, 0, -2)), "centre de face");
        assertEquals(Role.FACE, FactoryShape.role(CENTER, CENTER.offset(1, -1, 2)), "bord de face");
        assertEquals(Role.CORE, FactoryShape.role(CENTER, CENTER.offset(2, 2, 0)), "arete");
        assertEquals(Role.CORE, FactoryShape.role(CENTER, CENTER.offset(-2, 2, -2)), "coin");
        assertEquals(Role.INSIDE, FactoryShape.role(CENTER, CENTER.offset(1, 1, 1)), "dedans");
        assertEquals(Role.OUTSIDE, FactoryShape.role(CENTER, CENTER.offset(3, 0, 0)), "dehors");
    }

    @Test
    void shellHasNinetyEightPlaces() {
        assertEquals(98, FactoryShape.shell(CENTER).size(), "44 coeurs et 54 faces");
    }
}
