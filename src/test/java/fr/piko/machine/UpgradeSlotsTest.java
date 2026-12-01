package fr.piko.machine;

import fr.piko.api.machine.UpgradeMath;
import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.energy.EnergyBuffer;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import org.junit.jupiter.api.Test;

/** Les cases de cartes communes : memes limites et memes places que sur les machines de traitement. */
class UpgradeSlotsTest {
    @Test
    void limitsAreThoseOfTheProcessingMachines() {
        assertEquals(UpgradeMath.MAX_UPGRADES, UpgradeSlots.limit(PikoUpgradeTypes.SPEED));
        assertEquals(UpgradeMath.MAX_UPGRADES, UpgradeSlots.limit(PikoUpgradeTypes.EFFICIENCY));
        assertEquals(1, UpgradeSlots.limit(PikoUpgradeTypes.EJECT));
        assertEquals(UpgradeMath.MAX_CAPACITY_UPGRADES, UpgradeSlots.limit(PikoUpgradeTypes.CAPACITY));
    }

    @Test
    void eachCardHasItsPlaceInTheRightColumn() {
        assertEquals(SlotSpec.upgrade(4, MachineLayout.UPGRADE_X, MachineLayout.SPEED_UPGRADE_Y), UpgradeSlots.spec(4, PikoUpgradeTypes.SPEED));
        assertEquals(SlotSpec.upgrade(5, MachineLayout.UPGRADE_X, MachineLayout.EFFICIENCY_UPGRADE_Y),
                UpgradeSlots.spec(5, PikoUpgradeTypes.EFFICIENCY));
        assertEquals(SlotSpec.upgrade(6, MachineLayout.UPGRADE_X, MachineLayout.EJECT_UPGRADE_Y), UpgradeSlots.spec(6, PikoUpgradeTypes.EJECT));
        assertEquals(SlotSpec.upgrade(7, MachineLayout.UPGRADE_X, MachineLayout.CAPACITY_UPGRADE_Y), UpgradeSlots.spec(7, PikoUpgradeTypes.CAPACITY));
    }

    @Test
    void capacityCardsDoubleTheBufferAndTheInput() {
        EnergyBuffer energy = new EnergyBuffer(100_000, 10_000, 0, () -> {});
        UpgradeSlots.applyCapacity(energy, 100_000, 10_000, 3);
        assertEquals(800_000, energy.getMaxEnergyStored());
        assertEquals(80_000, energy.receiveEnergy(1_000_000, false));
        // plus de 4 cartes ne comptent pas
        UpgradeSlots.applyCapacity(energy, 100_000, 10_000, 9);
        assertEquals(1_600_000, energy.getMaxEnergyStored());
        energy.setStored(900_000);
        // sans carte, la reserve revient a sa base et l'energie en trop est perdue, comme sur les machines de traitement
        UpgradeSlots.applyCapacity(energy, 100_000, 10_000, 0);
        assertEquals(100_000, energy.getMaxEnergyStored());
        assertEquals(100_000, energy.getEnergyStored());
    }
}
