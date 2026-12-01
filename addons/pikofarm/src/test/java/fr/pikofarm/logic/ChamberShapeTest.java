package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.pikofarm.logic.ChamberShape.Role;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ChamberShapeTest {
    private static final BlockPos CENTER = new BlockPos(10, 64, -5);

    @Test
    void shapeHasTwentyCoresSixFacesOneCenter() {
        List<BlockPos> all = ChamberShape.positions(CENTER);
        assertEquals(27, all.size());
        assertEquals(20, all.stream().filter(p -> ChamberShape.role(CENTER, p) == Role.CORE).count());
        assertEquals(6, all.stream().filter(p -> ChamberShape.role(CENTER, p) == Role.FACE).count());
        assertEquals(1, all.stream().filter(p -> ChamberShape.role(CENTER, p) == Role.CENTER).count());
        assertEquals(Role.CENTER, ChamberShape.role(CENTER, CENTER));
        assertEquals(Role.FACE, ChamberShape.role(CENTER, CENTER.north()));
        assertEquals(Role.CORE, ChamberShape.role(CENTER, CENTER.north().east()));
        assertEquals(Role.CORE, ChamberShape.role(CENTER, CENTER.north().east().above()));
    }

    @Test
    void positionsAreInAStableOrder() {
        List<BlockPos> all = ChamberShape.positions(CENTER);
        assertEquals(CENTER.offset(-1, -1, -1), all.get(0));
        assertEquals(CENTER.offset(-1, -1, 0), all.get(1));
        assertEquals(CENTER.offset(1, 1, 1), all.get(26));
    }

    @Test
    void outsideIsOutside() {
        assertEquals(Role.OUTSIDE, ChamberShape.role(CENTER, CENTER.north(2)));
        assertEquals(Role.OUTSIDE, ChamberShape.role(CENTER, CENTER.offset(2, 0, 2)));
    }
}
