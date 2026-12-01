package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.storage.StackKey;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.junit.jupiter.api.Test;

class ExternalInventoryTest {
    /** Un tiroir : une seule case, qui garde des milliers d'objets mais n'en rend qu'une pile par appel. */
    static final class Drawer implements IItemHandler {
        ItemStack stored;
        final int capacity;

        Drawer(ItemStack stored, int capacity) {
            this.stored = stored;
            this.capacity = capacity;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return stored;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, stack)) {
                return stack;
            }
            int fits = Math.min(stack.getCount(), capacity - stored.getCount());
            if (!simulate && fits > 0) {
                stored = stack.copyWithCount(stored.getCount() + fits);
            }
            return stack.copyWithCount(stack.getCount() - fits);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int taken = Math.min(Math.min(amount, stored.getMaxStackSize()), stored.getCount());
            if (taken <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack out = stored.copyWithCount(taken);
            if (!simulate) {
                stored = stored.getCount() == taken ? ItemStack.EMPTY : stored.copyWithCount(stored.getCount() - taken);
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return capacity;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    @Test
    void readGroupsItemsOfAllSlots() {
        ItemStackHandler chest = new ItemStackHandler(27);
        chest.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 40));
        chest.setStackInSlot(5, new ItemStack(Items.IRON_INGOT, 30));
        chest.setStackInSlot(7, new ItemStack(Items.GOLD_INGOT, 3));
        Map<StackKey, Long> counts = ExternalInventory.read(chest, stack -> true);
        assertEquals(70L, counts.get(new StackKey(new ItemStack(Items.IRON_INGOT))));
        assertEquals(3L, counts.get(new StackKey(new ItemStack(Items.GOLD_INGOT))));
        assertEquals(2, counts.size());
    }

    @Test
    void readHidesWhatTheFilterRefuses() {
        ItemStackHandler chest = new ItemStackHandler(3);
        chest.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 4));
        chest.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 4));
        Map<StackKey, Long> counts = ExternalInventory.read(chest, stack -> stack.is(Items.IRON_INGOT));
        assertEquals(Map.of(new StackKey(new ItemStack(Items.IRON_INGOT)), 4L), counts);
    }

    @Test
    void readStopsAtTheSlotCap() {
        ItemStackHandler huge = new ItemStackHandler(ExternalInventory.MAX_SLOTS + 100);
        huge.setStackInSlot(ExternalInventory.MAX_SLOTS - 1, new ItemStack(Items.DIRT, 1));
        huge.setStackInSlot(ExternalInventory.MAX_SLOTS + 50, new ItemStack(Items.STONE, 1));
        Map<StackKey, Long> counts = ExternalInventory.read(huge, stack -> true);
        assertTrue(counts.containsKey(new StackKey(new ItemStack(Items.DIRT))), "la derniere case lue");
        assertFalse(counts.containsKey(new StackKey(new ItemStack(Items.STONE))), "au-dela du plafond, rien n'est lu");
    }

    @Test
    void insertFillsMatchingSlotsBeforeEmptyOnes() {
        ItemStackHandler chest = new ItemStackHandler(3);
        chest.setStackInSlot(2, new ItemStack(Items.IRON_INGOT, 60));
        assertEquals(10, ExternalInventory.insert(chest, new ItemStack(Items.IRON_INGOT), 10, false));
        assertEquals(64, chest.getStackInSlot(2).getCount());
        assertEquals(6, chest.getStackInSlot(0).getCount(), "le reste va dans la premiere case vide");
    }

    @Test
    void insertSimulationChangesNothing() {
        ItemStackHandler chest = new ItemStackHandler(2);
        assertEquals(128, ExternalInventory.insert(chest, new ItemStack(Items.IRON_INGOT), 200, true));
        assertTrue(chest.getStackInSlot(0).isEmpty() && chest.getStackInSlot(1).isEmpty());
    }

    @Test
    void insertNeverGoesBeyondTheSlotCap() {
        ItemStackHandler huge = new ItemStackHandler(ExternalInventory.MAX_SLOTS + 10);
        for (int slot = 0; slot < ExternalInventory.MAX_SLOTS; slot++) {
            huge.setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        }
        assertEquals(0, ExternalInventory.insert(huge, new ItemStack(Items.DIRT), 5, false), "des cases qu'on ne lirait pas ne recoivent rien");
        assertTrue(huge.getStackInSlot(ExternalInventory.MAX_SLOTS).isEmpty());
    }

    @Test
    void extractTakesFromSeveralSlots() {
        ItemStackHandler chest = new ItemStackHandler(4);
        chest.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 20));
        chest.setStackInSlot(3, new ItemStack(Items.IRON_INGOT, 30));
        chest.setStackInSlot(2, new ItemStack(Items.GOLD_INGOT, 30));
        assertEquals(45, ExternalInventory.extract(chest, new ItemStack(Items.IRON_INGOT), 45, false));
        assertTrue(chest.getStackInSlot(1).isEmpty());
        assertEquals(5, chest.getStackInSlot(3).getCount());
        assertEquals(30, chest.getStackInSlot(2).getCount(), "l'or ne bouge pas");
    }

    @Test
    void extractKeepsAskingADrawerThatGivesOneStackAtATime() {
        Drawer drawer = new Drawer(new ItemStack(Items.COBBLESTONE, 1_000), 10_000);
        assertEquals(300, ExternalInventory.extract(drawer, new ItemStack(Items.COBBLESTONE), 300, false));
        assertEquals(700, drawer.stored.getCount());
    }

    @Test
    void extractSimulationChangesNothing() {
        Drawer drawer = new Drawer(new ItemStack(Items.COBBLESTONE, 1_000), 10_000);
        int simulated = ExternalInventory.extract(drawer, new ItemStack(Items.COBBLESTONE), 300, true);
        assertTrue(simulated > 0 && simulated <= 300);
        assertEquals(1_000, drawer.stored.getCount());
    }

    @Test
    void extractNeverReturnsAnotherItem() {
        ItemStackHandler chest = new ItemStackHandler(1);
        chest.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 10));
        assertEquals(0, ExternalInventory.extract(chest, new ItemStack(Items.IRON_INGOT), 10, false));
        assertEquals(10, chest.getStackInSlot(0).getCount());
    }

    @Test
    void insertIntoADrawerGoesAboveTheStackSize() {
        Drawer drawer = new Drawer(new ItemStack(Items.COBBLESTONE, 100), 10_000);
        assertEquals(500, ExternalInventory.insert(drawer, new ItemStack(Items.COBBLESTONE), 500, false));
        assertEquals(600, drawer.stored.getCount());
    }
}
