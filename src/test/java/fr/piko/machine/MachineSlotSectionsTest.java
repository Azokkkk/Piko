package fr.piko.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.junit.jupiter.api.Test;

/** Les cases d'une machine sauvegardees par section nommee : aller-retour, lecture de l'ancien format positionnel, section inconnue gardee. */
class MachineSlotSectionsTest {
    private static final HolderLookup.Provider REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    /** Une pile differente par case : un objet et un nombre qui dependent du rang. */
    private static NonNullList<ItemStack> filled(MachineKind kind) {
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item.getDefaultMaxStackSize() == 64 && items.size() < 64) {
                items.add(item);
            }
        }
        NonNullList<ItemStack> stacks = NonNullList.withSize(kind.slotCount(), ItemStack.EMPTY);
        for (int slot = 0; slot < stacks.size(); slot++) {
            stacks.set(slot, new ItemStack(items.get(slot % items.size()), 1 + slot % 7));
        }
        return stacks;
    }

    private static void assertSame(List<ItemStack> expected, List<ItemStack> actual, String what) {
        assertEquals(expected.size(), actual.size(), what + " : nombre de cases");
        for (int slot = 0; slot < expected.size(); slot++) {
            assertTrue(ItemStack.matches(expected.get(slot), actual.get(slot)),
                    what + " case " + slot + " : " + expected.get(slot) + " / " + actual.get(slot));
        }
    }

    @Test
    void roundTripEveryMachine() {
        for (MachineKind kind : MachineKind.all()) {
            NonNullList<ItemStack> stacks = filled(kind);
            stacks.set(kind.outputSlot(), ItemStack.EMPTY); // une pile vide n'est pas ecrite, et se relit vide
            CompoundTag tag = MachineSlotSections.write(kind, stacks, new CompoundTag(), REGISTRIES);
            assertEquals(1, tag.getInt("v"), kind.toString());
            assertFalse(tag.contains("output"), kind.toString());
            MachineSlotSections.Loaded loaded = MachineSlotSections.read(kind, tag, REGISTRIES);
            assertSame(stacks, loaded.stacks(), kind.toString());
            assertTrue(loaded.unknown().isEmpty(), kind.toString());
        }
    }

    @Test
    void legacyReadMatchesToday() {
        for (MachineKind kind : MachineKind.all()) {
            NonNullList<ItemStack> stacks = filled(kind);
            CompoundTag legacy = new ItemStackHandler(stacks).serializeNBT(REGISTRIES);
            assertSame(stacks, MachineSlotSections.read(kind, legacy, REGISTRIES).stacks(), kind + " ancien format");
            // une sauvegarde d'avant les cartes d'ejection et de capacite : deux cases de moins, le reste a sa place
            NonNullList<ItemStack> older = NonNullList.withSize(kind.inputs() + 3, ItemStack.EMPTY);
            for (int slot = 0; slot < older.size(); slot++) {
                older.set(slot, stacks.get(slot));
            }
            List<ItemStack> read = MachineSlotSections.read(kind, new ItemStackHandler(older).serializeNBT(REGISTRIES), REGISTRIES).stacks();
            assertEquals(kind.slotCount(), read.size(), kind + " avant les cartes");
            assertSame(older, read.subList(0, older.size()), kind + " avant les cartes");
            assertTrue(read.get(kind.ejectSlot()).isEmpty() && read.get(kind.capacitySlot()).isEmpty(), kind + " avant les cartes");
        }
    }

    @Test
    void unknownCardKept() {
        MachineKind crusher = MachineKind.of(PikoMachineTypes.CRUSHER);
        CompoundTag stone = (CompoundTag) new ItemStack(net.minecraft.world.item.Items.STONE, 3).save(REGISTRIES);
        CompoundTag tag = new CompoundTag();
        tag.putInt("v", 1);
        CompoundTag upgrades = new CompoundTag();
        upgrades.put("pikofarm:stability", stone.copy());
        upgrades.put("piko:speed", new ItemStack(fr.piko.registry.PikoItems.SPEED_UPGRADE.get(), 2).save(REGISTRIES));
        tag.put("upgrades", upgrades);
        CompoundTag modules = new CompoundTag();
        modules.putString("north", "pikofarm:module");
        tag.put("modules", modules);

        MachineSlotSections.Loaded loaded = MachineSlotSections.read(crusher, tag, REGISTRIES);
        assertEquals(2, loaded.stacks().get(crusher.speedSlot()).getCount());
        CompoundTag written = MachineSlotSections.write(crusher, loaded.stacks(), loaded.unknown(), REGISTRIES);
        MachineSlotSections.Loaded again = MachineSlotSections.read(crusher, written, REGISTRIES);
        assertEquals(stone, again.unknown().getCompound("upgrades").getCompound("pikofarm:stability"));
        assertEquals(modules, again.unknown().getCompound("modules"));
        assertEquals(2, again.stacks().get(crusher.speedSlot()).getCount());
        assertFalse(written.getCompound("upgrades").contains("pikofarm:stability"), "l'inconnu reste dans unknown");
    }

    @Test
    void knownCardComesBackFromUnknown() {
        // une carte gardee dans unknown quand son type manquait : l'addon revient, elle retrouve sa case
        MachineKind crusher = MachineKind.of(PikoMachineTypes.CRUSHER);
        CompoundTag tag = new CompoundTag();
        tag.putInt("v", 1);
        CompoundTag unknown = new CompoundTag();
        CompoundTag upgrades = new CompoundTag();
        upgrades.put("piko:efficiency", new ItemStack(fr.piko.registry.PikoItems.EFFICIENCY_UPGRADE.get(), 5).save(REGISTRIES));
        upgrades.put("pikofarm:stability", new ItemStack(net.minecraft.world.item.Items.STONE).save(REGISTRIES));
        unknown.put("upgrades", upgrades);
        tag.put("unknown", unknown);
        MachineSlotSections.Loaded loaded = MachineSlotSections.read(crusher, tag, REGISTRIES);
        assertEquals(5, loaded.stacks().get(crusher.efficiencySlot()).getCount());
        assertFalse(loaded.unknown().getCompound("upgrades").contains("piko:efficiency"));
        assertTrue(loaded.unknown().getCompound("upgrades").contains("pikofarm:stability"));
    }

    @Test
    void unplacedStacksAreListedForDropping() {
        // ce que la machine garde sans pouvoir le placer tombe au sol quand on la casse : piles de overflow (seules ou dans un
        // traitement entier) et cartes d'un type inconnu dont l'objet existe
        MachineKind assembler = MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER);
        CompoundTag tag = new CompoundTag();
        tag.putInt("v", 1);
        net.minecraft.nbt.ListTag processes = new net.minecraft.nbt.ListTag();
        CompoundTag process = new CompoundTag();
        process.putInt("p", 2);
        process.put("output", new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 4).save(REGISTRIES));
        net.minecraft.nbt.ListTag inputs = new net.minecraft.nbt.ListTag();
        CompoundTag input = new CompoundTag();
        input.putByte("Slot", (byte) 0);
        inputs.add(new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, 6).save(REGISTRIES, input));
        process.put("inputs", inputs);
        processes.add(process);
        tag.put("processes", processes);
        CompoundTag upgrades = new CompoundTag();
        upgrades.put("pikofarm:stability", new ItemStack(net.minecraft.world.item.Items.STONE, 2).save(REGISTRIES));
        tag.put("upgrades", upgrades);
        MachineSlotSections.Loaded loaded = MachineSlotSections.read(assembler, tag, REGISTRIES);
        List<ItemStack> unplaced = MachineSlotSections.unplaced(loaded.unknown(), REGISTRIES);
        assertEquals(3, unplaced.size(), unplaced.toString());
        assertTrue(unplaced.stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.IRON_INGOT) && stack.getCount() == 4));
        assertTrue(unplaced.stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.COPPER_INGOT) && stack.getCount() == 6));
        assertTrue(unplaced.stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.STONE) && stack.getCount() == 2));
    }
}
