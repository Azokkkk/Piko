package fr.pikofarm.machine;

import fr.piko.api.storage.NetworkStorage;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.research.ResearchState;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.registry.FarmRoles;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Unit;
import net.minecraft.world.level.Level;

/** Le reseau de stockage de Piko vu d'une machine : celui d'un bloc voisin, s'il est actif. Rien ne leve, rien cote client. */
public final class FarmNetwork {
    private FarmNetwork() {}

    /** Le premier reseau actif touche par une des six faces. */
    public static Optional<NetworkStorage> find(Level level, BlockPos pos) {
        if (level == null || level.isClientSide) {
            return Optional.empty();
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) {
                continue;
            }
            try {
                NetworkStorage network = level.getCapability(NetworkStorage.BLOCK, next);
                if (network != null && network.isActive()) {
                    return Optional.of(network);
                }
            } catch (RuntimeException e) {
                PikoFarm.LOGGER.debug("PikoFarm : reseau illisible en {}", next, e);
            }
        }
        return Optional.empty();
    }

    /**
     * Le premier reseau actif touche par une des places donnees : un multibloc (la chambre de fusion) se relie par toute sa coque, pas
     * seulement par son controleur.
     */
    public static Optional<NetworkStorage> find(Level level, List<BlockPos> reach) {
        for (BlockPos pos : reach) {
            Optional<NetworkStorage> network = find(level, pos);
            if (network.isPresent()) {
                return network;
            }
        }
        return Optional.empty();
    }

    /** Ce que sait le reseau touche par une des places donnees ; rien sans reseau. */
    public static ResearchState research(Level level, List<BlockPos> reach) {
        return find(level, reach).map(network -> research(level, network)).orElse(ResearchState.NONE);
    }

    /** Le rang maximal d'une machine reliee : 1 seule, 2 avec la synthese de la matiere, 3 avec la recherche quantique. */
    public static int maxRank(ResearchState research) {
        return research.has(fr.pikofarm.research.ResearchTree.PIKO_TECHNOLOGY) ? 4
                : research.has(fr.pikofarm.research.ResearchTree.QUANTUM_RESEARCH) ? 3
                : research.has(fr.pikofarm.research.ResearchTree.MATTER_SYNTHESIS) ? 2 : 1;
    }

    /** Ce que sait le reseau voisin : l'union des disques de ses ordinateurs de recherche ; rien sans reseau. */
    public static ResearchState research(Level level, BlockPos pos) {
        return find(level, pos).map(network -> research(level, network)).orElse(ResearchState.NONE);
    }

    private static ResearchState research(Level level, NetworkStorage network) {
        ResearchState state = ResearchState.NONE;
        for (ResearchComputerBlockEntity computer : computers(level, network)) {
            state = state.union(computer.diskState());
        }
        return state;
    }

    /** Note une matiere sur le premier disque de recherche du reseau ; vrai si elle etait nouvelle pour le reseau. */
    public static boolean discover(Level level, BlockPos pos, ResourceLocation resource) {
        Optional<NetworkStorage> network = find(level, pos);
        if (network.isEmpty()) {
            return false;
        }
        List<ResearchComputerBlockEntity> computers = computers(level, network.get()).stream().filter(ResearchComputerBlockEntity::hasDisk).toList();
        if (computers.isEmpty() || computers.stream().anyMatch(c -> c.diskState().discovered().contains(resource))) {
            return false;
        }
        return computers.getFirst().discover(resource);
    }

    /** Note une mutation reussie sur le premier disque de recherche du reseau touche par une des places ; vrai si elle etait nouvelle. */
    public static boolean recordMutation(Level level, List<BlockPos> reach, ResourceLocation recipe) {
        Optional<NetworkStorage> network = find(level, reach);
        if (network.isEmpty()) {
            return false;
        }
        List<ResearchComputerBlockEntity> computers = computers(level, network.get()).stream().filter(ResearchComputerBlockEntity::hasDisk).toList();
        if (computers.isEmpty() || computers.stream().anyMatch(c -> c.diskState().mutations().contains(recipe))) {
            return false;
        }
        return computers.getFirst().recordMutation(recipe);
    }

    /** Un autre ordinateur du reseau voisin cherche-t-il deja ce noeud ? Deux ordinateurs ne paient pas la meme recherche. */
    public static boolean researching(Level level, BlockPos pos, String node, ResearchComputerBlockEntity self) {
        return find(level, pos).map(network -> computers(level, network).stream()
                .anyMatch(computer -> computer != self && node.equals(computer.currentResearch()))).orElse(false);
    }

    private static List<ResearchComputerBlockEntity> computers(Level level, NetworkStorage network) {
        List<ResearchComputerBlockEntity> out = new ArrayList<>();
        try {
            for (BlockPos at : network.members(FarmRoles.RESEARCH_COMPUTER.getKey())) {
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof ResearchComputerBlockEntity computer && !computer.isRemoved()) {
                    out.add(computer);
                }
            }
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.debug("PikoFarm : ordinateurs du reseau illisibles", e);
        }
        return out;
    }

    /**
     * Prend {@code amount} donnees de recherche au reseau voisin, tout ou rien : vrai si elles sont prises. Sans reseau, ou s'il en
     * a moins, rien n'est pris.
     */
    public static boolean spendData(Level level, BlockPos pos, long amount) {
        if (amount <= 0) {
            return true;
        }
        return find(level, pos).map(network -> {
            try {
                if (network.extractResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, amount, true) < amount) {
                    return false;
                }
                return network.extractResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, amount, false) >= amount;
            } catch (RuntimeException e) {
                return false;
            }
        }).orElse(false);
    }

    /** Les donnees de recherche du reseau voisin (0 sans reseau), pour l'ecran. */
    public static long data(Level level, BlockPos pos) {
        return find(level, pos).map(network -> {
            try {
                return network.extractResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, Long.MAX_VALUE, true);
            } catch (RuntimeException e) {
                return 0L;
            }
        }).orElse(0L);
    }

    /** Range des donnees de recherche en attente dans le reseau voisin ; rend ce qui reste en attente. */
    public static long flushData(Level level, BlockPos pos, long pending) {
        if (pending <= 0) {
            return Math.max(0, pending);
        }
        return find(level, pos).map(network -> {
            try {
                return pending - network.insertResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, pending, false);
            } catch (RuntimeException e) {
                return pending;
            }
        }).orElse(pending);
    }
}
