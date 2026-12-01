package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.piko.api.machine.MachineFamily;
import fr.piko.machine.PikoMachineFamilies;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Les familles de machines : Piko range les siennes dans le registre, une couleur hors de 24 bits est refusee. */
class MachineFamilyTest {
    @Test
    void pikoRegistersItsFiveFamilies() {
        assertEquals(Set.of("transformation", "heat", "chemistry", "storage", "stellaria"),
                PikoRegistries.MACHINE_FAMILIES.keySet().stream().filter(k -> k.getNamespace().equals("piko"))
                        .map(ResourceLocation::getPath).collect(Collectors.toSet()));
        assertEquals(0x3EC9D5, PikoMachineFamilies.TRANSFORMATION.get().accent());
        assertEquals(0xA35CFF, PikoMachineFamilies.STORAGE.get().accent());
    }

    @Test
    void colourOutOfRangeRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MachineFamily(0x1000000, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new MachineFamily(0, -1, 0));
    }
}
