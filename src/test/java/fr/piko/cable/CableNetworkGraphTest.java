package fr.piko.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CableNetworkGraphTest {
    @Test
    void lineOfFiveCables() {
        Set<BlockPos> cables = new HashSet<>();
        for (int x = 0; x < 5; x++) {
            cables.add(new BlockPos(x, 0, 0));
        }
        assertEquals(5, CableNetworkGraph.connectedComponent(BlockPos.ZERO, cables::contains, 4096).size());
    }

    @Test
    void separateNetworksAreDisjoint() {
        Set<BlockPos> cables = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(5, 0, 0), new BlockPos(6, 0, 0));
        Set<BlockPos> first = CableNetworkGraph.connectedComponent(new BlockPos(0, 0, 0), cables::contains, 4096);
        Set<BlockPos> second = CableNetworkGraph.connectedComponent(new BlockPos(5, 0, 0), cables::contains, 4096);
        assertEquals(2, first.size());
        assertEquals(2, second.size());
        assertFalse(first.stream().anyMatch(second::contains));
    }

    @Test
    void loopHasNoDuplicates() {
        Set<BlockPos> cables = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(1, 0, 1), new BlockPos(0, 0, 1));
        assertEquals(4, CableNetworkGraph.connectedComponent(BlockPos.ZERO, cables::contains, 4096).size());
    }

    @Test
    void sizeIsCapped() {
        assertTrue(CableNetworkGraph.connectedComponent(BlockPos.ZERO, pos -> true, 100).size() <= 100);
    }
}
