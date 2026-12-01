package fr.piko.storage;

import fr.piko.api.storage.NetworkBlock;

import com.mojang.logging.LogUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkNodeEvent;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import fr.piko.api.storage.PikoNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Trouve le reseau de stockage d'un bloc (parcours des blocs relies), avec un cache invalide a chaque pose/casse. Le parcours s'arrete a
 * {@value #MAX_MEMBERS} blocs : au-dela, les blocs restants sont ignores, le graphe est marque {@link Graph#truncated} (l'ecran de
 * l'ordinateur central le dit) et un avertissement est ecrit une fois au journal.
 * <p>
 * Un reseau peut avoir plusieurs ordinateurs centraux : deux reseaux voisins qu'un cable ou un assembleur moleculaire joint (un monde d'avant
 * le correctif du 19/11, ou l'assembleur pose entre deux bases). Rien ne depend alors du bloc qui a demande le graphe : les ordinateurs sont
 * ranges par position ({@link Graph#controllers}), le reseau est en ligne si l'un d'eux est alimente ({@link #activeController}), et leurs
 * lecteurs sont mis en commun. L'ecran de chaque ordinateur le dit, et le journal recoit un avertissement par reseau.
 */
public final class StorageNetworkManager {
    /**
     * Blocs d'un reseau au plus. Chaque bloc d'une grappe de fabrication est un membre (512 au plus par grappe) : quatre grandes grappes
     * suffisaient a depasser les 2 048 d'avant, sans un seul cable.
     */
    public static final int MAX_MEMBERS = 8192;
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Les positions qui forment un reseau ; {@code holders} : processeurs et fournisseurs de motifs, dans l'ordre du parcours.
     * {@code controllers} : les ordinateurs centraux du reseau, ranges par {@link BlockPos#asLong} ; {@code controller} est le premier (ou
     * {@code null}) : le meme quel que soit le bloc qui a calcule le graphe, et quelle que soit leur energie. C'est lui qui numerote les coeurs
     * et allume les cables ; l'ordinateur qui fait tourner le reseau est choisi a chaque appel ({@link StorageNetworkManager#activeController}).
     * {@code cpus} : les unites de calcul (processeurs et coeurs) dans l'ordre d'un parcours depuis {@code controller}, ou par
     * position sans ordinateur central : le meme quel que soit le bloc qui a calcule le graphe, donc le numero d'un coeur est stable.
     * {@code truncated} : le parcours s'est arrete au plafond {@value #MAX_MEMBERS} alors qu'il restait des blocs a voir.
     * {@code interfaces} : les interfaces d'inventaire, dans l'ordre du parcours. {@code accessPoints} : les points d'acces sans fil, d'ou se
     * compte aussi la portee des terminaux sans fil ({@link WirelessReach}). {@code roles} : les membres de chaque role
     * ({@link NetworkMember}), dans l'ordre du parcours, sauf les ordinateurs (par position) et les unites (depuis l'ordinateur) ; les
     * listes precedentes en sont lues.
     */
    public record Graph(Set<BlockPos> members, @Nullable BlockPos controller, List<BlockPos> controllers, List<BlockPos> drives,
                        List<BlockPos> cpus, List<BlockPos> holders, boolean truncated, List<BlockPos> interfaces,
                        List<BlockPos> accessPoints, Map<ResourceKey<NetworkRole>, List<BlockPos>> roles) {
        /** Les membres qui tiennent ce role, ou une liste vide. */
        public List<BlockPos> withRole(ResourceKey<NetworkRole> role) {
            return roles.getOrDefault(role, List.of());
        }

        /** Plus d'un ordinateur central : deux reseaux joints par un cable ou un assembleur. L'ecran des ordinateurs et le journal le disent. */
        public boolean severalControllers() {
            return controllers.size() > 1;
        }
    }

    private static final Map<Level, Map<BlockPos, Graph>> CACHE = new WeakHashMap<>();
    // les roles de Piko et la sorte de bloc-entite qui seule peut les tenir (voir holds)
    private static final Map<ResourceKey<NetworkRole>, Class<?>> PIKO_ROLE_CLASSES = Map.of(
            PikoNetworkRoles.CONTROLLER, StorageControllerBlockEntity.class,
            PikoNetworkRoles.DRIVE, DiskDriveBlockEntity.class,
            PikoNetworkRoles.CRAFTING_CPU, fr.piko.storage.craft.CraftingCpu.class,
            PikoNetworkRoles.PATTERN_HOLDER, fr.piko.storage.craft.PatternHolder.class,
            PikoNetworkRoles.INVENTORY_INTERFACE, InventoryInterfaceBlockEntity.class,
            PikoNetworkRoles.ACCESS_POINT, WirelessAccessPointBlockEntity.class,
            PikoNetworkRoles.RESOURCE_STORAGE, fr.piko.api.storage.ResourceStorageHost.class);
    // les ordinateurs centraux dont le reseau coupe a deja fait un avertissement : un seul tant qu'il reste coupe, meme recalcule
    private static final Map<Level, Set<BlockPos>> WARNED = new WeakHashMap<>();
    // de meme pour les reseaux a plusieurs ordinateurs centraux, par le premier d'entre eux
    private static final Map<Level, Set<BlockPos>> WARNED_CONTROLLERS = new WeakHashMap<>();
    private static int truncationWarnings;
    private static int controllerWarnings;

    private StorageNetworkManager() {}

    /** Avertissements de reseau trop grand ecrits depuis le demarrage : pour les tests, qui verifient qu'il n'y en a qu'un par reseau coupe. */
    public static int truncationWarnings() {
        return truncationWarnings;
    }

    /** Avertissements de reseau a plusieurs ordinateurs centraux ecrits depuis le demarrage : un par reseau, pour les tests. */
    public static int controllerWarnings() {
        return controllerWarnings;
    }

    public static void invalidate(Level level) {
        CACHE.remove(level);
    }

    /**
     * Un bloc du reseau vient d'etre pose ({@code joined}) ou retire en {@code pos} : le cache est efface, puis
     * {@link NetworkNodeEvent} part cote serveur. Installe dans {@link PikoNetworks}, par ou passent tous les blocs du reseau.
     */
    public static void nodeChanged(Level level, BlockPos pos, BlockState state, boolean joined) {
        invalidate(level);
        // une pose annulee (mod de protection) : NeoForge remet l'ancien bloc sans avoir pose le nouveau, aucun evenement
        if (level.isClientSide || level.restoringBlockSnapshots) {
            return;
        }
        NeoForge.EVENT_BUS.post(joined ? new NetworkNodeEvent.Joined(level, pos, state) : new NetworkNodeEvent.Left(level, pos, state));
    }

    @Nullable
    public static StorageNetwork find(Level level, BlockPos member) {
        Graph graph = graph(level, member);
        StorageControllerBlockEntity controller = activeController(level, graph);
        return controller == null ? null : new DriveStorageNetwork(level, controller, graph);
    }

    /** Vrai si le reseau de ce bloc a un ordinateur central alimente (un seul suffit s'il en a plusieurs). */
    public static boolean isOnline(Level level, BlockPos member) {
        StorageControllerBlockEntity controller = activeController(level, graph(level, member));
        return controller != null && controller.isOnline();
    }

    /**
     * L'ordinateur central qui fait tourner le reseau : le premier alimente dans l'ordre de {@link Graph#controllers}, sinon le premier charge
     * (le reseau est alors hors ligne), ou {@code null}. Choisi a chaque appel, jamais mis en cache : l'energie d'un ordinateur change sans
     * invalider le graphe. Un ordinateur eteint ne coupe donc pas le reseau d'un autre qui est alimente, et le choix ne depend que des
     * positions et de l'energie, jamais du bloc qui a calcule le graphe.
     */
    @Nullable
    private static StorageControllerBlockEntity activeController(Level level, Graph graph) {
        StorageControllerBlockEntity first = null;
        for (BlockPos pos : graph.controllers()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StorageControllerBlockEntity controller) {
                if (controller.isOnline()) {
                    return controller;
                }
                if (first == null) {
                    first = controller;
                }
            }
        }
        return first;
    }

    public static Graph graph(Level level, BlockPos member) {
        Map<BlockPos, Graph> byPos = CACHE.computeIfAbsent(level, l -> new HashMap<>());
        Graph cached = byPos.get(member);
        if (cached != null) {
            return cached;
        }
        Set<BlockPos> members = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        boolean complete = true;
        boolean truncated = false;
        if (isMember(level, member)) {
            members.add(member.immutable());
            queue.add(member.immutable());
        }
        // chaque membre est classe a sa decouverte : dans un parcours en largeur, c'est l'ordre dans lequel il sort de la file
        search:
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!level.isLoaded(next)) {
                    complete = false;
                    continue;
                }
                if (!members.contains(next) && isMember(level, next)) {
                    if (members.size() >= MAX_MEMBERS) {
                        truncated = true; // un bloc de plus que le plafond : le reste du reseau est ignore
                        break search;
                    }
                    members.add(next);
                    queue.add(next);
                }
            }
        }
        Map<ResourceKey<NetworkRole>, List<BlockPos>> roles = new LinkedHashMap<>(byRole(members, pos -> rolesAt(level, pos),
                PikoRegistries.NETWORK_ROLES::containsKey));
        // ranges par position : le premier ne depend pas du bloc d'ou part le parcours (l'ordre des membres, lui, en depend)
        List<BlockPos> controllers = roles.getOrDefault(PikoNetworkRoles.CONTROLLER, List.of()).stream()
                .sorted(Comparator.comparingLong(BlockPos::asLong)).toList();
        BlockPos controller = controllers.isEmpty() ? null : controllers.getFirst();
        List<BlockPos> cpus = inControllerOrder(controller, members, roles.getOrDefault(PikoNetworkRoles.CRAFTING_CPU, List.of()));
        replaceIfPresent(roles, PikoNetworkRoles.CONTROLLER, controllers);
        replaceIfPresent(roles, PikoNetworkRoles.CRAFTING_CPU, cpus);
        Graph graph = new Graph(members, controller, controllers, roleList(roles, PikoNetworkRoles.DRIVE), cpus,
                roleList(roles, PikoNetworkRoles.PATTERN_HOLDER), truncated, roleList(roles, PikoNetworkRoles.INVENTORY_INTERFACE),
                roleList(roles, PikoNetworkRoles.ACCESS_POINT), Map.copyOf(roles));
        reportTruncation(level, graph);
        reportControllers(level, graph);
        // Un reseau a cheval sur des chunks non charges n'est pas mis en cache : il sera recalcule
        if (complete) {
            for (BlockPos pos : members) {
                byPos.put(pos, graph);
            }
        }
        return graph;
    }

    /**
     * Un seul avertissement au journal pour le reseau d'un ordinateur central tant qu'il reste coupe, avec la position de l'ordinateur ; il
     * peut en refaire un s'il redevient assez petit puis trop grand. Un graphe coupe qui n'a pas son ordinateur central n'en fait pas : cet
     * ordinateur, lui, voit le reseau coupe et l'ecrit.
     */
    private static void reportTruncation(Level level, Graph graph) {
        BlockPos controller = graph.controller();
        if (controller == null) {
            return;
        }
        Set<BlockPos> warned = WARNED.computeIfAbsent(level, l -> new HashSet<>());
        if (!graph.truncated()) {
            warned.remove(controller);
        } else if (warned.add(controller.immutable())) {
            truncationWarnings++;
            LOGGER.warn("Reseau de stockage de l'ordinateur central en {} : plus de {} blocs, le parcours s'arrete au plafond et les blocs au-dela sont ignores",
                    controller, MAX_MEMBERS);
        }
    }

    /**
     * Un seul avertissement au journal pour un reseau a plusieurs ordinateurs centraux tant qu'il les garde, avec leurs positions : de quoi
     * retrouver, sur un serveur, les reseaux qu'un assembleur ou un cable a joints (un monde d'avant le correctif du 19/11 en a peut-etre). Il
     * peut en refaire un si le reseau perd ses autres ordinateurs puis en retrouve.
     */
    private static void reportControllers(Level level, Graph graph) {
        BlockPos controller = graph.controller();
        if (controller == null) {
            return;
        }
        Set<BlockPos> warned = WARNED_CONTROLLERS.computeIfAbsent(level, l -> new HashSet<>());
        if (!graph.severalControllers()) {
            warned.remove(controller);
        } else if (warned.add(controller.immutable())) {
            controllerWarnings++;
            LOGGER.warn("Reseau de stockage de l'ordinateur central en {} : {} ordinateurs centraux relies ({}), sans doute deux reseaux joints par un cable "
                    + "ou un assembleur moleculaire. Il est en ligne si l'un d'eux est alimente, et leurs lecteurs sont mis en commun : n'en garder qu'un",
                    controller, graph.controllers().size(), graph.controllers());
        }
    }

    /**
     * Les unites dans l'ordre d'un parcours depuis l'ordinateur central (memes faces que le parcours du graphe), ou par position sans lui.
     * Le parcours du graphe part du bloc qui l'a demande : sans cela, le premier coeur ne serait pas le meme pour un lecteur et pour un
     * fournisseur.
     */
    private static List<BlockPos> inControllerOrder(@Nullable BlockPos controller, Set<BlockPos> members, List<BlockPos> cpus) {
        if (cpus.size() < 2) {
            return List.copyOf(cpus);
        }
        if (controller == null) {
            return cpus.stream().sorted(Comparator.comparingLong(BlockPos::asLong)).toList();
        }
        Set<BlockPos> wanted = new HashSet<>(cpus);
        List<BlockPos> ordered = new ArrayList<>(cpus.size());
        Set<BlockPos> seen = new HashSet<>(Set.of(controller));
        Deque<BlockPos> queue = new ArrayDeque<>(List.of(controller));
        while (!queue.isEmpty() && ordered.size() < cpus.size()) {
            BlockPos pos = queue.poll();
            if (wanted.contains(pos)) {
                ordered.add(pos);
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (members.contains(next) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return List.copyOf(ordered);
    }

    /**
     * Les membres de chaque role, dans l'ordre de {@code members} ; un membre a plusieurs roles est dans chacune de leurs listes, et un role
     * que {@code known} refuse (aucun mod ne l'a enregistre) est ignore. Listes immuables, roles dans l'ordre de leur premier membre.
     */
    public static Map<ResourceKey<NetworkRole>, List<BlockPos>> byRole(Iterable<BlockPos> members,
            Function<BlockPos, Set<ResourceKey<NetworkRole>>> roles, Predicate<ResourceKey<NetworkRole>> known) {
        Map<ResourceKey<NetworkRole>, List<BlockPos>> out = new LinkedHashMap<>();
        for (BlockPos pos : members) {
            for (ResourceKey<NetworkRole> role : roles.apply(pos)) {
                if (known.test(role)) {
                    out.computeIfAbsent(role, r -> new ArrayList<>()).add(pos);
                }
            }
        }
        out.replaceAll((role, list) -> List.copyOf(list));
        return out;
    }

    /**
     * Vrai si ce bloc-entite peut tenir ce role. Piko lit les blocs-entites de ses six roles comme les siens : un role de Piko ne compte que
     * sur un bloc-entite de Piko de la bonne sorte (un bloc d'addon qui se dirait ordinateur central prendrait sinon la place du vrai, et
     * le reseau perdrait son energie et la numerotation de ses coeurs). Le stockage de ressources d'addon exige un hote
     * ({@link fr.piko.api.storage.ResourceStorageHost}). Un role d'addon compte toujours.
     */
    public static boolean holds(ResourceKey<NetworkRole> role, Object blockEntity) {
        Class<?> required = PIKO_ROLE_CLASSES.get(role);
        return required == null || required.isInstance(blockEntity);
    }

    private static Set<ResourceKey<NetworkRole>> rolesAt(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof NetworkMember member)) {
            return Set.of();
        }
        Set<ResourceKey<NetworkRole>> roles = member.networkRoles();
        for (ResourceKey<NetworkRole> role : roles) {
            if (!holds(role, member)) {
                Set<ResourceKey<NetworkRole>> kept = new LinkedHashSet<>(roles);
                kept.removeIf(r -> !holds(r, member));
                return kept;
            }
        }
        return roles;
    }

    private static List<BlockPos> roleList(Map<ResourceKey<NetworkRole>, List<BlockPos>> roles, ResourceKey<NetworkRole> role) {
        return roles.getOrDefault(role, List.of());
    }

    private static void replaceIfPresent(Map<ResourceKey<NetworkRole>, List<BlockPos>> roles, ResourceKey<NetworkRole> role, List<BlockPos> ordered) {
        if (roles.containsKey(role)) {
            roles.put(role, List.copyOf(ordered));
        }
    }

    private static boolean isMember(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof NetworkBlock;
    }
}
