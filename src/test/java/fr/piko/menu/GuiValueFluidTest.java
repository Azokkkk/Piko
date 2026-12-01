package fr.piko.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Le code d'un liquide dans une jauge : son numero dans le registre des liquides plus 1, 0 pour le vide. */
class GuiValueFluidTest {
    @Test
    void kindRoundTripsAnyFluid() {
        assertSame(Fluids.WATER, GuiValue.fluidOf(GuiValue.kindOf(Fluids.WATER)));
        assertSame(Fluids.LAVA, GuiValue.fluidOf(GuiValue.kindOf(Fluids.LAVA)));
        assertSame(Fluids.WATER, GuiValue.fluidOf(GuiValue.kindOf(new FluidStack(Fluids.WATER, 10))));
    }

    @Test
    void flowingGivesTheSourceKind() {
        assertEquals(GuiValue.kindOf(Fluids.WATER), GuiValue.kindOf(Fluids.FLOWING_WATER));
    }

    @Test
    void emptyIsZero() {
        assertEquals(0, GuiValue.kindOf(Fluids.EMPTY));
        assertEquals(0, GuiValue.kindOf(FluidStack.EMPTY));
    }

    @Test
    void unknownKindIsEmpty() {
        assertSame(Fluids.EMPTY, GuiValue.fluidOf(0));
        assertSame(Fluids.EMPTY, GuiValue.fluidOf(-4));
        assertSame(Fluids.EMPTY, GuiValue.fluidOf(1_000_000));
    }
}
