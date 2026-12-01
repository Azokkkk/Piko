package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import fr.piko.api.energy.EnergyBuffer;
import java.util.concurrent.atomic.AtomicInteger;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.junit.jupiter.api.Test;

class EnergyBufferTest {
    @Test
    void receiveRespectsMaxReceive() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 100, 100, () -> {});
        assertEquals(100, buffer.receiveEnergy(500, false));
        assertEquals(100, buffer.getEnergyStored());
    }

    @Test
    void simulateDoesNotChange() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 100, 100, () -> {});
        assertEquals(100, buffer.receiveEnergy(500, true));
        assertEquals(0, buffer.getEnergyStored());
    }

    @Test
    void neverExceedsCapacity() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 1000, 1000, () -> {});
        buffer.setStored(950);
        assertEquals(50, buffer.receiveEnergy(500, false));
        assertEquals(1000, buffer.getEnergyStored());
        assertEquals(0, buffer.forceInsert(10));
    }

    @Test
    void extractRespectsMaxExtract() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 1000, 40, () -> {});
        buffer.setStored(500);
        assertEquals(40, buffer.extractEnergy(100, false));
        assertEquals(460, buffer.getEnergyStored());
        assertEquals(100, buffer.forceExtract(100));
    }

    @Test
    void serializationRoundTrip() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 100, 100, () -> {});
        buffer.setStored(750);
        EnergyBuffer copy = new EnergyBuffer(1000, 100, 100, () -> {});
        copy.deserializeNBT(null, buffer.serializeNBT(null));
        assertEquals(750, copy.getEnergyStored());
    }

    @Test
    void onChangedCalledOnlyWhenValueChanges() {
        AtomicInteger calls = new AtomicInteger();
        EnergyBuffer buffer = new EnergyBuffer(1000, 100, 100, calls::incrementAndGet);
        buffer.receiveEnergy(50, false);
        buffer.receiveEnergy(50, true);
        buffer.setStored(50);
        buffer.extractEnergy(0, false);
        assertEquals(1, calls.get());
    }

    @Test
    void viewsRestrictDirection() {
        EnergyBuffer buffer = new EnergyBuffer(1000, 100, 100, () -> {});
        buffer.setStored(500);
        IEnergyStorage input = buffer.view(true, false);
        IEnergyStorage output = buffer.view(false, true);
        assertEquals(0, input.extractEnergy(50, false));
        assertEquals(0, output.receiveEnergy(50, false));
        assertFalse(input.canExtract());
        assertEquals(50, output.extractEnergy(50, false));
        assertEquals(50, input.receiveEnergy(50, false));
        assertEquals(500, buffer.getEnergyStored());
    }
}
