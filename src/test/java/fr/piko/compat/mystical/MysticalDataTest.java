package fr.piko.compat.mystical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Les fichiers des graines de Mystical Agriculture (compat/mystical), lus dans les ressources generees (un {@code runData} avant) : recettes
 * essence → ressource au rendement valide (celestium et eclat celeste : 23 novembre), gardees par la presence de Mystical Agriculture ; modeles et textures
 * de chaque plante, graine et essence ; noms dans les deux langues. Les GameTests verifient le reste avec Mystical Agriculture charge.
 */
class MysticalDataTest {
    /** Nom, essences a l'etabli, quantite et ressource obtenues. */
    private record Expected(String name, int essences, int count, String result) {}

    private static final List<Expected> CROPS = List.of(
            new Expected("stellarite", 8, 4, "piko:stellarite_ingot"),
            new Expected("nebula", 8, 2, "piko:nebula_crystal"),
            new Expected("orichalcum", 8, 3, "piko:orichalcum_ingot"),
            new Expected("astralite", 8, 2, "piko:astralite_shard"),
            new Expected("stellar_steel", 8, 2, "piko:stellar_steel_ingot"),
            new Expected("nebulite", 8, 2, "piko:nebulite_ingot"),
            new Expected("astralium", 9, 1, "piko:astralium_ingot"),
            // Stellaria, palier 5
            new Expected("celestium", 8, 2, "piko:celestium_ingot"),
            new Expected("celestial_shard", 8, 2, "piko:celestial_shard"));

    /** Les alliages des boss et les objets de boss : aucune graine, pour ne pas sauter un boss (conception des boss de Stellaria). */
    private static final List<String> NO_SEED = List.of("ardent_celestium", "aurorium", "abyssium", "aurorite", "abyssite", "guardian_core");

    private static JsonObject json(String path) throws IOException {
        try (InputStream in = MysticalDataTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " : lancer runData d'abord");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertResource(String path) throws IOException {
        try (InputStream in = MysticalDataTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " existe");
        }
    }

    private static void assertOnlyWithMystical(JsonObject recipe, String name) {
        JsonArray conditions = recipe.getAsJsonArray("neoforge:conditions");
        assertNotNull(conditions, name + " : la recette a une condition");
        assertEquals(1, conditions.size(), name + " : une seule condition");
        JsonObject condition = conditions.get(0).getAsJsonObject();
        assertEquals("neoforge:mod_loaded", condition.get("type").getAsString(), name);
        assertEquals("mysticalagriculture", condition.get("modid").getAsString(), name);
    }

    @Test
    void essenceRecipesGiveTheValidatedYield() throws IOException {
        for (Expected crop : CROPS) {
            JsonObject recipe = json("/data/piko/recipe/mystical/" + crop.name() + "_from_essence.json");
            assertOnlyWithMystical(recipe, crop.name());
            assertEquals("mysticalagriculture:piko_" + crop.name() + "_essence",
                    recipe.getAsJsonObject("key").getAsJsonObject("E").get("item").getAsString(), crop.name() + " : essence");
            int essences = 0;
            for (JsonElement row : recipe.getAsJsonArray("pattern")) {
                essences += (int) row.getAsString().chars().filter(c -> c == 'E').count();
            }
            assertEquals(crop.essences(), essences, crop.name() + " : essences");
            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals(crop.result(), result.get("id").getAsString(), crop.name() + " : ressource");
            assertEquals(crop.count(), result.get("count").getAsInt(), crop.name() + " : quantite");
        }
    }

    /** Pas de graine du celestium ardent : il resterait sans le noyau du Gardien. */
    @Test
    void bossAlloysHaveNoSeed() throws IOException {
        for (String name : NO_SEED) {
            try (InputStream in = MysticalDataTest.class.getResourceAsStream("/data/piko/recipe/mystical/" + name + "_from_essence.json")) {
                assertNull(in, name + " : pas de recette d'essence");
            }
            try (InputStream in = MysticalDataTest.class.getResourceAsStream("/assets/mysticalagriculture/blockstates/piko_" + name + "_crop.json")) {
                assertNull(in, name + " : pas de plante");
            }
        }
    }

    /** L'eclat celeste a son tag commun, la matiere de sa graine a l'autel d'infusion (les autres matieres avaient deja le leur). */
    @Test
    void celestialShardHasItsGemTag() throws IOException {
        JsonObject tag = json("/data/c/tags/item/gems/celestial_shard.json");
        assertEquals(List.of("piko:celestial_shard"), tag.getAsJsonArray("values").asList().stream().map(JsonElement::getAsString).toList());
    }

