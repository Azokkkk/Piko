package fr.piko.cable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Parcours en largeur des cables connectes (sans acces au monde, donc testable). */
public final class CableNetworkGraph {
    private CableNetworkGraph() {}

    public static Set<BlockPos> connectedComponent(BlockPos start, Predicate<BlockPos> isCable, int maxSize) {
        Set<BlockPos> visited = new LinkedHashSet<>();
        if (!isCable.test(start)) {
            return visited;
        }
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        visited.add(start.immutable());
        while (!queue.isEmpty() && visited.size() < maxSize) {
            BlockPos current = queue.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                if (visited.size() < maxSize && !visited.contains(next) && isCable.test(next)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return visited;
    }
}
