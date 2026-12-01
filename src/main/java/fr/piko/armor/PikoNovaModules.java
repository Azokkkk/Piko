package fr.piko.armor;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.nova.NovaModule;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les modules Nova de Piko dans le registre de l'API, dans l'ordre de l'enumeration (celui des ecrans et du HUD). */
public final class PikoNovaModules {
    public static final DeferredRegister<NovaModule> MODULES = DeferredRegister.create(PikoRegistries.NOVA_MODULE_KEY, Piko.MOD_ID);

    static {
        for (ModuleType type : ModuleType.values()) {
            MODULES.register(type.id(), type::toModule);
        }
    }

    private PikoNovaModules() {}
}
