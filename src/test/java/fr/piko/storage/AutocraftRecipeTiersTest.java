package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Les recettes de l'autocraft, lues dans les fichiers generes : chaque piece reste au palier de la spec (ingredient cle), et les memoires de
 * fabrication ne s'enchainent pas (une 64k en chaine coutait environ 40 circuits d'elite et 120 cristaux de nebuleuse). Suppose un
 * {@code runData} fait avant.
 */
class AutocraftRecipeTiersTest {
    static final String ADV = "piko:advanced_circuit", ELITE = "piko:elite_circuit", COSMIC = "piko:cosmic_circuit",
            NEBULITE = "piko:nebulite_ingot", NEBULA = "#c:gems/nebula", PLATE = "#c:plates/steel";

    /** Ce qu'une recette exige (au moins) et ce qu'elle ne doit pas contenir. */
    record Tier(String recipe, Set<String> required, Set<String> forbidden) {}

    static final List<Tier> TIERS = List.of(
            new Tier("pattern_encoder", Set.of(ADV), Set.of(ELITE, COSMIC)),
            new Tier("pattern_provider", Set.of(ADV, "piko:machine_frame", "piko:blank_pattern"), Set.of(ELITE, COSMIC)),
            new Tier("crafting_processor", Set.of(ELITE), Set.of(COSMIC)),
            new Tier("molecular_assembler", Set.of(ELITE, "minecraft:crafter", "piko:machine_frame"), Set.of(COSMIC)),
            new Tier("crafting_core", Set.of(ELITE, NEBULA), Set.of(COSMIC, NEBULITE)),
            new Tier("crafting_storage_1k", Set.of(ELITE, NEBULA), Set.of(COSMIC, NEBULITE)),
            new Tier("crafting_storage_4k", Set.of(ELITE, NEBULA), Set.of(COSMIC, NEBULITE)),
            new Tier("crafting_storage_16k", Set.of(NEBULITE), Set.of(COSMIC)),
            new Tier("crafting_storage_64k", Set.of(COSMIC), Set.of()),
            new Tier("crafting_coprocessor", Set.of(COSMIC), Set.of()),
            new Tier("crafting_monitor", Set.of(ADV), Set.of(ELITE, COSMIC)),
            new Tier("crafting_terminal", Set.of(ADV), Set.of(ELITE, COSMIC)),
            new Tier("stock_keeper", Set.of(ADV), Set.of(ELITE, COSMIC)),
            new Tier("pattern_access_terminal", Set.of(ADV), Set.of(ELITE, COSMIC)));

    /** Un fichier genere : sur le classpath des tests, sinon dans {@code src/generated/resources}. */
    private static JsonObject read(String path) throws IOException {
        try (InputStream in = AutocraftRecipeTiersTest.class.getResourceAsStream("/data/piko/recipe/" + path)) {
            if (in != null) {
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
        }
        Path file = Path.of("src/generated/resources/data/piko/recipe/" + path);
        assertTrue(Files.exists(file), path + " : lancer runData d'abord");
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    /** Un ingredient : l'identifiant de l'objet, ou « # » et le tag. */
    private static String id(JsonObject ingredient) {
        return ingredient.has("item") ? ingredient.get("item").getAsString() : "#" + ingredient.get("tag").getAsString();
    }

    /** Lit {@code engineering/<name>.json} : identifiant d'objet, ou « # » + tag, vers le nombre de cases qui le portent. */
    static Map<String, Integer> ingredients(String name) throws IOException {
        JsonObject recipe = read("engineering/" + name + ".json");
        JsonObject key = recipe.getAsJsonObject("key");
        Map<String, Integer> count = new HashMap<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            for (char c : row.getAsString().toCharArray()) {
                if (c != ' ') {
                    JsonObject ingredient = key.getAsJsonObject(String.valueOf(c));
                    assertNotNull(ingredient, name + " : la case '" + c + "' n'a pas de cle");
                    count.merge(id(ingredient), 1, Integer::sum);
                }
            }
        }
        return count;
    }

    @Test
    void autocraftRecipesStayInTier() throws IOException {
        for (Tier t : TIERS) {
            Map<String, Integer> in = ingredients(t.recipe());
            assertTrue(in.keySet().containsAll(t.required()), t.recipe() + " : il manque " + t.required());
            assertTrue(Collections.disjoint(in.keySet(), t.forbidden()), t.recipe() + " : hors palier " + in.keySet());
        }
    }

    @Test
    void memoryRecipesDoNotChain() throws IOException {
        for (String size : List.of("1k", "4k", "16k", "64k")) {
            assertTrue(ingredients("crafting_storage_" + size).keySet().stream().noneMatch(k -> k.startsWith("piko:crafting_storage")), size);
        }
        assertEquals(Map.of(PLATE, 4, NEBULA, 4, ELITE, 1), ingredients("crafting_storage_1k"));
        assertEquals(Map.of(PLATE, 2, NEBULA, 5, ELITE, 2), ingredients("crafting_storage_4k"));
        assertEquals(Map.of(PLATE, 1, NEBULA, 4, NEBULITE, 2, ELITE, 2), ingredients("crafting_storage_16k"));
        assertEquals(Map.of(NEBULA, 4, NEBULITE, 4, COSMIC, 1), ingredients("crafting_storage_64k"));
    }

    @Test
    void wirelessCraftingTerminalIsAnAdvancedCircuitUpgrade() throws IOException {
        // hors du dossier engineering : recette sans forme (liste « ingredients », ni « key » ni « pattern »)
        JsonObject recipe = read("wireless_crafting_terminal.json");
        assertEquals("piko:wireless_upgrade", recipe.get("type").getAsString());
        JsonArray list = recipe.getAsJsonArray("ingredients");
        Map<String, Integer> in = new HashMap<>();
        for (JsonElement ingredient : list) {
            in.merge(id(ingredient.getAsJsonObject()), 1, Integer::sum);
        }
        assertEquals(Map.of("piko:wireless_terminal", 1, "minecraft:crafting_table", 1, ADV, 1), in);
        assertTrue(Collections.disjoint(in.keySet(), Set.of(ELITE, COSMIC)), "palier du circuit avance : " + in.keySet());
        JsonObject result = recipe.getAsJsonObject("result");
        assertEquals("piko:wireless_crafting_terminal", result.get("id").getAsString());
        assertEquals(1, result.get("count").getAsInt());
    }
}
