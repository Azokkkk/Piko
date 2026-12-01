package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.machine.MachineTier;
import org.junit.jupiter.api.Test;

/** Le sequenceur : plafond et gain de purification par palier, rates, couts en donnees. */
class SequencerMathTest {
    private static final double EPS = 1e-9;

    @Test
    void sequencerCapsByTier() {
        assertEquals(90, SequencerMath.cap(MachineTier.BASE));
        assertEquals(95, SequencerMath.cap(MachineTier.ADVANCED));
        assertEquals(100, SequencerMath.cap(MachineTier.ELITE));
        assertEquals(100, SequencerMath.cap(MachineTier.ULTIMATE));
        assertEquals(10, SequencerMath.gain(MachineTier.BASE));
        assertEquals(10, SequencerMath.gain(MachineTier.ELITE));
        assertEquals(20, SequencerMath.gain(MachineTier.ULTIMATE));
    }

    @Test
    void purifiedQualityStopsAtTheCap() {
        assertEquals(90, SequencerMath.purified(85, MachineTier.BASE));
        assertEquals(60, SequencerMath.purified(50, MachineTier.BASE));
        assertEquals(100, SequencerMath.purified(90, MachineTier.ULTIMATE));
    }

    @Test
    void sequencerFailureShrinksWithModules() {
        assertEquals(0.10, SequencerMath.failure(0), EPS);
        assertEquals(0.06, SequencerMath.failure(1), EPS);
        assertEquals(0.036, SequencerMath.failure(2), EPS);
        assertEquals(0.036, SequencerMath.failure(3), EPS);
    }

    @Test
    void dataCosts() {
        assertEquals(100, SequencerMath.cost(SequencerMath.Operation.PURIFY, false));
        assertEquals(200, SequencerMath.cost(SequencerMath.Operation.OPTIMISE, false));
        assertEquals(200, SequencerMath.cost(SequencerMath.Operation.STABILISE, false));
        assertEquals(50, SequencerMath.cost(SequencerMath.Operation.COPY, false));
        assertEquals(500, SequencerMath.cost(SequencerMath.Operation.COPY, true));
    }

    @Test
    void operationsCycle() {
        assertEquals(SequencerMath.Operation.OPTIMISE, SequencerMath.Operation.PURIFY.next());
        assertEquals(SequencerMath.Operation.PURIFY, SequencerMath.Operation.COPY.next());
    }
}
