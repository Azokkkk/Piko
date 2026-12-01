package fr.pikofarm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

/** Tout texte de l'addon existe dans les deux langues. */
class LangCoverageTest {
    private static Set<String> keys(String locale) throws IOException {
        Path file = Path.of(System.getProperty("pikofarm.projectDir", "."), "src", "generated", "resources", "assets", "pikofarm", "lang",
                locale + ".json");
        assertTrue(Files.isRegularFile(file), "fichier de langue introuvable : " + file.toAbsolutePath());
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        return new TreeSet<>(json.keySet());
    }

    @Test
    void everyKeyInBothLanguages() throws IOException {
        Set<String> fr = keys("fr_fr");
        Set<String> en = keys("en_us");
        Set<String> onlyFr = new TreeSet<>(fr);
        onlyFr.removeAll(en);
        Set<String> onlyEn = new TreeSet<>(en);
        onlyEn.removeAll(fr);
        assertEquals(Set.of(), onlyFr, "seulement en francais");
        assertEquals(Set.of(), onlyEn, "seulement en anglais");
    }

    @Test
    void chapterAndAdvancementsHaveTexts() throws IOException {
        Set<String> fr = keys("fr_fr");
        for (String key : new String[] {"codex.pikofarm.laboratory.title", "codex.pikofarm.laboratory.text",
                "advancements.pikofarm.first_dna.title", "advancements.pikofarm.first_dna.description",
                "advancements.pikofarm.dna_server.title", "advancements.pikofarm.first_research.title",
                "advancements.pikofarm.first_synthesis.title", "advancements.pikofarm.network_synthesis.description"}) {
            assertTrue(fr.contains(key), "texte manquant : " + key);
        }
    }

    @Test
    void everySpectrometerRefusalIsShortWithADetail() throws IOException {
        for (String locale : new String[] {"fr_fr", "en_us"}) {
            JsonObject json = JsonParser.parseString(Files.readString(Path.of(System.getProperty("pikofarm.projectDir", "."), "src",
                    "generated", "resources", "assets", "pikofarm", "lang", locale + ".json"))).getAsJsonObject();
            for (String refusal : new String[] {"rank", "not_replicable", "output_full"}) {
                String key = "gui.pikofarm.analysis." + refusal;
                assertTrue(json.has(key), "texte manquant : " + key);
                // le cadre fait 66 px de large : le refus tient en deux lignes lisibles, le detail va dans l'infobulle
                String line = json.get(key).getAsString();
                assertTrue(line.length() <= 18, locale + " trop long pour le cadre : " + line);
                assertTrue(json.has(key + ".detail"), "detail manquant : " + key + ".detail");
            }
        }
    }
}
