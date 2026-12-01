package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkNodeEvent;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.ResourceStorageHost;
import fr.piko.api.storage.ResourceStore;
import fr.piko.api.storage.NetworkStorage;
import fr.piko.api.storage.PikoNetworkRoles;
import fr.piko.api.storage.StackKey;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TransferBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.WirelessChargerBlockEntity;
import fr.piko.test.SampleResources.Sample;
import fr.piko.test.SampleResources.SampleKind;
import fr.piko.test.SampleResources.TestStore;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le reseau de stockage tel qu'un addon le voit : les roles des blocs, la capacite {@code piko:storage_network} et les evenements de
 * pose et de casse. Reseau de {@link StorageGameTests#buildNetwork}, plus deux cables en (1,1,2) et (1,1,3) qui portent les autres blocs.
 * Gabarit de 7 blocs : tout ce que les tests posent reste dans leur zone, loin des reseaux des tests voisins.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class NetworkApiGameTests {
    static final BlockPos PROCESSOR = new BlockPos(2, 1, 2);
    static final BlockPos PROVIDER = new BlockPos(0, 1, 2);
    static final BlockPos INTERFACE = new BlockPos(2, 1, 3);
    static final BlockPos ACCESS_POINT = new BlockPos(0, 1, 3);

    @GameTest(template = "empty7")
    public static void rolesFollowBlockEntities(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(new BlockPos(1, 1, 2), PikoBlocks.DATA_CABLE.get());
        helper.setBlock(new BlockPos(1, 1, 3), PikoBlocks.DATA_CABLE.get());
        helper.setBlock(PROCESSOR, PikoBlocks.CRAFTING_PROCESSOR.get());
        helper.setBlock(PROVIDER, PikoBlocks.PATTERN_PROVIDER.get());
        helper.setBlock(INTERFACE, PikoBlocks.INVENTORY_INTERFACE.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(ACCESS_POINT, PikoBlocks.WIRELESS_ACCESS_POINT.get());
        StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE));
        BlockPos processor = helper.absolutePos(PROCESSOR);
        BlockPos provider = helper.absolutePos(PROVIDER);
        helper.assertTrue(graph.withRole(PikoNetworkRoles.DRIVE).equals(List.of(helper.absolutePos(StorageGameTests.DRIVE))),
                "un lecteur : " + graph.withRole(PikoNetworkRoles.DRIVE));
        helper.assertTrue(graph.withRole(PikoNetworkRoles.CONTROLLER).equals(List.of(helper.absolutePos(StorageGameTests.CONTROLLER))),
                "un ordinateur central");
        helper.assertTrue(graph.withRole(PikoNetworkRoles.CRAFTING_CPU).equals(List.of(processor)), "le processeur calcule");
        helper.assertTrue(graph.withRole(PikoNetworkRoles.PATTERN_HOLDER).containsAll(List.of(processor, provider))
                && graph.withRole(PikoNetworkRoles.PATTERN_HOLDER).size() == 2, "processeur et fournisseur portent des motifs");
        helper.assertTrue(graph.withRole(PikoNetworkRoles.INVENTORY_INTERFACE).equals(List.of(helper.absolutePos(INTERFACE))), "une interface");
        helper.assertTrue(graph.withRole(PikoNetworkRoles.ACCESS_POINT).equals(List.of(helper.absolutePos(ACCESS_POINT))), "un point d'acces");
        helper.assertTrue(graph.drives().equals(graph.withRole(PikoNetworkRoles.DRIVE))
                && graph.controllers().equals(graph.withRole(PikoNetworkRoles.CONTROLLER))
                && graph.cpus().equals(graph.withRole(PikoNetworkRoles.CRAFTING_CPU))
                && graph.holders().equals(graph.withRole(PikoNetworkRoles.PATTERN_HOLDER))
                && graph.interfaces().equals(graph.withRole(PikoNetworkRoles.INVENTORY_INTERFACE))
                && graph.accessPoints().equals(graph.withRole(PikoNetworkRoles.ACCESS_POINT)), "les listes du graphe suivent les roles");
        helper.succeed();
    }

    @GameTest(template = "empty7")
    public static void capabilityReachesTheNetwork(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        NetworkStorage network = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.DRIVE));
        helper.assertTrue(network != null, "le lecteur rend le reseau");
        helper.succeedWhen(() -> {
            NetworkStorage now = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.DRIVE));
            helper.assertTrue(now.isActive(), "reseau alimente");
            helper.assertTrue(now.insert(new ItemStack(Items.DIAMOND, 10), false).isEmpty(), "10 diamants entrent par la capacite");
            Long stored = StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).counts()
                    .get(new StackKey(new ItemStack(Items.DIAMOND)));
            helper.assertTrue(stored != null && stored == 10, "le reseau les range : " + stored);
        });
    }

    @GameTest(template = "empty7")
    public static void capabilityNeedsAController(GameTestHelper helper) {
        BlockPos lone = new BlockPos(4, 1, 4);
        BlockPos dirt = new BlockPos(6, 1, 4);
        helper.setBlock(lone, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(dirt, Blocks.DIRT);
        helper.assertTrue(helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(lone)) == null,
                "un cable sans ordinateur central n'a pas de reseau");
        helper.assertTrue(helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(dirt)) == null,
                "la terre n'est pas du reseau");
        helper.succeed();
    }

    @GameTest(template = "empty7")
    public static void capabilityListsMembersByRole(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        NetworkStorage network = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.CABLE));
        helper.assertTrue(network.members(PikoNetworkRoles.DRIVE).equals(List.of(helper.absolutePos(StorageGameTests.DRIVE))),
                "le lecteur : " + network.members(PikoNetworkRoles.DRIVE));
        helper.assertTrue(network.members(PikoNetworkRoles.key(ResourceLocation.fromNamespaceAndPath("test", "absent"))).isEmpty(),
                "un role absent n'a aucun membre");
        helper.succeed();
    }

    /** Note les evenements de pose et de casse aux positions suivies ; inscrit sur le bus le temps d'un test. */
    public static final class NodeEvents {
        final List<BlockPos> watched;
        final List<String> seen = new ArrayList<>();
        boolean joinedSawItsRole;

        NodeEvents(List<BlockPos> watched) {
            this.watched = watched;
        }

        @SubscribeEvent
        public void joined(NetworkNodeEvent.Joined event) {
            if (watched.contains(event.pos())) {
                seen.add("joined " + event.pos().toShortString());
                joinedSawItsRole |= StorageNetworkManager.graph(event.level(), event.pos()).withRole(PikoNetworkRoles.DRIVE).contains(event.pos());
            }
        }

        @SubscribeEvent
        public void left(NetworkNodeEvent.Left event) {
            if (watched.contains(event.pos())) {
                seen.add("left " + event.pos().toShortString());
            }
        }
    }

    @GameTest(template = "empty7")
    public static void placingAndBreakingFiresNodeEvents(GameTestHelper helper) {
        BlockPos first = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos second = helper.absolutePos(new BlockPos(6, 1, 5));
        NodeEvents events = new NodeEvents(List.of(first, second));
        NeoForge.EVENT_BUS.register(events);
        try {
            helper.setBlock(new BlockPos(5, 1, 5), PikoBlocks.DATA_CABLE.get());
            helper.setBlock(new BlockPos(6, 1, 5), PikoBlocks.DATA_CABLE.get());
            helper.destroyBlock(new BlockPos(6, 1, 5));
        } finally {
            NeoForge.EVENT_BUS.unregister(events);
        }
        List<String> expected = List.of("joined " + first.toShortString(), "joined " + second.toShortString(), "left " + second.toShortString());
        helper.assertTrue(events.seen.equals(expected), "un evenement par bloc pose ou casse, aucun quand seul l'etat change : " + events.seen);
        helper.succeed();
    }

    @GameTest(template = "empty7")
    public static void joinedListenerSeesTheNewGraph(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos drive = new BlockPos(3, 1, 1);
        NodeEvents events = new NodeEvents(List.of(helper.absolutePos(drive)));
        NeoForge.EVENT_BUS.register(events);
        try {
            helper.setBlock(drive, PikoBlocks.DISK_DRIVE.get());
        } finally {
            NeoForge.EVENT_BUS.unregister(events);
        }
        helper.assertTrue(events.joinedSawItsRole, "l'ecouteur voit deja le lecteur pose dans les lecteurs du reseau : " + events.seen);
        helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE))
                .withRole(PikoNetworkRoles.DRIVE).contains(helper.absolutePos(drive)), "et le graphe garde en cache aussi");
        helper.succeed();
    }

    /** Annule toute pose de bloc par un joueur, comme un mod de protection de zone. */
    public static final class DenyPlacing {
        @SubscribeEvent
        public void place(BlockEvent.EntityPlaceEvent event) {
            event.setCanceled(true);
        }
    }

    /** Un joueur pose un cable sur la pierre en (3,1,3) : le cable arrive en (3,2,3). */
    private static void playerPlacesCable(GameTestHelper helper, String name) {
        BlockPos stone = new BlockPos(3, 1, 3);
        helper.setBlock(stone, Blocks.STONE);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        ItemStack cable = new ItemStack(PikoBlocks.DATA_CABLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, cable);
        BlockPos at = helper.absolutePos(stone);
        cable.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false)));
    }

    @GameTest(template = "empty7")
    public static void playerPlacementFiresOneJoined(GameTestHelper helper) {
        BlockPos placed = helper.absolutePos(new BlockPos(3, 2, 3));
        NodeEvents events = new NodeEvents(List.of(placed));
        NeoForge.EVENT_BUS.register(events);
        try {
            playerPlacesCable(helper, "piko_pose_cable");
        } finally {
            NeoForge.EVENT_BUS.unregister(events);
        }
        helper.assertBlockPresent(PikoBlocks.DATA_CABLE.get(), new BlockPos(3, 2, 3));
        helper.assertTrue(events.seen.equals(List.of("joined " + placed.toShortString())), "une pose, un Joined : " + events.seen);
        helper.succeed();
    }

    @GameTest(template = "empty7")
    public static void cancelledPlacementFiresNothing(GameTestHelper helper) {
        BlockPos placed = helper.absolutePos(new BlockPos(3, 2, 3));
        NodeEvents events = new NodeEvents(List.of(placed));
        DenyPlacing deny = new DenyPlacing();
        NeoForge.EVENT_BUS.register(events);
        NeoForge.EVENT_BUS.register(deny);
        try {
            playerPlacesCable(helper, "piko_pose_refusee");
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
            NeoForge.EVENT_BUS.unregister(events);
        }
        helper.assertBlockNotPresent(PikoBlocks.DATA_CABLE.get(), new BlockPos(3, 2, 3));
        helper.assertTrue(events.seen.isEmpty(), "une pose annulee n'envoie ni Joined ni Left : " + events.seen);
        helper.succeed();
    }

    private static final SampleKind SAMPLE = new SampleKind();
    private static final Sample A = new Sample("a");
    static final BlockPos HOST = new BlockPos(3, 1, 1);

    /** Un chargeur sans fil de Piko, sous-classe pour faire un stockage de ressources d'addon : ce qu'un Serveur ADN ferait. */
    static TestStore<Sample> placeHost(GameTestHelper helper) {
        helper.setBlock(HOST, PikoBlocks.WIRELESS_CHARGER.get());
        TestStore<Sample> store = new TestStore<>(SAMPLE, 100, 0);
        BlockPos at = helper.absolutePos(HOST);
        helper.getLevel().setBlockEntity(new HostEntity(at, helper.getLevel().getBlockState(at), store));
        StorageNetworkManager.invalidate(helper.getLevel());
        return store;
    }

    static final class HostEntity extends WirelessChargerBlockEntity implements NetworkMember, ResourceStorageHost {
        private final TestStore<Sample> store;

        HostEntity(BlockPos pos, net.minecraft.world.level.block.state.BlockState state, TestStore<Sample> store) {
            super(pos, state);
            this.store = store;
        }

        @Override
        public Set<ResourceKey<NetworkRole>> networkRoles() {
            return Set.of(PikoNetworkRoles.RESOURCE_STORAGE);
        }

        @Override
        public List<ResourceStore<?>> resourceStores() {
            return List.of(store);
        }
    }

    @GameTest(template = "empty7")
    public static void addonResourcesGoThroughTheNetwork(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        placeHost(helper);
        helper.succeedWhen(() -> {
            NetworkStorage network = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.CABLE));
            helper.assertTrue(network != null && network.isActive(), "reseau alimente");
            helper.assertTrue(network.members(PikoNetworkRoles.RESOURCE_STORAGE).equals(List.of(helper.absolutePos(HOST))), "l'hote tient son role");
            helper.assertTrue(network.insertResource(SAMPLE, A, 40, false) == 40, "40 entrent");
            helper.assertTrue(network.resources(SAMPLE).equals(Map.of(A, 40L)), "contenu : " + network.resources(SAMPLE));
            helper.assertTrue(network.resourceAmount(SAMPLE, A) == 40, "40 de a");
            helper.assertTrue(network.extractResource(SAMPLE, A, 15, false) == 15, "15 sortent");
            helper.assertTrue(network.resourceUsed(SAMPLE) == 25 && network.resourceCapacity(SAMPLE) == 100,
                    "25 / 100 : " + network.resourceUsed(SAMPLE) + " / " + network.resourceCapacity(SAMPLE));
        });
    }

    @GameTest(template = "empty7")
    public static void offlineNetworkRefusesAddonResources(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        TestStore<Sample> store = placeHost(helper);
        store.put(A, 7);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        controller.getEnergy().setStored(0);
        helper.runAfterDelay(3, () -> {
            NetworkStorage network = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.CABLE));
            helper.assertFalse(network.isActive(), "hors ligne");
            helper.assertTrue(network.insertResource(SAMPLE, A, 5, false) == 0, "rien n'entre hors ligne");
            helper.assertTrue(network.extractResource(SAMPLE, A, 5, false) == 0, "rien ne sort hors ligne");
            helper.assertTrue(network.resources(SAMPLE).isEmpty(), "hors ligne, le contenu ne se lit pas");
            helper.succeed();
        });
    }

    @GameTest(template = "empty7")
    public static void networkWithoutHostHasNoAddonResources(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.succeedWhen(() -> {
            NetworkStorage network = helper.getLevel().getCapability(NetworkStorage.BLOCK, helper.absolutePos(StorageGameTests.CABLE));
            helper.assertTrue(network.isActive(), "reseau alimente");
            helper.assertTrue(network.resources(SAMPLE).isEmpty() && network.insertResource(SAMPLE, A, 5, false) == 0, "aucun stockage");
        });
    }
}
