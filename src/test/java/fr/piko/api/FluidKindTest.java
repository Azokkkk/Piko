package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import fr.piko.api.menu.FluidKind;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.Test;

/** Le code d'un liquide dans une valeur d'ecran, ouvert aux addons : le meme que celui des jauges de Piko. */
class FluidKindTest {
    @Test
    void encodeDecodeRoundTrip() {
        assertSame(Fluids.LAVA, FluidKind.decode(FluidKind.encode(Fluids.LAVA)));
        assertEquals(FluidKind.encode(Fluids.WATER), FluidKind.encode(Fluids.FLOWING_WATER));
        assertEquals(0, FluidKind.encode(Fluids.EMPTY));
        assertSame(Fluids.EMPTY, FluidKind.decode(0));
        assertSame(Fluids.EMPTY, FluidKind.decode(-1));
        assertSame(Fluids.EMPTY, FluidKind.decode(Integer.MAX_VALUE));
    }

    @Test
    void sameCodeAsPikoGauges() {
        assertEquals(fr.piko.menu.GuiValue.kindOf(Fluids.WATER), FluidKind.encode(Fluids.WATER));
    }
}
