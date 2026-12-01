package fr.piko.menu;

import fr.piko.api.menu.SlotSpec;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MachineLayoutTest {
    private static MachineLayout layout(List<SlotSpec> slots, boolean energyBar) {
        return new MachineLayout(slots, MachineLayout.Progress.NONE, 0, 0, false, energyBar);
    }

    @Test
    void gridIsLaidOutRowByRowWithAnEighteenPixelPitch() {
        List<SlotSpec> grid = MachineLayout.grid(4, 3, 2, 10, 20, SlotSpec.Role.INPUT);
        assertEquals(6, grid.size());
        assertEquals(new SlotSpec(4, 10, 20, SlotSpec.Role.INPUT), grid.get(0));
        assertEquals(new SlotSpec(5, 28, 20, SlotSpec.Role.INPUT), grid.get(1));
        assertEquals(new SlotSpec(7, 10, 38, SlotSpec.Role.INPUT), grid.get(3));
        assertEquals(new SlotSpec(9, 46, 38, SlotSpec.Role.INPUT), grid.get(5));
    }

    @Test
    void gridKeepsTheRole() {
        assertEquals(SlotSpec.Role.OUTPUT, MachineLayout.grid(0, 1, 1, 0, 0, SlotSpec.Role.OUTPUT).getFirst().role());
    }

    @Test
    void aGridDoesNotOverlapItself() {
        assertEquals(List.of(), layout(MachineLayout.grid(0, 3, 3, 62, 17, SlotSpec.Role.INPUT), true).overlaps());
    }

    @Test
    void twoSlotsCloserThanTheirSizeOverlap() {
        List<SlotSpec> slots = List.of(SlotSpec.input(0, 40, 40), SlotSpec.input(1, 55, 40), SlotSpec.input(2, 56, 40));
        // 15 px d'ecart (0 et 1) : les cases de 16 px se chevauchent ; 16 px (0 et 2) : elles se touchent sans se chevaucher ; 1 px (1 et 2)
        assertEquals(List.of("cases 0 et 1", "cases 1 et 2"), layout(slots, false).overlaps());
    }

    @Test
    void slotsTouchingEdgesDoNotOverlap() {
        assertEquals(List.of(), layout(List.of(SlotSpec.input(0, 40, 40), SlotSpec.input(1, 56, 40), SlotSpec.input(2, 40, 56)), false).overlaps());
    }

    @Test
    void aSlotOnTheEnergyBarOverlapsOnlyWhenTheBarIsThere() {
        List<SlotSpec> slots = List.of(SlotSpec.input(0, 14, 30), SlotSpec.input(1, 62, 17));
        assertEquals(List.of("case 0 et jauge d'energie"), layout(slots, true).overlaps());
        assertEquals(List.of(), layout(slots, false).overlaps());
    }

    @Test
    void theEnergyBarEdgesAreExact() {
        // la jauge occupe x 8..19 et y 17..68 : une case qui la touche seulement a droite ou en dessous ne la chevauche pas
        List<SlotSpec> touching = new ArrayList<>(List.of(SlotSpec.input(0, 20, 17), SlotSpec.input(1, 8, 69)));
        assertEquals(List.of(), layout(touching, true).overlaps());
        assertEquals(List.of("case 0 et jauge d'energie"), layout(List.of(SlotSpec.input(0, 19, 17)), true).overlaps());
        assertEquals(List.of("case 0 et jauge d'energie"), layout(List.of(SlotSpec.input(0, 8, 68)), true).overlaps());
    }

    @Test
    void anEmptyLayoutOverlapsNothing() {
        assertEquals(List.of(), MachineLayout.energyOnly().overlaps());
    }
}
