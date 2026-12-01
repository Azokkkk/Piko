package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class NetworkStoresTest {
    /** Un stockage d'essai : un compte par objet, une place, une priorite, et une preference fixee par le test. */
    static final class FakeStore implements ItemStore {
        final String name;
        final int priority;
        final long room;
        final Map<StackKey, Long> content = new LinkedHashMap<>();
        Map<StackKey, Integer> preferences = Map.of();

        FakeStore(String name, int priority, long room) {
            this.name = name;
            this.priority = priority;
            this.room = room;
        }

        FakeStore with(ItemStack stack, long count) {
            content.put(new StackKey(stack), count);
            return this;
        }

        long count(ItemStack stack) {
            return content.getOrDefault(new StackKey(stack), 0L);
        }

        long total() {
            return content.values().stream().mapToLong(Long::longValue).sum();
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public int preference(ItemStack stack) {
            Integer forced = preferences.get(new StackKey(stack));
            if (forced != null) {
                return forced;
            }
            return count(stack) > 0 ? PREFERRED : ANY;
        }

        @Override
        public int insert(ItemStack stack, int amount, boolean simulate) {
            int accepted = (int) Math.min(amount, room - total());
            if (!simulate && accepted > 0) {
                content.merge(new StackKey(stack), (long) accepted, Long::sum);
            }
            return Math.max(0, accepted);
        }

        @Override
        public int extract(ItemStack template, int amount, boolean simulate) {
            int taken = (int) Math.min(amount, count(template));
            if (!simulate && taken > 0) {
                content.merge(new StackKey(template), (long) -taken, Long::sum);
                content.values().removeIf(c -> c <= 0);
            }
            return taken;
        }

        @Override
        public void addCounts(Map<StackKey, Long> into) {
            content.forEach((key, count) -> into.merge(key, count, Long::sum));
        }
    }

    private static final ItemStack DIRT = new ItemStack(Items.DIRT);
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);

    private static NetworkStores stores(ItemStore... stores) {
        return new NetworkStores(new ArrayList<>(List.of(stores)), new ArrayList<>());
    }

    @Test
    void insertionGoesToTheHighestPriorityFirst() {
        FakeStore disk = new FakeStore("disque", 0, 1000);
        FakeStore drawer = new FakeStore("tiroir", 5, 100);
        NetworkStores network = stores(disk, drawer);
        assertEquals(150, network.insert(DIRT, 150, false));
        assertEquals(100, drawer.count(DIRT), "le tiroir (priorite 5) se remplit d'abord");
        assertEquals(50, disk.count(DIRT), "le reste va au disque");
    }

    @Test
    void atEqualPriorityTheStoreThatAlreadyHasTheItemComesFirst() {
        FakeStore empty = new FakeStore("vide", 0, 1000);
        FakeStore holder = new FakeStore("deja", 0, 1000).with(IRON, 3);
        NetworkStores network = stores(empty, holder);
        network.insert(IRON, 10, false);
        assertEquals(13, holder.count(IRON));
        assertEquals(0, empty.count(IRON));
    }

    @Test
    void aDedicatedStorePassesBeforeOneThatAlreadyHasTheItem() {
        FakeStore holder = new FakeStore("disque", 0, 1000).with(DIRT, 3);
        FakeStore bulk = new FakeStore("massif", 0, Long.MAX_VALUE);
        bulk.preferences = Map.of(new StackKey(DIRT), ItemStore.DEDICATED, new StackKey(IRON), ItemStore.REFUSED);
        NetworkStores network = stores(holder, bulk);
        network.insert(DIRT, 10, false);
        assertEquals(10, bulk.count(DIRT));
        network.insert(IRON, 10, false);
        assertEquals(0, bulk.count(IRON), "le disque massif refuse un autre objet");
        assertEquals(10, holder.count(IRON));
    }

    @Test
    void aHigherPriorityWinsOverADedicatedStore() {
        FakeStore bulk = new FakeStore("massif", 0, Long.MAX_VALUE);
        bulk.preferences = Map.of(new StackKey(DIRT), ItemStore.DEDICATED);
        FakeStore drawer = new FakeStore("tiroir", 1, 1000);
        stores(bulk, drawer).insert(DIRT, 10, false);
        assertEquals(10, drawer.count(DIRT));
    }

    @Test
    void extractionStartsWithTheLowestPriority() {
        FakeStore disk = new FakeStore("disque", 0, 1000).with(IRON, 10);
        FakeStore drawer = new FakeStore("tiroir", 5, 1000).with(IRON, 10);
        FakeStore low = new FakeStore("bas", -3, 1000).with(IRON, 4);
        NetworkStores network = stores(drawer, disk, low);
        assertEquals(8, network.extract(IRON, 8, false));
        assertEquals(0, low.count(IRON), "d'abord la priorite -3");
        assertEquals(6, disk.count(IRON), "puis la priorite 0");
        assertEquals(10, drawer.count(IRON), "le tiroir n'est pas touche");
    }

    @Test
    void simulationChangesNothing() {
        FakeStore disk = new FakeStore("disque", 0, 100).with(IRON, 10);
        NetworkStores network = stores(disk);
        assertEquals(90, network.insert(DIRT, 200, true));
        assertEquals(10, network.extract(IRON, 50, true));
        assertEquals(10, disk.total());
    }

    @Test
    void countsMergeAllStores() {
        NetworkStores network = stores(new FakeStore("a", 0, 100).with(IRON, 10), new FakeStore("b", 9, 100).with(IRON, 5).with(DIRT, 1));
        Map<StackKey, Long> counts = network.counts();
        assertEquals(15L, counts.get(new StackKey(IRON)));
        assertEquals(1L, counts.get(new StackKey(DIRT)));
    }

    @Test
    void equalPrioritiesKeepTheNetworkOrder() {
        FakeStore first = new FakeStore("premier", 0, 10);
        FakeStore second = new FakeStore("second", 0, 10);
        stores(first, second).insert(DIRT, 15, false);
        assertEquals(10, first.count(DIRT));
        assertEquals(5, second.count(DIRT));
    }
}
