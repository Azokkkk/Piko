package fr.piko.storage.craft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Parcours des pieces d'une grappe de calcul : un parcours en largeur sur les six faces, borne a {@link #MAX_BLOCKS} blocs (anti-lag).
 * La classe ne connait pas le monde : on lui donne la piece de chaque position et ce qui est charge, ce qui la rend testable seule.
 */
public final class ClusterScan {
    /** Une grappe a au plus 512 blocs ; le parcours s'arrete des qu'il en voit un de plus. */
    public static final int MAX_BLOCKS = 512;

    /**
     * Une grappe, ses positions dans l'ordre de decouverte.
     *
     * @param members      les pieces vues ; {@code MAX_BLOCKS + 1} au plus
     * @param cores        les coeurs, dans l'ordre de decouverte
     * @param monitors     les ecrans, dans l'ordre de decouverte
     * @param capacity     la somme des memoires vues
     * @param coprocessors le nombre de coprocesseurs vus
     * @param complete     faux si une position voisine n'etait pas chargee : la grappe peut etre plus grande que ce qu'on voit
     * @param tooBig       vrai si la grappe a plus de {@link #MAX_BLOCKS} blocs
     */
    public record Cluster(Set<BlockPos> members, List<BlockPos> cores, List<BlockPos> monitors, long capacity, int coprocessors,
                          boolean complete, boolean tooBig) {
        /** Pas de grappe : le depart n'est pas une piece. */
        public static final Cluster EMPTY = new Cluster(Set.of(), List.of(), List.of(), 0, 0, true, false);

        /** Une grappe qui travaille : exactement un coeur, et pas trop grande. */
        public boolean formed() {
            return cores.size() == 1 && !tooBig;
        }
    }

    private ClusterScan() {}

    /**
     * La grappe qui contient {@code start}.
     *
     * @param partAt la piece de cette position, ou {@code null} si ce n'en est pas une (appelee seulement pour une position chargee)
     * @param loaded vrai si la position est chargee : sinon elle est sautee et la grappe est incomplete
     */
    public static Cluster scan(BlockPos start, Function<BlockPos, ClusterPart> partAt, Predicate<BlockPos> loaded) {
        if (!loaded.test(start)) {
            return new Cluster(Set.of(), List.of(), List.of(), 0, 0, false, false);
        }
        ClusterPart first = partAt.apply(start);
        if (first == null) {
            return Cluster.EMPTY;
        }
        Tally tally = new Tally();
        tally.add(start.immutable(), first);
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        boolean complete = true;
        while (!queue.isEmpty() && !tally.tooBig()) {
            BlockPos pos = queue.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!loaded.test(next)) {
                    complete = false;
                    continue;
                }
                ClusterPart part = tally.members.contains(next) ? null : partAt.apply(next);
                if (part != null) {
                    tally.add(next, part);
                    queue.add(next);
                    if (tally.tooBig()) {
                        break;
                    }
                }
            }
        }
        return new Cluster(Collections.unmodifiableSet(tally.members), List.copyOf(tally.cores), List.copyOf(tally.monitors),
                tally.capacity, tally.coprocessors, complete, tally.tooBig());
    }

    /** Ce que le parcours a vu jusqu'ici. */
    private static final class Tally {
        final Set<BlockPos> members = new LinkedHashSet<>();
        final List<BlockPos> cores = new ArrayList<>();
        final List<BlockPos> monitors = new ArrayList<>();
        long capacity;
        int coprocessors;

        void add(BlockPos pos, ClusterPart part) {
            members.add(pos);
            capacity += part.capacity();
            coprocessors += part.coprocessors();
            if (part == ClusterPart.CORE) {
                cores.add(pos);
            } else if (part == ClusterPart.MONITOR) {
                monitors.add(pos);
            }
        }

        boolean tooBig() {
            return members.size() > MAX_BLOCKS;
        }
    }
}
