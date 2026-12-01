package fr.pikofarm.machine.synthesizer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Le synthetiseur agrandi : la bande du nom de la cible court sous la machine, entre ses deux fleches ; rien ne se chevauche, tout
 * reste dans le panneau, et le nom a la place d'un nom courant (« Poudre de redstone », une centaine de pixels) en taille normale.
 */
class SynthesizerLayoutTest {
    private record Box(String name, int x, int y, int w, int h) {
        boolean overlaps(Box o) {
            return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h;
        }
    }

    private static Box slot(String name, int x, int y) {
        return new Box(name, x - 1, y - 1, 18, 18);
    }

    private static List<Box> boxes() {
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box("energie", SynthesizerLayout.ENERGY_X, SynthesizerLayout.ENERGY_Y, SynthesizerLayout.ENERGY_W, SynthesizerLayout.ENERGY_H));
        boxes.add(slot("fiole", SynthesizerLayout.VIAL_X, SynthesizerLayout.VIAL_Y));
        boxes.add(slot("matiere", SynthesizerLayout.MATTER_X, SynthesizerLayout.MATTER_Y));
        boxes.add(slot("catalyseur", SynthesizerLayout.CATALYST_X, SynthesizerLayout.CATALYST_Y));
        boxes.add(slot("sortie", SynthesizerLayout.OUTPUT_X, SynthesizerLayout.OUTPUT_Y));
        boxes.add(slot("dechets", SynthesizerLayout.WASTE_X, SynthesizerLayout.WASTE_Y));
        boxes.add(new Box("reserve", SynthesizerLayout.GAUGE_X, SynthesizerLayout.GAUGE_Y, SynthesizerLayout.GAUGE_W, SynthesizerLayout.GAUGE_H));
        // la chambre et son trait de progression, juste dessous
        boxes.add(new Box("chambre", SynthesizerLayout.CHAMBER_X, SynthesizerLayout.CHAMBER_Y, SynthesizerLayout.CHAMBER_W,
                SynthesizerLayout.CHAMBER_H + 1));
        boxes.add(new Box("precedent", SynthesizerLayout.PREV_X, SynthesizerLayout.BAND_Y, SynthesizerLayout.BUTTON_W, SynthesizerLayout.BAND_H));
        boxes.add(new Box("nom", SynthesizerLayout.NAME_X, SynthesizerLayout.BAND_Y, SynthesizerLayout.NAME_W, SynthesizerLayout.BAND_H));
        boxes.add(new Box("suivant", SynthesizerLayout.NEXT_X, SynthesizerLayout.BAND_Y, SynthesizerLayout.BUTTON_W, SynthesizerLayout.BAND_H));
        int offset = SynthesizerLayout.INVENTORY_OFFSET;
        // le mot « Inventaire » (9 pixels a imageHeight - 94), puis l'inventaire et la barre rapide
        boxes.add(new Box("titre de l'inventaire", 8, 166 + offset - 94, 60, 9));
        boxes.add(new Box("inventaire", 7, 84 + offset - 1, 9 * 18, 3 * 18));
        boxes.add(new Box("barre rapide", 7, 142 + offset - 1, 9 * 18, 18));
        return boxes;
    }

    @Test
    void nothingOverlaps() {
        List<Box> boxes = boxes();
        for (int i = 0; i < boxes.size(); i++) {
            for (int j = i + 1; j < boxes.size(); j++) {
                assertFalse(boxes.get(i).overlaps(boxes.get(j)), boxes.get(i) + " chevauche " + boxes.get(j));
            }
        }
    }

    @Test
    void everythingStaysInThePanel() {
        int height = 166 + SynthesizerLayout.INVENTORY_OFFSET;
        for (Box box : boxes()) {
            assertTrue(box.x >= 4 && box.y >= 4 && box.x + box.w <= 176 - 4 && box.y + box.h <= height - 4, box + " sort du panneau");
        }
    }

    @Test
    void theNameHasRoomForACommonNameAtFullSize() {
        assertTrue(SynthesizerLayout.NAME_ROOM >= 100, "place du nom : " + SynthesizerLayout.NAME_ROOM);
        assertTrue(SynthesizerLayout.BAND_H >= 18, "la bande loge une icone de 16 pixels");
    }
}
