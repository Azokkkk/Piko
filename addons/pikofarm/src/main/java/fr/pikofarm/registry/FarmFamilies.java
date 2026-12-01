package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineFamily;
import fr.pikofarm.PikoFarm;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmFamilies {
    public static final DeferredRegister<MachineFamily> FAMILIES = DeferredRegister.create(PikoRegistries.MACHINE_FAMILY_KEY, PikoFarm.MOD_ID);

    /** Le magenta de la genetique : il habille les machines de PikoFarm et allume leurs modules. */
    public static final DeferredHolder<MachineFamily, MachineFamily> GENETICS = FAMILIES.register("genetics",
            () -> new MachineFamily(0xE24FA6, 0xFF9AD2, 0x8F1F63));

    private FarmFamilies() {}
}
