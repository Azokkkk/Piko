package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import org.junit.jupiter.api.Test;

/** Le bloc-entite alimente de l'API : c'est celui des machines de Piko, et il sauvegarde sous les memes cles qu'avant. */
class PoweredBaseTest {
    private static final HolderLookup.Provider REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    @Test
    void energyComponentIsPikos() {
        assertSame(PikoDataComponents.ENERGY.get(), PikoComponents.ENERGY.get());
    }

    @Test
    void pikoMachinesUseTheApiBase() {
        assertTrue(fr.piko.api.machine.PoweredBlockEntity.class.isAssignableFrom(ProcessingMachineBlockEntity.class));
    }

    @Test
    void savesEnergyUnderTheSameKey() {
        ProcessingMachineBlockEntity machine = new ProcessingMachineBlockEntity(BlockPos.ZERO, PikoBlocks.CRUSHER.get().defaultBlockState());
        machine.getEnergy().setStored(1234);
        assertEquals(1234, machine.saveWithoutMetadata(REGISTRIES).getInt("energy"));
    }
}
