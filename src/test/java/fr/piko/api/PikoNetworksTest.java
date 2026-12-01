package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.storage.PikoNetworks;
import org.junit.jupiter.api.Test;

/** Les crochets du reseau de stockage : Piko les installe une seule fois a sa construction. */
class PikoNetworksTest {
    @Test
    void secondInstallIsRefused() {
        assertTrue(PikoNetworks.isInstalled());
        assertThrows(IllegalStateException.class, () -> PikoNetworks.install((level, pos, state, joined) -> {}));
    }
}
