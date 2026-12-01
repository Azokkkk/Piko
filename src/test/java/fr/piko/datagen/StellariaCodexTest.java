package fr.piko.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Le chapitre Stellaria du Codex parle de chaque creature, sous le nom que le jeu leur donne. */
class StellariaCodexTest {
    private static final List<String> ANIMALS = List.of("nebula_sheep", "comet_cow", "astral_chicken", "cloudfish");

    private static JsonObject lang(String code) throws IOException {
        try (InputStream in = StellariaCodexTest.class.getResourceAsStream("/assets/piko/lang/" + code + ".json")) {
            assertNotNull(in, code + ".json est genere (runData)");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void codexNamesEveryStellariaAnimal() throws IOException {
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            String text = lang.get("codex.piko.stellaria.text").getAsString().toLowerCase();
            for (String animal : ANIMALS) {
                String name = lang.get("entity.piko." + animal).getAsString().toLowerCase();
                assertTrue(text.contains(name), code + " : le Codex de Stellaria cite « " + name + " »");
            }
        }
    }

    /** Le bloc des cratères est la « cendre ardente » ; la « braise d'astre » est le butin du golem. */
    @Test
    void emberAshAndStarEmberHaveDistinctNames() throws IOException {
        JsonObject fr = lang("fr_fr");
        JsonObject en = lang("en_us");
        assertEquals("Cendre ardente", fr.get("block.piko.ember_ash").getAsString());
        assertEquals("Braise d'astre", fr.get("item.piko.star_ember").getAsString());
        assertEquals("Ember Ash", en.get("block.piko.ember_ash").getAsString());
        assertEquals("Star Ember", en.get("item.piko.star_ember").getAsString());
        // le butin du golem a ce nom : son objet, sa page JEI et le paragraphe du golem dans le Codex ; nulle part ailleurs
        List<String> allowed = List.of("item.piko.star_ember", "jei.piko.info.star_ember", "codex.piko.stellaria.text");
        for (var entry : fr.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                assertFalse(entry.getValue().getAsString().toLowerCase().contains("braise d'astre"),
                        entry.getKey() + " ne doit plus nommer le bloc « braise d'astre »");
            }
        }
    }

    /** Le chapitre nomme le rodeur, l'eclat d'ombre et la lanterne. */
    @Test
    void codexNamesTheVoidProwler() throws IOException {
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            String text = lang.get("codex.piko.stellaria.text").getAsString().toLowerCase();
            for (String key : List.of("entity.piko.void_prowler", "item.piko.shadow_shard", "block.piko.void_lantern")) {
                String name = lang.get(key).getAsString().toLowerCase();
                assertTrue(text.contains(name), code + " : le Codex de Stellaria cite « " + name + " »");
            }
            assertTrue(text.contains(code.equals("fr_fr") ? "ni monstre ni météorite n'apparaît sur les plateformes d'arrivée"
                    : "neither monsters nor meteorites spawn on the arrival platforms"), code + " : le texte des plateformes d'arrivée");
            assertFalse(text.contains("fois l'éclat d'ombre"), code + " : « 0 à 2 éclats d'ombre »");
        }
    }

    /** Les trois monstres du lot, leur butin et le sorbet sont nommes dans le Codex, et le projectile du spectre a un nom et une page JEI. */
    @Test
    void codexNamesAllThreeMonsters() throws IOException {
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            String text = lang.get("codex.piko.stellaria.text").getAsString().toLowerCase();
            for (String key : List.of("entity.piko.void_prowler", "entity.piko.frost_spectre", "entity.piko.scoria_golem", "item.piko.frost_shard",
                    "item.piko.star_ember", "item.piko.stellar_sorbet", "block.piko.scoria", "block.piko.star_ice")) {
                assertNotNull(lang.get(key), code + " : " + key + " existe");
                String name = lang.get(key).getAsString().toLowerCase();
                assertTrue(text.contains(name), code + " : le Codex de Stellaria cite « " + name + " »");
            }
            for (String key : List.of("entity.piko.frost_shard", "jei.piko.info.frost_shard", "jei.piko.info.star_ember")) {
                assertNotNull(lang.get(key), code + " : " + key + " existe");
            }
        }
    }
}
