package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ChargeShareTest {
    @Test
    void aSmallDemandLeavesTheRestToTheOthers() {
        assertArrayEquals(new long[] {30, 70}, ChargeShare.split(100, new long[] {30, 100}));
    }

    @Test
    void equalDemandsShareEqually() {
        assertArrayEquals(new long[] {50, 50}, ChargeShare.split(100, new long[] {100, 100}));
    }

    @Test
    void demandsBelowTheBudgetAreAllServed() {
        assertArrayEquals(new long[] {10, 10}, ChargeShare.split(100, new long[] {10, 10}));
    }

    @Test
    void anUnevenBudgetIsSpentWithoutLeavingAnyoneBehind() {
        long[] shares = ChargeShare.split(10, new long[] {7, 7, 7});
        assertEquals(10, Arrays.stream(shares).sum());
        for (long share : shares) {
            assertTrue(share >= 3 && share <= 7, "part " + share);
        }
    }

    @Test
    void noBudgetOrNoDemandGivesNothing() {
        assertArrayEquals(new long[] {0, 0}, ChargeShare.split(0, new long[] {5, 5}));
        assertArrayEquals(new long[] {0, 0}, ChargeShare.split(100, new long[] {0, 0}));
        assertArrayEquals(new long[0], ChargeShare.split(100, new long[0]));
    }

    @Test
    void theLossIsPaidOnTop() {
        assertEquals(10_000, ChargeShare.givable(11_000, 10));
        assertEquals(11_000, ChargeShare.cost(10_000, 10));
        assertEquals(6, ChargeShare.cost(5, 10));
        assertEquals(0, ChargeShare.cost(0, 10));
        assertEquals(1_234, ChargeShare.givable(1_234, 0));
    }

    @Test
    void whatCanBeGivenIsAlwaysPaidFor() {
        for (int loss : new int[] {0, 1, 10, 33, 100}) {
            for (long available = 0; available <= 5_000; available++) {
                long given = ChargeShare.givable(available, loss);
                assertTrue(ChargeShare.cost(given, loss) <= available, available + " FE, perte " + loss + " %");
                assertTrue(ChargeShare.cost(given + 1, loss) > available, "on donne le plus possible : " + available + " FE, perte " + loss + " %");
            }
        }
    }
}
