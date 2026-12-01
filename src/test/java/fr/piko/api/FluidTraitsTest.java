package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.piko.api.fluid.FluidTraits;
import fr.piko.fluid.PikoFluid;
import java.util.Optional;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.Test;

/** Les caracteristiques d'un liquide : leur codec (celui des datapacks) et le retour d'un liquide qui coule a sa source. */
class FluidTraitsTest {
    private static FluidTraits parse(String json) {
        return FluidTraits.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static boolean refused(String json) {
        return FluidTraits.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError();
    }

    @Test
    void codecRoundTrip() {
        FluidTraits traits = new FluidTraits(0xFF12AB34, 1100, true, false, Optional.of(Items.IRON_INGOT), Optional.empty());
        JsonElement json = FluidTraits.CODEC.encodeStart(JsonOps.INSTANCE, traits).getOrThrow();
        JsonObject object = json.getAsJsonObject();
        assertEquals("#FF12AB34", object.get("color").getAsString());
        assertEquals("minecraft:iron_ingot", object.get("ingot").getAsString());
        assertEquals(traits, FluidTraits.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test
    void shortColorGetsOpaqueAlpha() {
        FluidTraits traits = parse("{\"color\":\"#12AB34\"}");
        assertEquals(0xFF12AB34, traits.color());
        assertEquals(0, traits.celsius());
        assertFalse(traits.molten());
        assertFalse(traits.gas());
        assertTrue(traits.ingot().isEmpty());
        assertTrue(traits.block().isEmpty());
    }

    @Test
    void badColorIsRefused() {
        assertTrue(refused("{\"color\":\"#12345\"}"));
        assertTrue(refused("{\"color\":\"bleu\"}"));
        assertTrue(refused("{\"gas\":true}"));
    }

    @Test
    void flowingWaterGivesItsSource() {
        assertSame(Fluids.WATER, FluidTraits.source(Fluids.FLOWING_WATER));
        assertSame(Fluids.WATER, FluidTraits.source(Fluids.WATER));
        assertSame(Fluids.EMPTY, FluidTraits.source(Fluids.EMPTY));
    }

    @Test
    void enumTraitsMatchTheEnum() {
        assertTrue(PikoFluid.HYDROGEN.traits().gas());
        FluidTraits iron = PikoFluid.MOLTEN_IRON.traits();
        assertEquals(Optional.of(Items.IRON_INGOT), iron.ingot());
        assertEquals(Optional.of(Items.IRON_BLOCK), iron.block());
        assertEquals(1100, iron.celsius());
        assertTrue(iron.molten());
        assertFalse(iron.gas());
        assertEquals(PikoFluid.MOLTEN_IRON.color(), iron.color());
    }

    /** Un objet inconnu (mod absent) ou l'air dans ingot/block est ignore : l'entree reste, et la table ne draine pas le metal pour rien. */
    @Test
    void unknownOrAirItemIsIgnored() {
        FluidTraits traits = parse("{\"color\":\"#123456\",\"gas\":true,\"ingot\":\"nomod:nothing\",\"block\":\"minecraft:air\"}");
        assertEquals(0xFF123456, traits.color());
        assertTrue(traits.gas());
        assertTrue(traits.ingot().isEmpty());
        assertTrue(traits.block().isEmpty());
    }
}
