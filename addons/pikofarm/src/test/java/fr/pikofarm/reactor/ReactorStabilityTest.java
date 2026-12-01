package fr.pikofarm.reactor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** la cible de stabilite d'un reacteur au Pikoium, et le point par seconde qui l'en rapproche. */
class ReactorStabilityTest {
    private static final double EPS = 1e-9;

    @Test
    void targetFallsWithSizeAndPower() {
        assertEquals(0, ReactorStability.target(9, 100, 0, 0), EPS, "un 9 x 9 x 9 a pleine puissance va a l'arret d'urgence");
        assertEquals(25, ReactorStability.target(7, 100, 0, 0), EPS, "un 7 x 7 x 7 a pleine puissance est averti");
        assertEquals(85, ReactorStability.target(3, 100, 0, 0), EPS, "un 3 x 3 x 3 a pleine puissance");
        assertEquals(47.5, ReactorStability.target(9, 50, 0, 0), EPS, "un 9 x 9 x 9 a mi-puissance tient");
        assertEquals(73.75, ReactorStability.target(9, 25, 0, 0), EPS, "un 9 x 9 x 9 au quart");
    }

    /** Le texte du Codex dit les cibles de la formule, et le nombre de stabilisateurs qui tient un 9 x 9 x 9 au-dessus de 10. */
    @Test
    void codexGivesTheFormulaTargets() throws IOException {
        int small = (int) ReactorStability.target(3, 100, 0, 0), medium = (int) ReactorStability.target(7, 100, 0, 0);
        int large = (int) ReactorStability.target(9, 100, 0, 0);
        assertTrue(ReactorStability.target(9, 100, 4, 0) >= ReactorStability.EMERGENCY
                && ReactorStability.target(9, 100, 3, 0) < ReactorStability.EMERGENCY, "4 stabilisateurs, pas 3");
        assertTrue(ReactorStability.target(9, 100, 0, 2) >= ReactorStability.EMERGENCY
                && ReactorStability.target(9, 100, 0, 1) < ReactorStability.EMERGENCY, "2 refroidis, pas 1");
        String fr = codex("fr_fr"), en = codex("en_us");
        for (String part : new String[] {"un 3×3×3 à 100 % sans stabilisateur vise " + small, "un 7×7×7 vise " + medium,
                "un 9×9×9 vise " + large, "4 stabilisateurs ou 2 refroidis", "seulement pendant qu'une cellule de Pikoium brûle"}) {
            assertTrue(fr.contains(part), "fr : " + part);
        }
        for (String part : new String[] {"a 3×3×3 at 100% without stabilizer aims at " + small, "a 7×7×7 at " + medium,
                "a 9×9×9 at " + large, "4 stabilizers or 2 cooled ones", "only while a Pikoium cell burns"}) {
            assertTrue(en.contains(part), "en : " + part);
        }
        assertFalse(fr.contains("58") || en.contains("58") || fr.contains("94") || en.contains("94"), "plus les anciens chiffres");
    }

    private static String codex(String locale) throws IOException {
        Path file = Path.of(System.getProperty("pikofarm.projectDir", "."), "src", "generated", "resources", "assets", "pikofarm", "lang",
                locale + ".json");
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("codex.pikofarm.pikoium_reactor.text").getAsString();
    }

    @Test
    void stabilizersRaiseTarget() {
        assertEquals(33, ReactorStability.target(7, 100, 2, 0), EPS, "+4 par stabilisateur");
        assertEquals(33, ReactorStability.target(7, 100, 0, 1), EPS, "+8 par stabilisateur refroidi");
        assertEquals(35, ReactorStability.target(9, 100, 0, 5), EPS, "cinq refroidis tiennent un 9 x 9 x 9 a pleine puissance");
        assertEquals(100, ReactorStability.target(9, 100, 30, 0), EPS, "bornee a 100");
        assertEquals(0, ReactorStability.target(9, 100, -20, 0), EPS, "bornee a 0");
    }

    @Test
    void stabilityMovesOnePointPerSecond() {
        assertEquals(51, ReactorStability.step(50, 94), EPS, "un point vers le haut");
        assertEquals(59, ReactorStability.step(60, 58), EPS, "un point vers le bas");
        assertEquals(94, ReactorStability.step(93.5, 94), EPS, "sans depasser la cible");
        assertEquals(58, ReactorStability.step(58.4, 58), EPS, "sans passer sous la cible");
        assertEquals(58, ReactorStability.step(58, 58), EPS, "a la cible, elle reste");
    }
}
