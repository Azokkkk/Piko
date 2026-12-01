package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeKind;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import org.junit.jupiter.api.Test;

/** Le registre des genres de recettes de machine : Piko y range ses six genres, et le JSON des recettes ne change pas. */
class MachineRecipeKindTest {
    @Test
    void pikoRegistersItsSixKinds() {
        assertEquals(Set.of("crushing", "purifying", "pressing", "alloying", "circuit_assembly", "transmuting"),
                PikoRegistries.MACHINE_RECIPE_KINDS.keySet().stream().filter(k -> k.getNamespace().equals("piko"))
                        .map(ResourceLocation::getPath).collect(Collectors.toSet()));
        MachineRecipeKind crushing = PikoRegistries.MACHINE_RECIPE_KINDS.get(PikoApi.id("crushing"));
        assertSame(BuiltInRegistries.RECIPE_TYPE.get(PikoApi.id("crushing")), crushing.type());
        assertSame(BuiltInRegistries.RECIPE_SERIALIZER.get(PikoApi.id("crushing")), crushing.serializer());
    }

    @Test
    void jsonUnchanged() {
        String text = "{\"type\":\"piko:crushing\",\"ingredients\":[{\"tag\":\"c:ores/iron\",\"count\":1}],"
                + "\"result\":{\"id\":\"piko:iron_dust\",\"count\":2},\"time\":200}";
        JsonElement json = JsonParser.parseString(text);
        Recipe<?> read = Recipe.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        MachineRecipe recipe = (MachineRecipe) read;
        assertEquals(PikoApi.id("crushing"), recipe.kind().unwrapKey().orElseThrow().location());
        assertEquals(200, recipe.time());
        JsonElement written = Recipe.CODEC.encodeStart(JsonOps.INSTANCE, recipe).getOrThrow();
        assertEquals(json, written);
    }

    @Test
    void pikoKindsHaveNoPage() {
        assertEquals(java.util.Optional.empty(), PikoRegistries.MACHINE_RECIPE_KINDS.get(PikoApi.id("crushing")).page());
    }

    @Test
    void aBadPageIsRefused() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new fr.piko.api.machine.RecipePage(() -> net.minecraft.world.item.Items.STONE, 0));
    }
}
