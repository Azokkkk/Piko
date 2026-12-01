package fr.piko.machine;

import fr.piko.api.machine.MachineTier;

import fr.piko.api.machine.TierMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Les cases des traitements ajoutes par les paliers : apres les cases actuelles (une machine sauvegardee retrouve ses objets, entonnoirs et
 * fournisseurs visent les memes cases), une entree et une sortie par traitement, en colonnes dans l'ecran habituel de 176 pixels.
 */
class MachineKindTierTest {
    /** Les machines dont les paliers ajoutent des colonnes : toutes sauf l'assembleur de circuits, qui fait des lots. */
    private static final List<MachineKind> COLUMNS = List.of(MachineKind.of(PikoMachineTypes.CRUSHER), MachineKind.of(PikoMachineTypes.PURIFIER), MachineKind.of(PikoMachineTypes.ELECTRIC_FURNACE),
            MachineKind.of(PikoMachineTypes.ELECTRIC_PRESS), MachineKind.of(PikoMachineTypes.ALLOY_SMELTER), MachineKind.of(PikoMachineTypes.TRANSMUTER));

    @Test
    void everyProcessingMachineTakesATierKit() {
        for (MachineKind kind : MachineKind.all()) {
            assertTrue(kind.tiered(), kind.id());
            assertEquals(COLUMNS.contains(kind), kind.columns(), kind.id());
        }
        assertEquals(TierMode.BATCH, MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).tiers());
    }

    @Test
    void onlyTheSingleInputMachinesSort() {
        for (MachineKind kind : MachineKind.all()) {
            assertEquals(kind.columns() && kind.inputs() == 1, kind.sorts(), kind.id());
        }
    }

    @Test
    void theFirstProcessKeepsTheSlotsOfTodayAndTheOthersComeAfter() {
        MachineKind crusher = MachineKind.of(PikoMachineTypes.CRUSHER);
        assertEquals(0, crusher.processInput(0));
        assertEquals(crusher.outputSlot(), crusher.processOutput(0));
        // aujourd'hui : entree 0, sortie 1, cartes 2 a 5 ; les traitements 2 a 7 viennent apres, entree puis sortie
        assertEquals(6, crusher.processInput(1));
        assertEquals(7, crusher.processOutput(1));
        assertEquals(16, crusher.processInput(6));
        assertEquals(17, crusher.processOutput(6));
        assertEquals(18, crusher.slotCount());
    }

    /** La formule a plusieurs entrees donne, pour une entree, exactement les cases un broyeur sauve depuis retrouve tout. */
    @Test
    void singleInputMachinesKeepTheSlotsOfLot4() {
        for (MachineKind kind : MachineKind.all()) {
            if (kind.inputs() != 1) {
                continue;
            }
            for (int process = 1; process < MachineTier.MAX_PROCESSES; process++) {
                assertEquals(kind.inputs() + 5 + 2 * (process - 1), kind.processInput(process), kind.id() + " " + process);
                assertEquals(kind.processInput(process), kind.processInput(process, 0), kind.id() + " " + process);
                assertEquals(kind.inputs() + 6 + 2 * (process - 1), kind.processOutput(process), kind.id() + " " + process);
            }
            assertEquals(kind.inputs() + 5 + 2 * (MachineTier.MAX_PROCESSES - 1), kind.slotCount(), kind.id());
        }
    }

    @Test
    void twoInputMachinesPutTheirNewProcessesAfterTheirCards() {
        for (MachineKind kind : List.of(MachineKind.of(PikoMachineTypes.ALLOY_SMELTER), MachineKind.of(PikoMachineTypes.TRANSMUTER))) {
            // aujourd'hui : entrees 0 et 1, sortie 2, cartes 3 a 6 ; puis deux entrees et une sortie par traitement
            assertEquals(0, kind.processInput(0, 0));
            assertEquals(1, kind.processInput(0, 1));
            assertEquals(2, kind.processOutput(0));
            assertEquals(6, kind.capacitySlot());
            assertEquals(7, kind.processInput(1, 0));
            assertEquals(8, kind.processInput(1, 1));
            assertEquals(9, kind.processOutput(1));
            assertEquals(10, kind.processInput(2, 0));
            assertEquals(22, kind.processInput(6, 0));
            assertEquals(23, kind.processInput(6, 1));
            assertEquals(24, kind.processOutput(6));
            assertEquals(25, kind.slotCount());
        }
    }

    @Test
    void everySlotHasOneUseAndTheOldOnesDoNotMove() {
        for (MachineKind kind : MachineKind.all()) {
            int before = kind.inputs() + 5; // les cases d'avant les paliers : entrees, sortie, quatre cartes
            Set<Integer> used = new HashSet<>();
            for (int i = 0; i < kind.inputs(); i++) {
                assertEquals(i, kind.processInput(0, i), kind.id());
                used.add(i);
            }
            used.addAll(List.of(kind.outputSlot(), kind.speedSlot(), kind.efficiencySlot(), kind.ejectSlot(), kind.capacitySlot()));
            assertEquals(before, used.size(), kind.id());
            assertTrue(used.stream().allMatch(slot -> slot < before), kind.id());
            for (int process = 1; kind.columns() && process < MachineTier.MAX_PROCESSES; process++) {
                for (int i = 0; i < kind.inputs(); i++) {
                    assertTrue(kind.processInput(process, i) >= before && used.add(kind.processInput(process, i)), kind.id() + " " + process);
                }
                assertTrue(kind.processOutput(process) >= before && used.add(kind.processOutput(process)), kind.id() + " " + process);
            }
            assertEquals(kind.slotCount(), used.size(), kind.id() + " : chaque case sert, une seule fois");
        }
    }

    @Test
    void theCircuitAssemblerKeepsItsSlotCount() {
        assertEquals(MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).inputs() + 5, MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).slotCount());
    }

    @Test
    void theBaseScreenIsUnchanged() {
        for (MachineKind kind : MachineKind.all()) {
            assertEquals(kind.layout(), kind.layout(MachineTier.BASE), kind.id());
        }
        MachineLayout crusher = MachineKind.of(PikoMachineTypes.CRUSHER).layout();
        assertEquals(List.of(SlotSpec.input(0, 56, 35), SlotSpec.output(1, 116, 35),
                SlotSpec.upgrade(2, MachineLayout.UPGRADE_X, MachineLayout.SPEED_UPGRADE_Y),
                SlotSpec.upgrade(3, MachineLayout.UPGRADE_X, MachineLayout.EFFICIENCY_UPGRADE_Y),
                SlotSpec.upgrade(4, MachineLayout.UPGRADE_X, MachineLayout.EJECT_UPGRADE_Y),
                SlotSpec.upgrade(5, MachineLayout.UPGRADE_X, MachineLayout.CAPACITY_UPGRADE_Y)), crusher.slots());
        assertEquals(MachineLayout.Progress.ARROW, crusher.progress());
        assertEquals(80, crusher.progressX());
    }

    @Test
    void theCircuitAssemblerShowsItsBaseScreenAtAnyTier() {
        for (MachineTier tier : MachineTier.values()) {
            assertEquals(MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).layout(), MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).layout(tier), tier.getSerializedName());
            assertEquals(0, MachineKind.of(PikoMachineTypes.CIRCUIT_ASSEMBLER).extraHeight(tier));
        }
    }

    @Test
    void aSecondInputAddsOneRowToTheScreenOfATier() {
        for (MachineKind kind : MachineKind.all()) {
            assertEquals(0, kind.extraHeight(MachineTier.BASE), kind.id());
        }
        assertEquals(0, MachineKind.of(PikoMachineTypes.CRUSHER).extraHeight(MachineTier.ULTIMATE));
        assertEquals(MachineLayout.SLOT_PITCH, MachineKind.of(PikoMachineTypes.ALLOY_SMELTER).extraHeight(MachineTier.ADVANCED));
        assertEquals(MachineLayout.SLOT_PITCH, MachineKind.of(PikoMachineTypes.TRANSMUTER).extraHeight(MachineTier.ULTIMATE));
    }

    @Test
    void eachTierShowsOneColumnPerProcess() {
        for (MachineKind kind : COLUMNS) {
            for (MachineTier tier : List.of(MachineTier.ADVANCED, MachineTier.ELITE, MachineTier.ULTIMATE)) {
                MachineLayout layout = kind.layout(tier);
                String where = kind.id() + " " + tier.getSerializedName();
                assertEquals(List.of(), layout.overlaps(), where);
                assertEquals(MachineLayout.Progress.COLUMNS, layout.progress(), where);
                List<SlotSpec> inputs = layout.slots().stream().filter(slot -> slot.role() == SlotSpec.Role.INPUT).toList();
                List<SlotSpec> outputs = layout.slots().stream().filter(slot -> slot.role() == SlotSpec.Role.OUTPUT).toList();
                assertEquals(tier.processes() * kind.inputs(), inputs.size(), where);
                assertEquals(tier.processes(), outputs.size(), where);
                assertEquals(4, layout.slots().stream().filter(slot -> slot.role() == SlotSpec.Role.UPGRADE).count(), where);
                Set<Integer> indexes = new HashSet<>();
                for (SlotSpec slot : layout.slots()) {
                    assertTrue(indexes.add(slot.index()) && slot.index() < kind.slotCount(), where + " case " + slot.index());
                }
                for (int process = 0; process < tier.processes(); process++) {
                    SlotSpec out = outputs.get(process);
                    assertEquals(kind.processOutput(process), out.index(), where + " sortie " + process);
                    for (int i = 0; i < kind.inputs(); i++) {
                        SlotSpec in = inputs.get(process * kind.inputs() + i);
                        assertEquals(kind.processInput(process, i), in.index(), where + " entree " + process + "." + i);
                        assertEquals(in.x(), out.x(), where + " colonne " + process);
                        assertEquals(MachineLayout.ENERGY_BAR_Y + i * MachineLayout.SLOT_PITCH, in.y(), where + " les entrees l'une sous l'autre");
                        // a droite de la jauge d'energie, a gauche des cartes
                        assertTrue(in.x() >= 20 && in.x() + MachineLayout.SLOT_SIZE + 2 <= MachineLayout.UPGRADE_X, where + " " + in);
                    }
                    SlotSpec last = inputs.get(process * kind.inputs() + kind.inputs() - 1);
                    assertTrue(last.y() + MachineLayout.SLOT_PITCH < out.y(), where + " la fleche passe entre la derniere entree et la sortie " + process);
                    // au-dessus du titre de l'inventaire (y 72, plus la rangee ajoutee pour une seconde entree)
                    assertTrue(out.y() + MachineLayout.SLOT_SIZE <= 70 + kind.extraHeight(tier), where + " " + out);
                    if (process > 0) {
                        assertTrue(out.x() > outputs.get(process - 1).x(), where + " les colonnes vont de gauche a droite");
                    }
                }
            }
        }
    }

    @Test
    void theBaseLayoutHasNoColumns() {
        assertFalse(MachineKind.of(PikoMachineTypes.CRUSHER).layout().progress() == MachineLayout.Progress.COLUMNS);
    }
}
