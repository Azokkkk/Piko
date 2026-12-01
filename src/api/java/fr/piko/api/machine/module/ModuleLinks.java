package fr.piko.api.machine.module;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La liaison des modules a une machine. Les regles :
 * <ul>
 *   <li>un module se pose sur n'importe quelle face de la machine ou d'une rallonge reliee ;</li>
 *   <li>les rallonges sont prises en largeur d'abord, faces dans l'ordre de {@link Direction#values()}, jusqu'a la qualite ;</li>
 *   <li>une machine relie au plus {@code qualite + rallonges reliees} modules, et chaque type au plus {@link MachineModule#maxPerHost()} ;</li>
 *   <li>un module ne porte pas la liaison plus loin, une rallonge si ;</li>
 *   <li>un module fixe a une machine (ou a une rallonge qui y mene, {@link MachineModuleBlock#support}) ne se relie qu'a elle ;</li>
 *   <li>sinon, une position que deux machines atteignent ne se relie a aucune (la regle ne depend pas de l'ordre de pose) ;</li>
 *   <li>une recherche s'arrete apres {@link #SEARCH_LIMIT} positions.</li>
 * </ul>
 */
public final class ModuleLinks {
    /** Le plus de positions qu'une recherche visite. */
    public static final int SEARCH_LIMIT = 64;

    /** Les rallonges et les modules relies a une machine, dans l'ordre de la recherche, et le compte par type. */
    public record Links(List<BlockPos> extenders, List<BlockPos> modules, Map<ResourceKey<MachineModule>, Integer> counts) {
        public static final Links NONE = new Links(List.of(), List.of(), Map.of());

        public Links {
            extenders = List.copyOf(extenders);
            modules = List.copyOf(modules);
            counts = Map.copyOf(counts);
        }

        /** Le nombre de modules relies de ce type (rallonges comprises). */
        public int count(ResourceKey<MachineModule> type) {
            return counts.getOrDefault(type, 0);
        }

        /** Toutes les positions reliees : rallonges, puis modules. */
        public List<BlockPos> all() {
            List<BlockPos> all = new ArrayList<>(extenders);
            all.addAll(modules);
            return all;
        }
    }

    private ModuleLinks() {}

    /** Les modules qu'atteint la machine en {@code host}, selon les regles ; {@link Links#NONE} s'il n'y a pas de machine. */
    public static Links scan(ModuleView view, BlockPos host) {
        if (!(view.at(host) instanceof ModuleView.Host machine)) {
            return Links.NONE;
        }
        int quality = machine.quality();
        List<BlockPos> extenders = new ArrayList<>();
        Map<ResourceKey<MachineModule>, Integer> counts = new HashMap<>();
        Set<BlockPos> candidates = new LinkedHashSet<>();
        Set<BlockPos> visited = new HashSet<>(Set.of(host));
        Deque<BlockPos> frontier = new ArrayDeque<>(List.of(host));
        while (!frontier.isEmpty() && visited.size() <= SEARCH_LIMIT) {
            BlockPos from = frontier.poll();
            for (Direction direction : Direction.values()) {
                BlockPos pos = from.relative(direction);
                if (!visited.add(pos) || !(view.at(pos) instanceof ModuleView.Module module)) {
                    continue;
                }
                if (!module.module().extender()) {
                    candidates.add(pos);
                } else if (extenders.size() < quality && accepts(machine, module, counts) && onlyReachedBy(view, pos, host)) {
                    extenders.add(pos);
                    counts.merge(module.key(), 1, Integer::sum);
                    frontier.add(pos);
                }
            }
        }
        List<BlockPos> modules = new ArrayList<>();
        int places = quality + extenders.size();
        for (BlockPos pos : candidates) {
            if (modules.size() >= places) {
                break;
            }
            ModuleView.Module module = (ModuleView.Module) view.at(pos);
            if (accepts(machine, module, counts) && onlyReachedBy(view, pos, host)) {
                modules.add(pos);
                counts.merge(module.key(), 1, Integer::sum);
            }
        }
        return new Links(extenders, modules, counts);
    }

    private static boolean accepts(ModuleView.Host machine, ModuleView.Module module, Map<ResourceKey<MachineModule>, Integer> counts) {
        return module.module().accepts(machine.state()) && counts.getOrDefault(module.key(), 0) < module.module().maxPerHost();
    }

    private static boolean onlyReachedBy(ModuleView view, BlockPos pos, BlockPos host) {
        return claimants(view, pos).equals(Set.of(host));
    }

    /**
     * Les machines qui peuvent relier {@code pos} : celle qui porte le module, s'il est fixe a une machine ou a une rallonge fixee qui y
     * mene ; sinon toutes celles qui l'atteignent ({@link #hostsReaching}), et il n'est relie que si elle est seule. Le resultat ne depend
     * que des blocs et de leur etat, jamais de l'ordre de pose.
     */
    public static Set<BlockPos> claimants(ModuleView view, BlockPos pos) {
        BlockPos owner = supportingHost(view, pos);
        return owner != null ? Set.of(owner) : hostsReaching(view, pos);
    }

    /** La machine au bout des supports (module, puis rallonges fixees), ou null si la chaine s'arrete ailleurs. */
    @Nullable
    private static BlockPos supportingHost(ModuleView view, BlockPos pos) {
        BlockPos at = pos;
        for (int step = 0; step < SEARCH_LIMIT; step++) {
            if (!(view.at(at) instanceof ModuleView.Module module) || module.support() == null) {
                return null;
            }
            BlockPos next = at.relative(module.support());
            ModuleView.Node support = view.at(next);
            if (support instanceof ModuleView.Host) {
                return next;
            }
            if (!(support instanceof ModuleView.Module carrier) || !carrier.module().extender()) {
                return null;
            }
            at = next;
        }
        return null;
    }

    /**
     * Les machines qui atteignent {@code pos} : celles qui la touchent, et celles qui touchent une rallonge reliee a elle par d'autres
     * rallonges. La recherche s'arrete apres {@link #SEARCH_LIMIT} positions.
     */
    public static Set<BlockPos> hostsReaching(ModuleView view, BlockPos pos) {
        Set<BlockPos> hosts = new LinkedHashSet<>();
        Set<BlockPos> visited = new HashSet<>(Set.of(pos));
        Deque<BlockPos> frontier = new ArrayDeque<>(List.of(pos));
        while (!frontier.isEmpty() && visited.size() <= SEARCH_LIMIT) {
            BlockPos from = frontier.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = from.relative(direction);
                if (!visited.add(next)) {
                    continue;
                }
                ModuleView.Node node = view.at(next);
                if (node instanceof ModuleView.Host) {
                    hosts.add(next);
                } else if (node instanceof ModuleView.Module module && module.module().extender()) {
                    frontier.add(next);
                }
            }
        }
        return Collections.unmodifiableSet(hosts);
    }

    /**
     * Recalcule les modules de la machine en {@code host} (cote serveur) : allume ceux qui viennent d'etre relies, eteint ceux qui ne le
     * sont plus, et donne le resultat a la machine s'il a change.
     */
    public static void refresh(Level level, BlockPos host) {
        if (level.isClientSide || !(level.getBlockEntity(host) instanceof ModuleHost machine)) {
            return;
        }
        Links before = machine.modules();
        Links now = scan(ModuleView.of(level), host);
        Set<BlockPos> linked = new HashSet<>(now.all());
        for (BlockPos pos : before.all()) {
            if (!linked.contains(pos)) {
                setLinked(level, pos, false);
            }
        }
        for (BlockPos pos : now.all()) {
            setLinked(level, pos, true);
        }
        if (!now.equals(before)) {
            machine.setModules(now);
        }
    }

    /** Eteint tous les modules d'une machine qui disparait. */
    public static void unlinkAll(Level level, Links links) {
        for (BlockPos pos : links.all()) {
            setLinked(level, pos, false);
        }
    }

    /** Sans mise a jour des voisins : changer l'aspect d'un module ne relance pas de recalcul. */
    private static void setLinked(Level level, BlockPos pos, boolean linked) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachineModuleBlock && state.getValue(MachineModuleBlock.LINKED) != linked) {
            level.setBlock(pos, state.setValue(MachineModuleBlock.LINKED, linked), Block.UPDATE_CLIENTS);
        }
    }
}
