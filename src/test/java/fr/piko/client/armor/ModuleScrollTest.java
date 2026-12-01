package fr.piko.client.armor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Le defilement des listes de modules : six lignes visibles, jamais au-dela de la fin. */
class ModuleScrollTest {
    @Test
    void scrollStaysInsideTheList() {
        assertEquals(2, ModuleScroll.clamp(5, 8, 6), "huit modules : au plus deux lignes de decalage");
        assertEquals(0, ModuleScroll.clamp(-1, 8, 6), "pas de decalage negatif");
        assertEquals(0, ModuleScroll.clamp(3, 4, 6), "une liste qui tient ne defile pas");
        assertEquals(1, ModuleScroll.clamp(1, 7, 6), "sept modules : une ligne");
    }

    @Test
    void wheelMovesOneRowAtATime() {
        assertEquals(1, ModuleScroll.scrolled(0, -1.0, 8, 6), "molette vers le bas : une ligne plus loin");
        assertEquals(0, ModuleScroll.scrolled(1, 1.0, 8, 6), "molette vers le haut : une ligne plus haut");
        assertEquals(2, ModuleScroll.scrolled(2, -3.0, 8, 6), "bloque a la fin");
    }

    @Test
    void visibleEndCoversTheWindow() {
        assertEquals(6, ModuleScroll.end(0, 8, 6));
        assertEquals(8, ModuleScroll.end(2, 8, 6));
        assertEquals(4, ModuleScroll.end(0, 4, 6));
    }
}
