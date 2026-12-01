package fr.piko.datagen;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * La typographie des textes des phases 4 et 5, lue dans les fichiers de langue generes : entre un nombre (ou un {@code %s}) et son unite, et dans
 * « 3 × 3 », l'espace est insecable. Un texte que JEI coupe en lignes ne laisse alors jamais « FE/t » ou « mB » seul en debut de ligne, ni
 * « 3 × » seul en fin de ligne. La regle de l'espace avant les deux-points est celle du depot, elle n'est pas testee ici.
 */
class LangSpacingTest {
    /**
     * Un nombre ou un {@code %s}, une espace ordinaire, puis une unite (les points de vie et la seconde « s » compris) ; un nombre, une espace
     * ordinaire, puis « % » ; ou deux chiffres autour d'un signe « × » entre espaces ordinaires. La tranche 5 dit beaucoup de parts de PV.
     */
    private static final Pattern LOOSE = Pattern.compile("(\\d|%s) (mB|FE/t|FE|blocs|blocks|secondes|seconds|PV|HP|s)\\b|\\d %|\\d × \\d");

    /**
     * Les textes que la phase 4 a ajoutes ou touches et qui disent une quantite avec son unite, la bulle de l'assembleur et les deux chapitres
     * du Codex (phase 5), puis ceux l'infobulle de la case Liquides et le chapitre des machines ; enfin l'infobulle de la carte de
     * fabrication et sa page JEI, et la page JEI du chargeur sans fil ; le chapitre Stellaria du Codex (portail, boss, Cadran des astres, Puits) ;
     * enfin ceux de la tranche 5 : la relique Horizon, l'ancre d'eternite, la devoration et le chapitre Autel du Codex.
     */
    private static final List<String> KEYS = List.of("gui.piko.encoder.cell.set", "gui.piko.encoder.cell.wheel", "gui.piko.keeper.amount",
            "jei.piko.info.wireless_crafting_terminal", "piko.ponder.assembleur.text_3", "codex.piko.autocraft.text", "codex.piko.crafting_cpu.text",
            "gui.piko.encoder.fluids.tooltip", "codex.piko.machines.text",
            "gui.piko.exporter.card.tooltip", "jei.piko.info.crafting_card", "jei.piko.info.wireless_charger",
            "item.piko.speed_upgrade.transfer", "jei.piko.info.importer", "jei.piko.info.exporter", "jei.piko.info.speed_upgrade",
            "codex.piko.stellaria.text", "relic.piko.afterstrike.desc", "jei.piko.info.afterstrike_relic",
            "relic.piko.horizon.desc", "jei.piko.info.horizon_relic", "tooltip.piko.eternity_anchor", "jei.piko.info.eternity_anchor",
            "tooltip.piko.devoured", "codex.piko.altar.text");

    private static JsonObject lang(String code) throws IOException {
        try (InputStream in = LangSpacingTest.class.getResourceAsStream("/assets/piko/lang/" + code + ".json")) {
            assertNotNull(in, code + ".json est genere (runData)");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** Toutes les fautes d'un coup : chaque cle qui manque, garde une espace ordinaire ou n'a aucune espace insecable, dans les deux langues. */
    @Test
    void aNumberAndItsUnitAreNeverSeparatedByAnOrdinarySpace() throws IOException {
        List<String> faults = new ArrayList<>();
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            for (String key : KEYS) {
                if (!lang.has(key)) {
                    faults.add(code + " : la cle " + key + " n'existe pas");
                    continue;
                }
                String text = lang.get(key).getAsString();
                Matcher loose = LOOSE.matcher(text);
                if (loose.find()) {
                    faults.add(code + " : " + key + " garde une espace ordinaire entre un nombre et son unite (« " + loose.group() + " ») : " + text);
                }
                if (!text.contains(" ")) {
                    faults.add(code + " : " + key + " ne porte aucune espace insecable : " + text);
                }
            }
        }
        assertTrue(faults.isEmpty(), faults.size() + " faute(s) :\n" + String.join("\n", faults));
    }
}
