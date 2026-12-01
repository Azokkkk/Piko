package fr.pikofarm.compat.productivebees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/** Ce que les recettes de Productive Bees donnent, lu dans leur forme JSON. */
class BeeOutputsTest {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void centrifugeAndBeehiveOutputs() {
        // la centrifugeuse du rayon de fer : du fer brut, et de la cire (absente du jeu de test : sautee)
        JsonObject centrifuge = json("""
                {"type": "productivebees:centrifuge",
                 "ingredient": {"type": "productivebees:component", "components": {"productivebees:bee_type": "productivebees:iron"},
                                "items": "productivebees:configurable_honeycomb"},
                 "outputs": [{"item": {"item": "minecraft:raw_iron"}, "chance": 0.4},
                             {"item": {"item": "productivebees:wax"}}]}""");
        // la ruche avancee : le rayon (un ingredient personnalise, jamais une matiere) et parfois de la poudre d'os
        JsonObject beehive = json("""
                {"type": "productivebees:advanced_beehive", "ingredient": "productivebees:skeletal",
                 "results": [{"item": {"type": "productivebees:component", "components": {"productivebees:bee_type": "productivebees:skeletal"},
                                       "items": "productivebees:configurable_honeycomb"}, "chance": 0.5},
                             {"item": {"item": "minecraft:bone_meal"}, "chance": 0.1}]}""");
        JsonObject other = json("""
                {"type": "productivebees:bee_breeding", "parent1": "a", "parent2": "b", "offspring": "c"}""");
        BeeOutputs.Read read = BeeOutputs.parse(List.of(centrifuge, beehive, other), JsonOps.INSTANCE);
        assertEquals(Set.of(Items.RAW_IRON, Items.BONE_MEAL), Set.copyOf(read.items()));
        assertEquals(Map.of(ResourceLocation.fromNamespaceAndPath("productivebees", "iron"), Items.RAW_IRON), read.combs());
    }

    @Test
    void brokenOutputIsSkipped() {
        JsonObject centrifuge = json("""
                {"type": "productivebees:centrifuge", "ingredient": {"item": "minecraft:honeycomb"},
                 "outputs": [{"item": 12}, {"chance": 0.5}, {"item": {"item": "minecraft:slime_ball"}, "chance": 0.2}]}""");
        BeeOutputs.Read read = BeeOutputs.parse(List.of(centrifuge), JsonOps.INSTANCE);
        assertEquals(List.of(Items.SLIME_BALL), read.items());
        assertTrue(read.combs().isEmpty());
    }

    @Test
    void clientArrayOutputMatchesServerTag() {
        // chez le client, une etiquette de plusieurs objets arrive en tableau d'objets : l'objet prefere, comme au serveur
        JsonObject centrifuge = json("""
                {"type": "productivebees:centrifuge",
                 "ingredient": {"type": "productivebees:component", "components": {"productivebees:bee_type": "productivebees:metal"},
                                "items": "productivebees:configurable_honeycomb"},
                 "outputs": [{"item": [{"item": "minecraft:raw_iron"}, {"item": "minecraft:raw_copper"}], "chance": 0.4},
                             {"item": [{"item": "minecraft:slime_ball"}, {"type": "productivebees:component", "items": "minecraft:egg"}]}]}""");
        BeeOutputs.Read read = BeeOutputs.parse(List.of(centrifuge), JsonOps.INSTANCE);
        assertEquals(List.of(Items.RAW_COPPER), read.items());
        assertEquals(Map.of(ResourceLocation.fromNamespaceAndPath("productivebees", "metal"), Items.RAW_COPPER), read.combs());
    }
}
