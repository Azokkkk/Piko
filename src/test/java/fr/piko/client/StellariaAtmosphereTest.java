package fr.piko.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.client.stellaria.StellariaAtmosphereClient;
import fr.piko.stellaria.StellariaAtmosphere;
import fr.piko.stellaria.StellariaBiomes;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StellariaAtmosphereTest {
    @Test
    void approachHalvesTheGapIn1_5Seconds() {
        var a = StellariaAtmosphere.approach(new StellariaAtmosphere(0xFFFFFF, 1f), new StellariaAtmosphere(0x000000, 0f), 1.5f);
        assertEquals(0.5f, a.fogScale(), 0.02f);
        assertEquals(0x7F, (a.skyTint() >> 16) & 0xFF, 2);
    }

    @Test
    void approachReachesTheTargetEventually() {
        var target = StellariaAtmosphere.of(StellariaBiomes.VOID_THICKET);
        var state = StellariaAtmosphere.NEUTRAL;
        for (int tick = 0; tick < 20 * 60; tick++) {
            state = StellariaAtmosphere.approach(state, target, 0.05f);
        }
        assertEquals(target.skyTint(), state.skyTint());
        assertEquals(target.fogScale(), state.fogScale(), 0.001f);
    }

    @Test
    void tableCoversAllTenBiomes() {
        assertEquals(Set.copyOf(StellariaBiomes.ALL), StellariaAtmosphere.TABLE.keySet());
    }

    @Test
    void tableValues() {
        assertEquals(new StellariaAtmosphere(0x4A3A6A, 0.35f), StellariaAtmosphere.of(StellariaBiomes.VOID_THICKET));
        assertEquals(StellariaAtmosphere.NEUTRAL, StellariaAtmosphere.of(StellariaBiomes.STELLAR_MEADOWS));
    }

    @Test
    void atmosphereResetsOutsideStellaria() {
        var dark = new StellariaAtmosphere(0x4A3A6A, 0.35f);
        assertEquals(StellariaAtmosphere.NEUTRAL, StellariaAtmosphereClient.nextState(dark, false, StellariaBiomes.VOID_THICKET, 0.05f));
    }

    @Test
    void atmosphereMovesTowardTheBiomeInsideStellaria() {
        var next = StellariaAtmosphereClient.nextState(StellariaAtmosphere.NEUTRAL, true, StellariaBiomes.VOID_THICKET, 0.05f);
        assertEquals(true, next.fogScale() < 1f);
    }
}
