package fr.piko.storage.craft;

import static fr.piko.storage.craft.ClusterPart.COPROCESSOR;
import static fr.piko.storage.craft.ClusterPart.CORE;
import static fr.piko.storage.craft.ClusterPart.MONITOR;
import static fr.piko.storage.craft.ClusterPart.STORAGE_16K;
import static fr.piko.storage.craft.ClusterPart.STORAGE_1K;
import static fr.piko.storage.craft.ClusterPart.STORAGE_4K;
import static fr.piko.storage.craft.ClusterPart.STORAGE_64K;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ClusterScanTest {
    /** Un monde = des positions et leur piece. */
    private static ClusterScan.Cluster scan(Map<BlockPos, ClusterPart> world, BlockPos start) {
        return ClusterScan.scan(start, world::get, pos -> true);
    }

    /** {@code parts[i]} en (i, 0, 0). */
    private static Map<BlockPos, ClusterPart> line(ClusterPart... parts) {
        Map<BlockPos, ClusterPart> world = new HashMap<>();
        for (int i = 0; i < parts.length; i++) {
            world.put(new BlockPos(i, 0, 0), parts[i]);
        }
        return world;
    }

    @Test
    void sumsCapacityAndCoprocessors() {
        var cluster = scan(line(CORE, STORAGE_1K, STORAGE_64K, COPROCESSOR, COPROCESSOR, MONITOR), BlockPos.ZERO);
        assertEquals(66_560L, cluster.capacity());
        assertEquals(2, cluster.coprocessors());
        assertTrue(cluster.formed());
        assertTrue(cluster.complete());
        assertEquals(List.of(BlockPos.ZERO), cluster.cores());
        assertEquals(List.of(new BlockPos(5, 0, 0)), cluster.monitors());
    }

    @Test
    void everyStorageTierHasItsCapacity() {
        var cluster = scan(line(CORE, STORAGE_1K, STORAGE_4K, STORAGE_16K, STORAGE_64K), BlockPos.ZERO);
        assertEquals(1_024L + 4_096 + 16_384 + 65_536, cluster.capacity());
        assertEquals(0, cluster.coprocessors());
    }

    @Test
    void twoCoresAreNotFormed() {
        var cluster = scan(line(CORE, STORAGE_1K, CORE), BlockPos.ZERO);
        assertFalse(cluster.formed());
        assertEquals(2, cluster.cores().size());
    }

    @Test
    void noCoreIsNotFormed() {
        assertFalse(scan(line(STORAGE_1K, COPROCESSOR), BlockPos.ZERO).formed());
    }

    @Test
    void stopsAfter512Blocks() {
        Map<BlockPos, ClusterPart> world = new HashMap<>();
        for (int i = 0; i < 599; i++) {
            world.put(new BlockPos(i, 0, 0), STORAGE_1K);
        }
        world.put(new BlockPos(599, 0, 0), CORE);
        var cluster = scan(world, BlockPos.ZERO);
        assertTrue(cluster.tooBig());
        assertEquals(ClusterScan.MAX_BLOCKS + 1, cluster.members().size());
        assertFalse(cluster.formed());
    }

    @Test
    void aTooBigClusterWithOneCoreIsNotFormed() {
        Map<BlockPos, ClusterPart> world = new HashMap<>();
        world.put(BlockPos.ZERO, CORE);
        for (int i = 1; i < 600; i++) {
            world.put(new BlockPos(i, 0, 0), STORAGE_1K);
        }
        var cluster = scan(world, BlockPos.ZERO);
        assertEquals(List.of(BlockPos.ZERO), cluster.cores());
        assertTrue(cluster.tooBig());
        assertFalse(cluster.formed());
    }

    @Test
    void exactly512IsFine() {
        ClusterPart[] parts = new ClusterPart[ClusterScan.MAX_BLOCKS];
        parts[0] = CORE;
        for (int i = 1; i < parts.length; i++) {
            parts[i] = STORAGE_1K;
        }
        var cluster = scan(line(parts), BlockPos.ZERO);
        assertFalse(cluster.tooBig());
        assertTrue(cluster.formed());
        assertEquals(511L * 1_024, cluster.capacity());
        assertEquals(ClusterScan.MAX_BLOCKS, cluster.members().size());
    }

    @Test
    void unloadedPositionMakesItIncomplete() {
        var cluster = ClusterScan.scan(BlockPos.ZERO, line(CORE, STORAGE_1K, STORAGE_1K, STORAGE_1K)::get, pos -> pos.getX() < 2);
        assertFalse(cluster.complete());
        assertEquals(2, cluster.members().size());
    }

    @Test
    void anUnloadedStartIsIncompleteAndEmpty() {
        var cluster = ClusterScan.scan(BlockPos.ZERO, line(CORE)::get, pos -> false);
        assertFalse(cluster.complete());
        assertTrue(cluster.members().isEmpty());
    }

    @Test
    void startOutsideAClusterIsEmpty() {
        var cluster = scan(line(CORE), new BlockPos(9, 9, 9));
        assertTrue(cluster.members().isEmpty());
        assertTrue(cluster.complete());
        assertFalse(cluster.formed());
    }

    @Test
    void emptyIsNotFormed() {
        assertFalse(ClusterScan.Cluster.EMPTY.formed());
        assertTrue(ClusterScan.Cluster.EMPTY.members().isEmpty());
    }

    @Test
    void blocksJoinByFacesInThreeDimensions() {
        Map<BlockPos, ClusterPart> world = new HashMap<>();
        world.put(BlockPos.ZERO, CORE);
        world.put(new BlockPos(0, 1, 0), STORAGE_1K);
        world.put(new BlockPos(0, 1, 1), STORAGE_4K);
        var cluster = scan(world, BlockPos.ZERO);
        assertEquals(3, cluster.members().size());
        assertEquals(1_024L + 4_096, cluster.capacity());
    }

    @Test
    void diagonalBlocksAreNotJoined() {
        Map<BlockPos, ClusterPart> world = new HashMap<>();
        world.put(BlockPos.ZERO, CORE);
        world.put(new BlockPos(1, 1, 0), STORAGE_1K);
        var cluster = scan(world, BlockPos.ZERO);
        assertEquals(1, cluster.members().size());
        assertEquals(0L, cluster.capacity());
    }

    @Test
    void membersFollowTheDiscoveryOrder() {
        // le depart d'abord, puis ses voisins de face (parcours en largeur) : (1,0,0), (0,0,0) puis (2,0,0) puis (3,0,0)
        var cluster = scan(line(CORE, STORAGE_1K, STORAGE_4K, STORAGE_16K), new BlockPos(1, 0, 0));
        assertEquals(List.of(new BlockPos(1, 0, 0), new BlockPos(0, 0, 0), new BlockPos(2, 0, 0), new BlockPos(3, 0, 0)),
                new ArrayList<>(cluster.members()));
    }

    @Test
    void theSameClusterFromAnyMember() {
        var world = line(STORAGE_1K, CORE, COPROCESSOR, MONITOR);
        var fromEnd = scan(world, new BlockPos(3, 0, 0));
        var fromStart = scan(world, BlockPos.ZERO);
        assertEquals(fromStart.members(), fromEnd.members());
        assertEquals(fromStart.capacity(), fromEnd.capacity());
        assertEquals(fromStart.cores(), fromEnd.cores());
        assertEquals(fromStart.monitors(), fromEnd.monitors());
    }
}
