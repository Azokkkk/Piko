package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Le choix de la case du clic molette avec le terminal sans fil ({@link WirelessPick#placement}) : jamais d'objet ecrase. */
class WirelessPickTest {
    /** Les cases vides parmi les 36 ; toutes les autres sont pleines. */
    private static IntPredicate emptyOnly(Integer... slots) {
        Set<Integer> empty = Set.of(slots);
        return empty::contains;
    }

    /** Toutes les cases vides sauf celles-ci. */
    private static IntPredicate fullOnly(Integer... slots) {
        Set<Integer> full = Set.of(slots);
        return slot -> !full.contains(slot);
    }

    @Test
    void theSelectedSlotWhenItIsEmpty() {
        assertEquals(new WirelessPick.Placement(4, -1), WirelessPick.placement(4, fullOnly(0, 1, 2, 3, 5)));
    }

    /** Case choisie occupee : la premiere case vide de la barre en partant d'elle, vers la droite, en revenant au debut. */
    @Test
    void theNextEmptyHotbarSlotFromTheSelectedOne() {
        assertEquals(new WirelessPick.Placement(6, -1), WirelessPick.placement(3, emptyOnly(1, 6, 20)));
        assertEquals(new WirelessPick.Placement(1, -1), WirelessPick.placement(7, emptyOnly(1, 2, 20)));
        assertEquals(new WirelessPick.Placement(0, -1), WirelessPick.placement(8, emptyOnly(0, 20)));
    }

    /** Barre pleine : l'objet tenu part dans la premiere case vide des trois rangees, la pile prend sa place. */
    @Test
    void theHeldItemMovesToTheInventoryWhenTheHotbarIsFull() {
        assertEquals(new WirelessPick.Placement(2, 17), WirelessPick.placement(2, emptyOnly(17, 30)));
        assertEquals(new WirelessPick.Placement(8, 35), WirelessPick.placement(8, emptyOnly(35)));
    }

    /** 36 cases pleines : rien. La seconde main (40) et l'armure ne comptent pas. */
    @Test
    void nothingWhenTheInventoryIsFull() {
        assertNull(WirelessPick.placement(0, emptyOnly(36, 37, 38, 39, 40)));
        assertNull(WirelessPick.placement(5, slot -> false));
    }

    /** Une case choisie hors de la barre (client modifie, ou donnee abimee) se lit comme la case 0. */
    @Test
    void anInvalidSelectedSlotReadsAsTheFirst() {
        assertEquals(new WirelessPick.Placement(0, -1), WirelessPick.placement(12, emptyOnly(0, 12)));
        assertEquals(new WirelessPick.Placement(0, 9), WirelessPick.placement(-1, emptyOnly(9)));
    }

    /** Le choix rendu est toujours une case vide, ou une case de la barre dont l'objet part vers une case vide des rangees. */
    @Test
    void neverOverwritesAnything() {
        for (int selected = 0; selected < 9; selected++) {
            for (int free = 0; free < 36; free++) {
                IntPredicate empty = emptyOnly(free);
                WirelessPick.Placement placement = WirelessPick.placement(selected, empty);
                Set<Integer> targets = IntStream.of(placement.moveTo() >= 0 ? placement.moveTo() : placement.selected())
                        .boxed().collect(Collectors.toSet());
                assertEquals(Set.of(free), targets, "la case vide " + free + ", choisie " + selected);
                if (placement.moveTo() >= 0) {
                    assertEquals(selected, placement.selected(), "la pile prend la place de l'objet tenu");
                }
            }
        }
    }
}
