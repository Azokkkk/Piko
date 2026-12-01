package fr.pikofarm.logic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** La recherche du Serveur ADN : celle du terminal de Piko (nom, identifiant, « @mod »), sans compter les majuscules ni les accents. */
class DnaSearchTest {
    private static final DnaSearch.Entry IRON = new DnaSearch.Entry("Lingot de fer", "minecraft:iron_ingot", "pikofarm:iron", "minecraft",
            "Minecraft");
    private static final DnaSearch.Entry EMERALD = new DnaSearch.Entry("Émeraude", "minecraft:emerald", "pikofarm:emerald", "minecraft",
            "Minecraft");
    private static final DnaSearch.Entry INFERIUM = new DnaSearch.Entry("Essence d'inferium", "mysticalagriculture:inferium_essence",
            "pikofarm:mysticalagriculture/inferium_essence", "mysticalagriculture", "Mystical Agriculture");

    @Test
    void anEmptyQueryShowsEverything() {
        assertTrue(DnaSearch.matches("", IRON));
        assertTrue(DnaSearch.matches("   ", IRON));
    }

    @Test
    void theNameMatchesWhateverTheCase() {
        assertTrue(DnaSearch.matches("fer", IRON));
        assertTrue(DnaSearch.matches("  FER ", IRON));
        assertFalse(DnaSearch.matches("cuivre", IRON));
    }

    @Test
    void accentsDoNotCount() {
        assertTrue(DnaSearch.matches("emeraude", EMERALD));
        assertTrue(DnaSearch.matches("émer", EMERALD));
        assertTrue(DnaSearch.matches("lingôt", IRON));
    }

    @Test
    void theItemOrTheMatterIdentifierMatches() {
        assertTrue(DnaSearch.matches("iron_ingot", IRON));
        assertTrue(DnaSearch.matches("minecraft:iron", IRON));
        assertTrue(DnaSearch.matches("pikofarm:iron", IRON));
        assertTrue(DnaSearch.matches("mysticalagriculture/", INFERIUM));
    }

    @Test
    void anAtSignSearchesTheMod() {
        assertTrue(DnaSearch.matches("@mystical", INFERIUM));
        assertTrue(DnaSearch.matches("@Mystical Agri", INFERIUM));
        assertFalse(DnaSearch.matches("@mystical", IRON));
        // « @ » ne cherche que le mod : le nom de la matiere ne compte pas
        assertFalse(DnaSearch.matches("@fer", IRON));
    }
}
