package fr.piko.storage;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.api.energy.EnergyCable;
import fr.piko.cable.CableEnergyPort;
import fr.piko.energy.PikoEnergyStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * L'energie du reseau de stockage : ses disques d'energie d'abord, puis la reserve de ses ordinateurs centraux au-dela de
 * {@link #CONTROLLER_KEEP} (de quoi rester allumes une minute). Un bloc est « relie » s'il fait partie d'un reseau qui a un ordinateur central :
 * cables de donnees et tous les blocs du reseau.
 * <ul>
 * <li>Les blocs du reseau qui consomment (assembleur moleculaire, processeur, coeur) s'y servent sans cable, comme dans AE2 : un assembleur
 * colle a un fournisseur de motifs marche seul.</li>
 * <li>Chaque bloc du reseau donne aussi cette energie a un voisin hors du reseau qui la consomme (une machine de Piko ou d'un autre mod), au
 * plus {@link #NEIGHBOR_RATE} FE/t par voisin.</li>
 * <li>Pas de boucle : le reseau ne donne jamais a un cable d'energie, a une reserve de Piko (batterie, acces d'energie), a un bloc d'un reseau
 * de stockage, ni a une face qui peut rendre de l'energie (un stockage d'un autre mod, un port de reacteur). Comme les points de Flux
 * Networks, qui ne poussent jamais dans un autre appareil Flux : l'energie ne peut pas revenir aux disques par un detour.</li>
 * </ul>
 * L'ordinateur central qui allume les cables du reseau ({@link StorageNetworkManager.Graph#controller}) fait le partage a chaque tick
 * ({@link #tick}). Les voisins sont relus au plus toutes les {@value #RESCAN_TICKS} ticks, ou quand le reseau change.
 * <p>
 * Pour les autres blocs qui veulent l'energie du reseau (le chargeur sans fil) : {@link #available} et {@link #extract}, depuis n'importe quel
 * bloc du reseau ; c'est la meme reserve, dans le meme ordre.
 */
public final class NetworkEnergy {
    /** FE par tick au plus pour chaque voisin hors du reseau : le debit d'un cable d'acier. */
    public static final int NEIGHBOR_RATE = 8_000;
    /** Ce qu'un ordinateur central garde pour lui : une minute de sa consommation. */
    public static final int CONTROLLER_KEEP = StorageControllerBlockEntity.ENERGY_PER_TICK * 1_200;
    public static final int RESCAN_TICKS = 20;
    /** Un reseau qui change (pose, casse) n'est pas relu plus d'une fois tous les {@value} ticks. */
    private static final int MIN_RESCAN_TICKS = 5;

    /** Un voisin hors du reseau, vu par la face {@code side} (la sienne, tournee vers le reseau). */
    record Outlet(BlockPos pos, Direction side) {}

    /** Ce que le reseau nourrit : ses blocs qui consomment, et ses voisins. */
    record Targets(StorageNetworkManager.Graph graph, long scannedAt, List<BlockPos> members, List<Outlet> outlets) {}

    // par monde, par ordinateur central qui fait le partage
    private static final Map<Level, Map<BlockPos, Targets>> TARGETS = new WeakHashMap<>();

    private NetworkEnergy() {}

    /** L'energie que le reseau de ce bloc peut donner : ses disques, plus la reserve de ses ordinateurs au-dela de ce qu'ils gardent. */
    public static long available(Level level, BlockPos member) {
        return Pool.of(level, StorageNetworkManager.graph(level, member)).available();
    }

    /**
     * Prend jusqu'a {@code amount} FE au reseau de ce bloc : les disques d'abord, puis les ordinateurs centraux. Renvoie ce qui est pris (ou ce
     * qui le serait, en simulation). Le seul point d'entree pour prendre de l'energie au reseau depuis un autre bloc.
     */
    public static long extract(Level level, BlockPos member, long amount, boolean simulate) {
        return Pool.of(level, StorageNetworkManager.graph(level, member)).extract(amount, simulate);
    }

    /** Le partage d'un tick, appele par l'ordinateur central qui allume les cables du reseau. */
    static void tick(Level level, BlockPos controller, StorageNetworkManager.Graph graph) {
        Targets targets = targets(level, controller, graph);
        if (targets.members().isEmpty() && targets.outlets().isEmpty()) {
            return;
        }
        Pool pool = Pool.of(level, graph);
        if (pool.available() <= 0) {
            return;
        }
        for (BlockPos pos : targets.members()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof PoweredBlockEntity consumer
                    && !feed(pool, consumer.getEnergyCapability(null), Integer.MAX_VALUE)) {
                return; // le reseau est a sec
            }
        }
        for (Outlet outlet : targets.outlets()) {
            if (level.isLoaded(outlet.pos())) {
                IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, outlet.pos(), outlet.side());
                if (accepts(storage) && !feed(pool, storage, NEIGHBOR_RATE)) {
                    return;
                }
            }
        }
    }

    /** Donne a {@code storage} ce qu'il prend, au plus {@code limit} ; faux si le reseau n'a plus rien. */
    private static boolean feed(Pool pool, IEnergyStorage storage, int limit) {
        long available = pool.available();
        if (available <= 0) {
            return false;
        }
        if (storage == null || !storage.canReceive()) {
            return true;
        }
        int wanted = storage.receiveEnergy((int) Math.min(limit, available), true);
        if (wanted > 0) {
            int given = storage.receiveEnergy((int) pool.extract(wanted, true), false);
            pool.extract(given, false);
        }
        return true;
    }

    /**
     * Un voisin que le reseau peut nourrir : il recoit, et ne peut rien rendre par cette face ; ce n'est ni un cable de Piko (qui porterait
     * l'energie ailleurs, peut-etre jusqu'a un acces d'energie) ni une reserve de Piko.
     */
    static boolean accepts(IEnergyStorage storage) {
        return storage != null && storage.canReceive() && !storage.canExtract()
                && !(storage instanceof PikoEnergyStore) && !(storage instanceof CableEnergyPort);
    }

    private static Targets targets(Level level, BlockPos controller, StorageNetworkManager.Graph graph) {
        Map<BlockPos, Targets> byController = TARGETS.computeIfAbsent(level, l -> new HashMap<>());
        Targets cached = byController.get(controller);
        long now = level.getGameTime();
        if (cached != null) {
            long age = now - cached.scannedAt();
            boolean changed = cached.graph() != graph;
            if (age >= 0 && age < RESCAN_TICKS && (!changed || age < MIN_RESCAN_TICKS)) {
                return cached;
            }
        }
        Targets scanned = scan(level, graph, now);
        byController.put(controller.immutable(), scanned);
        return scanned;
    }

    /** Les blocs du reseau qui consomment, et ses voisins hors du reseau qui peuvent recevoir (un seul passage par voisin). */
    static Targets scan(Level level, StorageNetworkManager.Graph graph, long now) {
        List<BlockPos> members = new ArrayList<>();
        Map<BlockPos, Outlet> outlets = new LinkedHashMap<>();
        for (BlockPos pos : graph.members()) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof PoweredBlockEntity && !(entity instanceof StorageControllerBlockEntity)) {
                members.add(pos);
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (outlets.containsKey(next) || graph.members().contains(next) || !level.isLoaded(next)) {
                    continue;
                }
                var block = level.getBlockState(next).getBlock();
                if (block instanceof EnergyCable || block instanceof NetworkBlock) {
                    continue;
                }
                Direction side = direction.getOpposite();
                if (accepts(level.getCapability(Capabilities.EnergyStorage.BLOCK, next, side))) {
                    outlets.put(next.immutable(), new Outlet(next.immutable(), side));
                }
            }
        }
        return new Targets(graph, now, List.copyOf(members), List.copyOf(outlets.values()));
    }

    /** La reserve du reseau pour un tick : ses disques d'energie, puis ses ordinateurs centraux au-dela de {@link #CONTROLLER_KEEP}. */
    private record Pool(CounterDisks disks, List<StorageControllerBlockEntity> controllers) {
        static Pool of(Level level, StorageNetworkManager.Graph graph) {
            List<StorageControllerBlockEntity> controllers = new ArrayList<>();
            for (BlockPos pos : graph.controllers()) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StorageControllerBlockEntity controller) {
                    controllers.add(controller);
                }
            }
            return new Pool(CounterDisks.of(level, graph, CounterDisks.Kind.ENERGY), controllers);
        }

        long available() {
            long total = disks.amount();
            for (StorageControllerBlockEntity controller : controllers) {
                total += spare(controller);
            }
            return total;
        }

        long extract(long amount, boolean simulate) {
            long taken = disks.isEmpty() ? 0 : disks.extract(amount, simulate);
            for (StorageControllerBlockEntity controller : controllers) {
                if (taken >= amount) {
                    break;
                }
                int part = (int) Math.min(amount - taken, spare(controller));
                if (part > 0) {
                    if (!simulate) {
                        controller.getEnergy().forceExtract(part);
                    }
                    taken += part;
                }
            }
            return taken;
        }

        private static int spare(StorageControllerBlockEntity controller) {
            return Math.max(0, controller.getEnergy().getEnergyStored() - CONTROLLER_KEEP);
        }
    }
}
