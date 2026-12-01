package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.NetworkRole;
import fr.pikofarm.PikoFarm;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les roles que les blocs de PikoFarm tiennent dans le reseau de Piko. */
public final class FarmRoles {
    public static final DeferredRegister<NetworkRole> ROLES = DeferredRegister.create(PikoRegistries.NETWORK_ROLE_KEY, PikoFarm.MOD_ID);

    public static final DeferredHolder<NetworkRole, NetworkRole> RESEARCH_COMPUTER = ROLES.register("research_computer", NetworkRole::new);
    public static final DeferredHolder<NetworkRole, NetworkRole> DNA_SERVER = ROLES.register("dna_server", NetworkRole::new);

    private FarmRoles() {}
}
