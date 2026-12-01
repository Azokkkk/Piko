package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.machine.MachineTier;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChamberMathTest {
    @Test
    void maxPowerDoublesByTier() {
        assertEquals(2_000, ChamberMath.maxPower(MachineTier.BASE));
        assertEquals(4_000, ChamberMath.maxPower(MachineTier.ADVANCED));
        assertEquals(8_000, ChamberMath.maxPower(MachineTier.ELITE));
        assertEquals(16_000, ChamberMath.maxPower(MachineTier.ULTIMATE));
    }

    @Test
    void capacityDoublesByTier() {
        assertEquals(200_000, ChamberMath.capacity(MachineTier.BASE));
        assertEquals(1_600_000, ChamberMath.capacity(MachineTier.ULTIMATE));
    }

    @Test
    void failureShrinksWithStability() {
        assertEquals(0.5, ChamberMath.mutationFailure(0.5, 0), 1e-9);
        assertEquals(0.3, ChamberMath.mutationFailure(0.5, 1), 1e-9);
        assertEquals(0.18, ChamberMath.mutationFailure(0.5, 2), 1e-9);
    }

    @Test
    void failureIsZeroAtFullChance() {
        assertEquals(0, ChamberMath.mutationFailure(1, 0), 1e-9);
        // une chance hors de 0..1 (pack de donnees) est ramenee dans les bornes
        assertEquals(1, ChamberMath.mutationFailure(-2, 0), 1e-9);
        assertEquals(0, ChamberMath.mutationFailure(3, 0), 1e-9);
    }

    @Test
    void resultQualityIsTheLowest() {
        assertEquals(60, ChamberMath.resultQuality(List.of(95, 60, 80)));
        assertEquals(0, ChamberMath.resultQuality(List.of()));
    }
}
