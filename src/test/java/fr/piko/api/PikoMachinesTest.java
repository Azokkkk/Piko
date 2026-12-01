package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.MachineType;
import fr.piko.api.machine.PikoMachines;
import fr.piko.machine.MachineKind;
import fr.piko.machine.PikoMachineTypes;
import fr.piko.machine.ProcessingMachineBlock;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import org.junit.jupiter.api.Test;

/** La machine simple d'addon : Piko installe sa fabrique une seule fois, et ses propres machines passent par elle. */
class PikoMachinesTest {
    @Test
    void installIsOneShot() {
        assertThrows(IllegalStateException.class, () -> PikoMachines.install((type, properties) -> null));
    }

    @Test
    void pikoMachinesComeFromTheFactory() {
        assertTrue(PikoBlocks.CRUSHER.get() instanceof ProcessingMachineBlock);
        assertEquals(PikoMachineTypes.CRUSHER.getKey(), PikoBlocks.CRUSHER.get().type());
        assertTrue(PikoMachines.isInstalled());
    }

    @Test
    void unknownTypeNamesTheKey() {
        ResourceKey<MachineType> unknown = ResourceKey.create(PikoRegistries.MACHINE_TYPE_KEY,
                ResourceLocation.fromNamespaceAndPath("exemple", "rien"));
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> MachineKind.of(unknown));
        assertTrue(error.getMessage().contains("exemple:rien"), error.getMessage());
    }

    @Test
    void propertiesMatchPiko() throws ReflectiveOperationException {
        float crusher = PikoBlocks.CRUSHER.get().defaultBlockState().getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        // les champs des proprietes ne sont pas publics : la durete se lit par reflexion (noms officiels en jeu de dev)
        java.lang.reflect.Field destroyTime = net.minecraft.world.level.block.state.BlockBehaviour.Properties.class.getDeclaredField("destroyTime");
        destroyTime.setAccessible(true);
        assertEquals(crusher, destroyTime.getFloat(PikoMachines.properties()));
    }
}
