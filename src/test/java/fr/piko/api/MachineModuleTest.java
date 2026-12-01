package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.module.MachineModule;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Le registre des modules de machine et la definition d'un module. */
class MachineModuleTest {
    @Test
    void rejectsZeroMax() {
        assertThrows(IllegalArgumentException.class, () -> new MachineModule(0, false, Optional.empty()));
    }

    @Test
    void registryIsSynced() {
        assertTrue(PikoRegistries.MACHINE_MODULES.doesSync());
        assertEquals("piko:machine_module", PikoRegistries.MACHINE_MODULE_KEY.location().toString());
    }
}