    @Test
    void stellarSeedBaseNeedsProsperitySeedAstraliumAndStellarCores() throws IOException {
        JsonObject recipe = json("/data/piko/recipe/mystical/stellar_seed_base.json");
        assertOnlyWithMystical(recipe, "stellar_seed_base");
        assertEquals("piko:stellar_seed_base", recipe.getAsJsonObject("result").get("id").getAsString());
        String pattern = String.join("", recipe.getAsJsonArray("pattern").asList().stream().map(JsonElement::getAsString).toList());
        JsonObject key = recipe.getAsJsonObject("key");
        assertEquals("mysticalagriculture:prosperity_seed_base", key.getAsJsonObject("X").get("item").getAsString());
        assertEquals("c:ingots/astralium", key.getAsJsonObject("A").get("tag").getAsString());
        assertEquals("piko:stellar_core", key.getAsJsonObject("S").get("item").getAsString());
        assertEquals(1, pattern.chars().filter(c -> c == 'X').count(), "une graine de prosperite");
        assertEquals(2, pattern.chars().filter(c -> c == 'A').count(), "deux lingots d'astralium");
        assertEquals(2, pattern.chars().filter(c -> c == 'S').count(), "deux noyaux stellaires");
    }

    /** Ages 0 a 6 : les tiges de Mystical Agriculture ; age 7 : la fleur de Piko, dont la texture existe. */
    @Test
    void everyCropHasItsModelsAndTextures() throws IOException {
        for (Expected crop : CROPS) {
            String block = "piko_" + crop.name() + "_crop";
            JsonObject variants = json("/assets/mysticalagriculture/blockstates/" + block + ".json").getAsJsonObject("variants");
            for (int age = 0; age < 7; age++) {
                assertEquals("mysticalagriculture:block/mystical_resource_crop_" + age,
                        variants.getAsJsonObject("age=" + age).get("model").getAsString(), block + " age " + age);
            }
            assertEquals("mysticalagriculture:block/" + block, variants.getAsJsonObject("age=7").get("model").getAsString(), block + " age 7");
            JsonObject flower = json("/assets/mysticalagriculture/models/block/" + block + ".json");
            assertEquals("mysticalagriculture:block/mystical_resource_crop_7", flower.get("parent").getAsString(), block);
            assertEquals("piko:block/mystical/" + crop.name() + "_flower", flower.getAsJsonObject("textures").get("flower").getAsString(), block);
            assertResource("/assets/piko/textures/block/mystical/" + crop.name() + "_flower.png");
            for (String kind : List.of("seeds", "essence")) {
                JsonObject item = json("/assets/mysticalagriculture/models/item/piko_" + crop.name() + "_" + kind + ".json");
                assertEquals("piko:item/mystical/" + crop.name() + "_" + kind, item.getAsJsonObject("textures").get("layer0").getAsString());
                assertResource("/assets/piko/textures/item/mystical/" + crop.name() + "_" + kind + ".png");
            }
        }
        // Le ModelHandler de Mystical Agriculture demande les fleurs vierges de chaque type de culture, donc du type stellaire
        for (String flower : List.of("ingot", "rock", "dust", "face")) {
            assertResource("/assets/mysticalagriculture/models/block/flower_" + flower + "_stellar.json");
        }
        assertResource("/assets/piko/textures/item/stellar_seed_base.png");
    }

    @Test
    void everyNameExistsInBothLanguages() throws IOException {
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = json("/assets/piko/lang/" + code + ".json");
            for (Expected crop : CROPS) {
                for (String key : List.of("crop.piko." + crop.name(), "block.mysticalagriculture.piko_" + crop.name() + "_crop",
                        "item.mysticalagriculture.piko_" + crop.name() + "_seeds", "item.mysticalagriculture.piko_" + crop.name() + "_essence")) {
                    assertTrue(lang.has(key), code + " : " + key);
                    assertFalse(lang.get(key).getAsString().contains("%s"), code + " : " + key + " est un nom complet");
                }
            }
            for (String key : List.of("item.piko.stellar_seed_base", "item.piko.stellar_seed_base.desc", "tooltip.piko.needs_mystical",
                    "tooltip.piko.mystical.essence", "tooltip.piko.mystical.stellar_seeds", "jei.piko.info.stellar_seed_base",
                    "jei.piko.info.mystical_seeds", "jei.piko.info.mystical_seeds.stellar", "codex.piko.mystical.loaded", "codex.piko.mystical.absent")) {
                assertTrue(lang.has(key), code + " : " + key);
            }
        }
        // « d'orichalque », pas « de orichalque »
        assertEquals("Graines d'orichalque", json("/assets/piko/lang/fr_fr.json").get("item.mysticalagriculture.piko_orichalcum_seeds").getAsString());
    }
}
