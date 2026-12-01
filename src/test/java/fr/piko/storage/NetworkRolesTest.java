package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Les roles des blocs du reseau : un registre ouvert aux addons, et le classement du graphe qui le suit. */
class NetworkRolesTest {
    @Test
    void byRoleKeepsMemberOrder() {
        BlockPos a = new BlockPos(0, 0, 0);
        BlockPos b = new BlockPos(1, 0, 0);
        BlockPos c = new BlockPos(2, 0, 0);
        BlockPos d = new BlockPos(3, 0, 0);
        ResourceKey<NetworkRole> unknown = PikoNetworkRoles.key(ResourceLocation.fromNamespaceAndPath("test", "inconnu"));
        Map<BlockPos, Set<ResourceKey<NetworkRole>>> roles = Map.of(
                a, Set.of(PikoNetworkRoles.DRIVE),
                b, Set.of(PikoNetworkRoles.CRAFTING_CPU, PikoNetworkRoles.PATTERN_HOLDER),
                c, Set.of(),
                d, Set.of(PikoNetworkRoles.DRIVE, unknown));
        Map<ResourceKey<NetworkRole>, List<BlockPos>> byRole = StorageNetworkManager.byRole(List.of(a, b, c, d), roles::get,
                key -> !key.equals(unknown));
        assertEquals(Map.of(PikoNetworkRoles.DRIVE, List.of(a, d), PikoNetworkRoles.CRAFTING_CPU, List.of(b),
                PikoNetworkRoles.PATTERN_HOLDER, List.of(b)), byRole);
    }

    @Test
    void pikoRolesAreRegistered() {
        for (ResourceKey<NetworkRole> key : List.of(PikoNetworkRoles.CONTROLLER, PikoNetworkRoles.DRIVE, PikoNetworkRoles.CRAFTING_CPU,
                PikoNetworkRoles.PATTERN_HOLDER, PikoNetworkRoles.INVENTORY_INTERFACE, PikoNetworkRoles.ACCESS_POINT, PikoNetworkRoles.RESOURCE_STORAGE)) {
            assertTrue(PikoRegistries.NETWORK_ROLES.containsKey(key), key.location().toString());
        }
        assertEquals(7, PikoRegistries.NETWORK_ROLES.keySet().stream().filter(k -> k.getNamespace().equals("piko")).count());
    }

    @Test
    void pikoRolesNeedPikoBlockEntities() {
        Object addonBlockEntity = new Object();
        for (ResourceKey<NetworkRole> key : List.of(PikoNetworkRoles.CONTROLLER, PikoNetworkRoles.DRIVE, PikoNetworkRoles.CRAFTING_CPU,
                PikoNetworkRoles.PATTERN_HOLDER, PikoNetworkRoles.INVENTORY_INTERFACE, PikoNetworkRoles.ACCESS_POINT)) {
            assertFalse(StorageNetworkManager.holds(key, addonBlockEntity), key.location().toString());
        }
        assertTrue(StorageNetworkManager.holds(PikoNetworkRoles.key(ResourceLocation.fromNamespaceAndPath("pikofarm", "dna_server")), addonBlockEntity));
        assertFalse(StorageNetworkManager.holds(PikoNetworkRoles.RESOURCE_STORAGE, addonBlockEntity), "un stockage doit etre un hote");
        fr.piko.api.storage.ResourceStorageHost host = List::of;
        assertTrue(StorageNetworkManager.holds(PikoNetworkRoles.RESOURCE_STORAGE, host));
    }
}
