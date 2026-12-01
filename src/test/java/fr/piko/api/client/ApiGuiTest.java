package fr.piko.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.text.EnergyText;
import fr.piko.api.text.Grouping;
import org.junit.jupiter.api.Test;

/** Les outils « ardoise » de l'API : ceux dont les ecrans de Piko heritent. */
class ApiGuiTest {
    @Test
    void texturesLiveInThePikoNamespace() {
        assertEquals("piko:textures/gui/panel.png", PikoGui.PANEL.toString());
        assertEquals("piko:textures/gui/slot.png", PikoGui.SLOT_TEXTURE.toString());
    }

    @Test
    void pikoScreensUseTheApiTools() {
        assertEquals(PikoGui.class, fr.piko.client.screen.PikoGui.class.getSuperclass());
    }

    @Test
    void groupingIsInTheApi() {
        assertEquals("20,480", Grouping.grouped(20480, ','));
    }

    @Test
    void energyTextMatchesTheOldFormat() {
        assertEquals("9999 FE", EnergyText.format(9999));
        assertEquals(String.format("%.1f kFE", 12.345), EnergyText.format(12_345));
        assertEquals(String.format("%.1f MFE", 2.5), EnergyText.format(2_500_000));
    }
}
