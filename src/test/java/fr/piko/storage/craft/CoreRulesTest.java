package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.storage.CpuLogic;
import org.junit.jupiter.api.Test;

class CoreRulesTest {
    @Test
    void parallelismIsOnePlusCoprocessors() {
        assertEquals(1, CoreRules.parallelism(0));
        assertEquals(3, CoreRules.parallelism(2));
    }

    @Test
    void drainGrowsWithCoprocessors() {
        assertEquals(10, CoreRules.drainPerTick(0));
        assertEquals(14, CoreRules.drainPerTick(2));
    }

    @Test
    void operationsAreLimitedByEnergy() {
        assertEquals(3, CoreRules.operations(2, 1_000));
        assertEquals(2, CoreRules.operations(2, 45));
        assertEquals(0, CoreRules.operations(2, 19));
    }

    @Test
    void operationsAreNeverNegative() {
        assertEquals(0, CoreRules.operations(2, -50));
        assertEquals(0, CoreRules.operations(0, 0));
    }

    @Test
    void minimumEnergyCoversOnePassAndOneOperation() {
        assertEquals(70, CoreRules.minimumEnergy(0));
        assertEquals(90, CoreRules.minimumEnergy(2));
    }

    @Test
    void thePassPeriodIsTheDispatchPeriodOfTheUnits() {
        assertEquals(CpuLogic.DISPATCH_TICKS, CoreRules.PASS_TICKS, "la classe pure recopie la periode de CpuLogic : elles doivent rester egales");
    }
}
