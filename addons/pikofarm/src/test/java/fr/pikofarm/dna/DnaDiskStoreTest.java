package fr.pikofarm.dna;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

class DnaDiskStoreTest {
    private final ItemStack[] slot = {new ItemStack(FarmItems.DNA_DISK_64.get())};
    private final List<Dna> ejected = new ArrayList<>();
    private int writes;
    private boolean shared = true;
    private final DnaDiskStore store = new DnaDiskStore(() -> slot[0], stack -> {
        slot[0] = stack;
        writes++;
    }, ejected::add, () -> true, () -> shared, resource -> false);

    private static Dna dna(String name, int quality) {
        return new Dna(PikoFarm.id(name), quality);
    }

    @Test
    void oneEntryPerResource() {
        assertEquals(1, store.insert(dna("iron", 50), 5, false));
        assertEquals(1, store.insert(dna("gold", 40), 1, false));
        assertEquals(Map.of(dna("iron", 50), 1L, dna("gold", 40), 1L), store.contents());
        assertEquals(2, store.used());
        assertEquals(64, store.capacity());
        assertEquals(List.of(dna("iron", 50), dna("gold", 40)), DnaDiskItem.contents(slot[0]).entries());
    }

    @Test
    void betterQualityReplacesAndEjectsOld() {
        store.insert(dna("iron", 50), 1, false);
        assertEquals(1, store.insert(dna("iron", 62), 1, false));
        assertEquals(Map.of(dna("iron", 62), 1L), store.contents());
        assertEquals(List.of(dna("iron", 50)), ejected);
    }

    @Test
    void worseQualityIsRefused() {
        store.insert(dna("iron", 62), 1, false);
        assertEquals(0, store.insert(dna("iron", 62), 1, false));
        assertEquals(0, store.insert(dna("iron", 40), 1, false));
        assertEquals(Map.of(dna("iron", 62), 1L), store.contents());
        assertTrue(ejected.isEmpty());
    }

    @Test
    void fullDiskRefusesNewResource() {
        for (int i = 0; i < 64; i++) {
            assertEquals(1, store.insert(dna("m" + i, 50), 1, false));
        }
        assertEquals(0, store.insert(dna("extra", 50), 1, false));
        // une meilleure copie d'une ressource deja rangee entre encore
        assertEquals(1, store.insert(dna("m3", 60), 1, false));
        assertEquals(64, store.used());
    }

    @Test
    void simulateChangesNothing() {
        assertEquals(1, store.insert(dna("iron", 50), 1, true));
        assertEquals(0, store.used());
        assertEquals(0, writes);
        store.insert(dna("iron", 50), 1, false);
        assertEquals(1, store.extract(dna("iron", 50), 1, true));
        assertEquals(1, store.used());
        assertEquals(1, store.extract(dna("iron", 50), 3, false));
        assertEquals(0, store.used());
        assertEquals(0, store.extract(dna("iron", 50), 1, false));
    }

    @Test
    void extractNeedsTheSameQuality() {
        store.insert(dna("iron", 50), 1, false);
        assertEquals(0, store.extract(dna("iron", 49), 1, false));
        assertEquals(1, store.used());
    }

    @Test
    void notSharedHidesAndRefuses() {
        store.insert(dna("iron", 50), 1, false);
        shared = false;
        assertTrue(store.contents().isEmpty());
        assertEquals(0, store.capacity());
        assertEquals(0, store.insert(dna("gold", 50), 1, false));
        assertEquals(0, store.extract(dna("iron", 50), 1, false));
        shared = true;
        assertEquals(1, store.used());
    }

    @Test
    void brokenDiskComponentIsIgnored() {
        DnaDiskStore broken = new DnaDiskStore(() -> {
            throw new IllegalStateException("disque casse");
        }, stack -> {}, dna -> {}, () -> true, () -> true, resource -> false);
        assertEquals(0, broken.insert(dna("iron", 50), 1, false));
        assertEquals(0, broken.extract(dna("iron", 50), 1, false));
        assertTrue(broken.contents().isEmpty());
        assertEquals(0, broken.used());
        assertEquals(0, broken.capacity());
    }

    @Test
    void emptySlotHoldsNothing() {
        slot[0] = ItemStack.EMPTY;
        assertEquals(0, store.insert(dna("iron", 50), 1, false));
        assertEquals(0, store.capacity());
    }

    @Test
    void qualityOutsideRangeIsRejected() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> dna("iron", 101));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> dna("iron", -1));
    }
}
