package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.energy.PikoEnergyBlocks;
import fr.piko.cable.CableBlock;
import fr.piko.registry.PikoBlocks;
import org.junit.jupiter.api.Test;

/** La fabrique des blocs d'energie et de tuyaux : Piko l'installe une seule fois, a sa construction. */
class PikoEnergyBlocksTest {
    @Test
    void refusesBeforeInstall() {
        // Piko est deja construit dans les tests : la fabrique est la, et une seconde installation est refusee
        assertTrue(PikoEnergyBlocks.isInstalled());
        assertThrows(IllegalStateException.class, () -> PikoEnergyBlocks.install(null));
    }

    @Test
    void pikoCablesComeFromTheFactory() {
        assertTrue(PikoBlocks.COPPER_CABLE.get() instanceof CableBlock);
    }
}
