package fr.piko.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/**
 * Le bouton « Trier » : les entrees des traitements se repartissent sur les traitements libres. Une case garde l'objet qu'elle a (sa
 * progression continue), les cases vides vont a l'objet le plus charge, et les piles se partagent par multiples de ce qu'une operation consomme.
 */
class ProcessSorterTest {
    private static final ToIntFunction<ItemStack> ONE = stack -> 1;

    private static List<ItemStack> slots(ItemStack... stacks) {
        return new ArrayList<>(List.of(stacks));
    }

    private static ItemStack of(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static List<String> describe(List<ItemStack> stacks) {
        return stacks.stream().map(stack -> stack.isEmpty() ? "-" : stack.getCount() + " " + stack.getItem()).toList();
    }

    private static int total(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @Test
    void sevenOresInTheFirstSlotGoOneByProcess() {
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.RAW_IRON, 7), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY), ONE);
        for (ItemStack stack : sorted) {
            assertTrue(stack.is(Items.RAW_IRON) && stack.getCount() == 1, "un minerai par traitement : " + describe(sorted));
        }
    }

    @Test
    void theRemainderGoesToTheFirstSlots() {
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.RAW_IRON, 10), ItemStack.EMPTY, ItemStack.EMPTY), ONE);
        assertEquals(List.of(4, 3, 3), sorted.stream().map(ItemStack::getCount).toList(), describe(sorted).toString());
    }

    @Test
    void aSlotKeepsItsItemAndFreeSlotsGoToTheMostLoaded() {
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.RAW_IRON, 6), of(Items.RAW_GOLD, 2), ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY), ONE);
        assertTrue(sorted.get(0).is(Items.RAW_IRON) && sorted.get(1).is(Items.RAW_GOLD), "chaque case garde son objet : " + describe(sorted));
        assertEquals(6, total(sorted, Items.RAW_IRON), describe(sorted).toString());
        assertEquals(2, total(sorted, Items.RAW_GOLD), describe(sorted).toString());
        // le fer (6 dans une case) prend les cases libres avant l'or (2) : il finit dans 4 cases, l'or dans une
        assertEquals(4, sorted.stream().filter(stack -> stack.is(Items.RAW_IRON)).count(), describe(sorted).toString());
        int most = sorted.stream().filter(stack -> stack.is(Items.RAW_IRON)).mapToInt(ItemStack::getCount).max().orElse(0);
        int least = sorted.stream().filter(stack -> stack.is(Items.RAW_IRON)).mapToInt(ItemStack::getCount).min().orElse(0);
        assertTrue(most - least <= 1, "le fer se partage a une piece pres : " + describe(sorted));
    }

    @Test
    void stacksSplitByWholeOperations() {
        // une operation en consomme 2 : 5 pieces font 2 operations ; la piece en trop reste dans la premiere case, la troisieme reste vide
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.IRON_INGOT, 5), ItemStack.EMPTY, ItemStack.EMPTY), stack -> 2);
        assertEquals(List.of("3 minecraft:iron_ingot", "2 minecraft:iron_ingot", "-"), describe(sorted));
    }

    @Test
    void aSingleOperationIsNotSplit() {
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.IRON_INGOT, 3), ItemStack.EMPTY), stack -> 2);
        assertEquals(List.of("3 minecraft:iron_ingot", "-"), describe(sorted));
    }

    @Test
    void fullStacksSpreadWithoutGoingOverTheirSize() {
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.COBBLESTONE, 64), of(Items.COBBLESTONE, 64), ItemStack.EMPTY), ONE);
        assertEquals(128, total(sorted, Items.COBBLESTONE));
        for (ItemStack stack : sorted) {
            assertTrue(stack.getCount() <= stack.getMaxStackSize() && stack.getCount() >= 42, describe(sorted).toString());
        }
    }

    @Test
    void anOddUnitNeverOverfillsASlot() {
        // 128 pieces par operations de 3 dans 2 cases : 42 operations (126), les 2 pieces en trop ne depassent pas 64 dans une case
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.COBBLESTONE, 64), of(Items.COBBLESTONE, 64)), stack -> 3);
        assertEquals(128, total(sorted, Items.COBBLESTONE));
        assertTrue(sorted.stream().allMatch(stack -> stack.getCount() <= 64), describe(sorted).toString());
    }

    @Test
    void itemsWithDifferentComponentsAreNotMerged() {
        ItemStack named = of(Items.RAW_IRON, 1);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Fer de Piko"));
        List<ItemStack> sorted = ProcessSorter.sort(slots(of(Items.RAW_IRON, 1), named, ItemStack.EMPTY), ONE);
        assertTrue(ItemStack.matches(sorted.get(1), named), "le fer nomme reste a part : " + describe(sorted));
        assertTrue(sorted.get(0).is(Items.RAW_IRON) && sorted.get(0).getCount() == 1 && !sorted.get(0).has(DataComponents.CUSTOM_NAME),
                describe(sorted).toString());
    }

    @Test
    void nothingToSortLeavesTheSlotsAsTheyAre() {
        List<ItemStack> empty = slots(ItemStack.EMPTY, ItemStack.EMPTY);
        assertEquals(List.of("-", "-"), describe(ProcessSorter.sort(empty, ONE)));
        List<ItemStack> spread = slots(of(Items.RAW_IRON, 1), of(Items.RAW_IRON, 1));
        assertEquals(List.of("1 minecraft:raw_iron", "1 minecraft:raw_iron"), describe(ProcessSorter.sort(spread, ONE)));
    }

    @Test
    void theInputListIsNotChanged() {
        ItemStack ore = of(Items.RAW_IRON, 4);
        List<ItemStack> input = slots(ore, ItemStack.EMPTY);
        ProcessSorter.sort(input, ONE);
        assertEquals(4, ore.getCount());
        assertTrue(input.get(1).isEmpty());
    }
}
