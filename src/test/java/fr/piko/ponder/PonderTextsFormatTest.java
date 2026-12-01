package fr.piko.ponder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IllegalFormatException;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Ponder lit ses bulles par I18n.get, qui passe le texte a String.format : un % seul y affiche « Format error » (la bulle des
 * ameliorations des machines, « efficacite −15 % d'energie »). Le fichier de langue ecrit donc %% ; une fois formate, le joueur lit %.
 */
class PonderTextsFormatTest {
    private static JsonObject lang(String code) throws IOException {
        try (InputStream in = PonderTextsFormatTest.class.getResourceAsStream("/assets/piko/lang/" + code + ".json")) {
            assertNotNull(in, code + ".json est genere (runData)");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void ponderTextsSurviveI18nFormatting() throws IOException {
        List<String> failures = new ArrayList<>();
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            for (String key : lang.keySet()) {
                if (key.startsWith("piko.ponder.")) {
                    String text = lang.get(key).getAsString();
                    try {
                        String.format(text);
                    } catch (IllegalFormatException e) {
                        failures.add(code + " " + key + " : " + text);
                    }
                }
            }
        }
        if (!failures.isEmpty()) {
            fail(String.join("\n", failures));
        }
    }

    @Test
    void machineUpgradesBubbleShowsItsPercent() throws IOException {
        assertEquals("Améliorations (8 au maximum) : vitesse ×1,5 avec une, jusqu'à ×10 avec 8 ; efficacité −15 % d'énergie",
                String.format(lang("fr_fr").get("piko.ponder.machines.text_5").getAsString()));
        assertEquals("Upgrades (8 at most): speed ×1.5 with one, up to ×10 with 8; efficiency −15% energy",
                String.format(lang("en_us").get("piko.ponder.machines.text_5").getAsString()));
    }
}
