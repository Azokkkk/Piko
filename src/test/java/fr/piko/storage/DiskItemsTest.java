package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class DiskItemsTest {
    @Test
    void insertRespectsCapacity() {
        DiskItems items = new DiskItems();
        assertEquals(64, items.insert(new ItemStack(Items.DIAMOND), 64, 100, false));
        assertEquals(36, items.insert(new ItemStack(Items.DIAMOND), 64, 100, false));
        assertEquals(100, items.total());
    }

    @Test
    void simulateChangesNothing() {
        DiskItems items = new DiskItems();
        assertEquals(10, items.insert(new ItemStack(Items.DIAMOND), 10, 100, true));
        assertEquals(0, items.total());
        assertEquals(0, items.types());
    }

    @Test
    void sameItemsMergeIntoOneEntry() {
        DiskItems items = new DiskItems();
        items.insert(new ItemStack(Items.DIAMOND), 10, 1000, false);
        items.insert(new ItemStack(Items.DIAMOND), 5, 1000, false);
        assertEquals(1, items.types());
        assertEquals(15, items.count(new ItemStack(Items.DIAMOND)));
    }

    @Test
    void noTypeLimit() {
        DiskItems items = new DiskItems();
        int inserted = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            items.insert(new ItemStack(item), 1, 100_000, false);
            if (++inserted == 500) {
                break;
            }
        }
        assertEquals(500, items.types());
        assertEquals(500, items.total());
    }

    @Test
    void extractPartiallyThenRemovesEmptyEntry() {
        DiskItems items = new DiskItems();
        items.insert(new ItemStack(Items.IRON_INGOT), 20, 1000, false);
        assertEquals(15, items.extract(new ItemStack(Items.IRON_INGOT), 15, false));
        assertEquals(5, items.count(new ItemStack(Items.IRON_INGOT)));
        assertEquals(5, items.extract(new ItemStack(Items.IRON_INGOT), 64, false));
        assertTrue(items.list().isEmpty());
        assertEquals(0, items.total());
    }

    @Test
    void loadMergesDuplicatesAndSkipsEmpty() {
        DiskItems items = new DiskItems();
        items.load(List.of(new StoredItem(new ItemStack(Items.DIAMOND), 3), new StoredItem(new ItemStack(Items.DIAMOND), 4),
                new StoredItem(new ItemStack(Items.DIRT), 0)));
        assertEquals(1, items.types());
        assertEquals(7, items.total());
    }

    @Test
    void storedItemEqualityIgnoresStackIdentity() {
        assertEquals(new StoredItem(new ItemStack(Items.DIAMOND), 3), new StoredItem(new ItemStack(Items.DIAMOND), 3));
    }
}
