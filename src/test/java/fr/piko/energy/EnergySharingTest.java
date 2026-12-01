package fr.piko.energy;

import fr.piko.api.energy.EnergyBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class EnergySharingTest {
    private static EnergyBuffer buffer(int capacity) {
        return new EnergyBuffer(capacity, capacity, capacity, () -> {});
    }

    @Test
    void evenSplitGivesEachTheSameShare() {
        EnergyBuffer a = buffer(1000), b = buffer(1000), c = buffer(1000);
        int sent = EnergyHelper.shareEvenly(List.of(new EnergyHelper.Target(a), new EnergyHelper.Target(b), new EnergyHelper.Target(c)), 300);
        assertEquals(300, sent);
        assertEquals(100, a.getEnergyStored());
        assertEquals(100, b.getEnergyStored());
        assertEquals(100, c.getEnergyStored());
    }

    @Test
    void whatOneRefusesGoesToTheOthers() {
        EnergyBuffer small = buffer(10), big = buffer(1000);
        int sent = EnergyHelper.shareEvenly(List.of(new EnergyHelper.Target(small), new EnergyHelper.Target(big)), 300);
        assertEquals(300, sent);
        assertEquals(10, small.getEnergyStored());
        assertEquals(290, big.getEnergyStored());
    }

    @Test
    void limitsAndRemaindersAreKept() {
        EnergyBuffer a = buffer(1000), b = buffer(1000);
        int sent = EnergyHelper.shareEvenly(List.of(new EnergyHelper.Target(a, 3), new EnergyHelper.Target(b)), 11);
        assertEquals(11, sent);
        assertEquals(3, a.getEnergyStored());
        assertEquals(8, b.getEnergyStored());
        assertEquals(0, EnergyHelper.shareEvenly(List.of(), 50), "personne a servir : rien ne part");
    }

    @Test
    void balanceStopsAtTheSameFill() {
        // 60 % et 20 % de deux reserves de 1 000 : 200 FE les mettent a 40 %
        assertEquals(200, PikoEnergyStore.balanceAmount(600, 1000, 200, 1000));
        assertEquals(0, PikoEnergyStore.balanceAmount(200, 1000, 600, 1000), "jamais de la moins pleine vers la plus pleine");
        assertEquals(0, PikoEnergyStore.balanceAmount(500, 1000, 500, 1000));
        // capacites differentes : une petite pleine (100/100) et une grande vide (0/300) finissent a 25 %
        assertEquals(75, PikoEnergyStore.balanceAmount(100, 100, 0, 300));
    }

    @Test
    void balanceNeverBouncesBack() {
        long a = 777, b = 123;
        long ca = 1000, cb = 3000;
        long x = PikoEnergyStore.balanceAmount(a, ca, b, cb);
        a -= x;
        b += x;
        assertEquals(0, PikoEnergyStore.balanceAmount(b, cb, a, ca), "apres l'equilibre, rien ne repart dans l'autre sens");
        assertTrue(PikoEnergyStore.balanceAmount(a, ca, b, cb) <= 1, "au plus l'arrondi");
    }

    @Test
    void balanceWorksWithHugeNetworks() {
        long disks = 100L * 2_048_000_000L;
        assertEquals(disks / 2, PikoEnergyStore.balanceAmount(disks, disks, 0, disks));
        assertEquals(0, PikoEnergyStore.balanceAmount(0, disks, disks, disks));
    }
}
