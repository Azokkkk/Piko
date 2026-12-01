package fr.piko.storage;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les roles de Piko dans le registre {@code piko:network_role} ({@link PikoNetworkRoles}). */
public final class NetworkRoles {
    public static final DeferredRegister<NetworkRole> ROLES = DeferredRegister.create(PikoRegistries.NETWORK_ROLE_KEY, Piko.MOD_ID);

    static {
        for (ResourceKey<NetworkRole> key : java.util.List.of(PikoNetworkRoles.CONTROLLER, PikoNetworkRoles.DRIVE, PikoNetworkRoles.CRAFTING_CPU,
                PikoNetworkRoles.PATTERN_HOLDER, PikoNetworkRoles.INVENTORY_INTERFACE, PikoNetworkRoles.ACCESS_POINT,
                PikoNetworkRoles.RESOURCE_STORAGE)) {
            ROLES.register(key.location().getPath(), NetworkRole::new);
        }
    }

    private NetworkRoles() {}
}
