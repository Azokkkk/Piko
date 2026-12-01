package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

class InterfaceFilterTest {
    @Test
    void emptyFilterLetsEverythingThrough() {
        assertTrue(InterfaceFilter.EMPTY.allows(new ItemStack(Items.DIRT)));
        assertTrue(InterfaceFilter.EMPTY.withBlacklist(true).allows(new ItemStack(Items.DIRT)));
        assertTrue(InterfaceFilter.EMPTY.allowsFluid(new FluidStack(Fluids.WATER, 1000), List.of()));
        assertFalse(InterfaceFilter.EMPTY.whitelists(new ItemStack(Items.DIRT)), "un filtre vide ne nomme rien");
    }

    @Test
    void whitelistOnlyLetsListedItems() {
        InterfaceFilter filter = InterfaceFilter.EMPTY.with(3, new ItemStack(Items.IRON_INGOT, 12));
        assertTrue(filter.allows(new ItemStack(Items.IRON_INGOT)));
        assertFalse(filter.allows(new ItemStack(Items.GOLD_INGOT)));
        assertTrue(filter.whitelists(new ItemStack(Items.IRON_INGOT)));
        assertEquals(1, filter.count());
        assertEquals(1, filter.get(3).getCount(), "le filtre garde un exemplaire");
        assertEquals(InterfaceFilter.SIZE, filter.items().size());
    }

    @Test
    void blacklistRefusesListedItems() {
        InterfaceFilter filter = InterfaceFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT)).withBlacklist(true);
        assertFalse(filter.allows(new ItemStack(Items.IRON_INGOT)));
        assertTrue(filter.allows(new ItemStack(Items.GOLD_INGOT)));
        assertFalse(filter.whitelists(new ItemStack(Items.IRON_INGOT)), "une liste noire ne rend pas l'interface preferee");
    }

    @Test
    void fluidsFollowTheContainersOfTheFilter() {
        InterfaceFilter filter = InterfaceFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET));
        List<FluidStack> listed = List.of(new FluidStack(Fluids.WATER, 1000));
        assertTrue(filter.allowsFluid(new FluidStack(Fluids.WATER, 250), listed));
        assertFalse(filter.allowsFluid(new FluidStack(Fluids.LAVA, 250), listed));
        assertFalse(filter.withBlacklist(true).allowsFluid(new FluidStack(Fluids.WATER, 250), listed));
        assertTrue(filter.withBlacklist(true).allowsFluid(new FluidStack(Fluids.LAVA, 250), listed));
    }

    @Test
    void equalFiltersCompareEqual() {
        InterfaceFilter a = InterfaceFilter.EMPTY.with(1, new ItemStack(Items.DIRT));
        InterfaceFilter b = InterfaceFilter.EMPTY.with(1, new ItemStack(Items.DIRT, 5));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertFalse(a.equals(b.withBlacklist(true)));
    }
}
