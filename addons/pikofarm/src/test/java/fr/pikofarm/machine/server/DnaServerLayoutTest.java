package fr.pikofarm.machine.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Le panneau du Serveur ADN agrandi : la recherche, la liste a icones, la jauge, les baies, les cases de fiole et l'inventaire ne se
 * chevauchent pas et restent dans le panneau ; la liste montre ses lignes entieres et garde la ligne du partage.
 */
class DnaServerLayoutTest {
    private record Box(String name, int x, int y, int w, int h) {
        boolean overlaps(Box o) {
            return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h;
        }
    }

    /** Une case de 16 pixels et son contour d'un pixel. */
    private static Box slot(String name, int x, int y) {
        return new Box(name, x - 1, y - 1, 18, 18);
    }

    private static List<Box> boxes() {
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box("recherche", DnaServerLayout.SEARCH_X, DnaServerLayout.SEARCH_Y, DnaServerLayout.LIST_W, DnaServerLayout.SEARCH_H));
        boxes.add(new Box("liste", DnaServerLayout.LIST_X, DnaServerLayout.LIST_Y, DnaServerLayout.LIST_W, DnaServerLayout.LIST_H));
        boxes.add(new Box("energie", DnaServerLayout.ENERGY_X, DnaServerLayout.ENERGY_Y, DnaServerLayout.ENERGY_W, DnaServerLayout.ENERGY_H));
        for (int bay = 0; bay < DnaServerBlockEntity.BAYS; bay++) {
            boxes.add(slot("baie " + bay, DnaServerLayout.BAY_X, DnaServerLayout.bayY(bay)));
        }
        boxes.add(slot("import", DnaServerLayout.IMPORT_X, DnaServerLayout.IMPORT_Y));
        boxes.add(slot("sortie", DnaServerLayout.OUTPUT_X, DnaServerLayout.OUTPUT_Y));
        // l'inventaire du joueur (PikoMenu.addPlayerInventory) : trois rangees a 84 + decalage, la barre rapide a 142 + decalage
        boxes.add(new Box("inventaire", 7, 84 + DnaServerLayout.INVENTORY_OFFSET - 1, 9 * 18, 3 * 18));
        boxes.add(new Box("barre rapide", 7, 142 + DnaServerLayout.INVENTORY_OFFSET - 1, 9 * 18, 18));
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
        int height = 166 + DnaServerLayout.INVENTORY_OFFSET;
        for (Box box : boxes()) {
            assertTrue(box.x >= 4 && box.y >= 4 && box.x + box.w <= 176 - 4 && box.y + box.h <= height - 4, box + " sort du panneau");
        }
        // le titre (ligne a 6, 9 pixels) passe au-dessus de la recherche
        assertTrue(DnaServerLayout.SEARCH_Y >= 6 + 9 + 1, "la recherche sous le titre");
    }

    @Test
    void theListShowsWholeRowsWithAnIconAndKeepsTheSharingLine() {
        assertTrue(DnaServerLayout.ROW >= 18, "une ligne loge une icone de 16 pixels");
        assertTrue(DnaServerLayout.ROWS >= 5, "au moins cinq lignes");
        assertEquals(DnaServerLayout.LIST_H, 2 + DnaServerLayout.ROWS * DnaServerLayout.ROW + DnaServerLayout.STATUS_H + 1,
                "les lignes, la ligne du partage et les bords remplissent la liste");
    }
}
