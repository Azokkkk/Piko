package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.module.MachineModule;
import fr.pikofarm.PikoFarm;
import java.util.Optional;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Le module de PikoFarm pour l'API : la baie a modules, une par machine qui en prend ; ses cases portent les modules. */
public final class FarmModules {
    public static final DeferredRegister<MachineModule> MODULES = DeferredRegister.create(PikoRegistries.MACHINE_MODULE_KEY, PikoFarm.MOD_ID);

    /** La baie a modules : une par machine de PikoFarm ; ce qu'elle porte fait l'effet (ModuleBayBlockEntity). */
    public static final DeferredHolder<MachineModule, MachineModule> BAY = MODULES.register("module_bay",
            () -> new MachineModule(1, false, Optional.of(FarmTags.Blocks.MODULE_HOSTS)));

    private FarmModules() {}
}
