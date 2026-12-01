package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Ce qu'un passage de l'importateur ou de l'exportateur deplace suit la table des machines. */
class TransferSpeedTest {
    @Test
    void amountsFollowTheMachineTable() {
        int[] items = {16, 24, 32, 44, 56, 72, 92, 120, 160};
        for (int cards = 0; cards <= 8; cards++) {
            assertEquals(items[cards], TransferSpeed.amount(16, cards), cards + " carte(s), objets");
        }
        int[] millibuckets = {1_000, 1_500, 2_000, 2_750, 3_500, 4_500, 5_750, 7_500, 10_000};
        for (int cards = 0; cards <= 8; cards++) {
            assertEquals(millibuckets[cards], TransferSpeed.amount(1_000, cards), cards + " carte(s), mB");
        }
        assertEquals(10, TransferSpeed.amount(1, 8), "un objet qui ne s'empile pas : 10 avec 8 cartes");
        assertEquals(160, TransferSpeed.amount(16, 12), "8 cartes au plus");
        assertEquals(2, TransferSpeed.amount(1, 1), "1,5 s'arrondit a 2");
        assertEquals(16, TransferSpeed.amount(16, -1), "jamais moins que sans carte");
        assertEquals(8, TransferSpeed.MAX_CARDS);
    }
}
