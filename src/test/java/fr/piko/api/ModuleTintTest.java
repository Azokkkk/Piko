package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.module.ModuleHost;
import fr.piko.api.machine.module.ModuleLinks;
import fr.piko.api.machine.module.ModuleTint;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** La couleur d'un module : grise s'il est seul, celle de la famille de sa machine s'il est relie. */
class ModuleTintTest {
    private static final BlockPos HOST = new BlockPos(0, 0, 0);
    private static final MachineFamily FAMILY = new MachineFamily(0x123456, 0xFFFFFF, 0);

    @Test
    void unlinkedIsGrey() {
        assertEquals(ModuleTint.UNLINKED, ModuleTint.color(false, Set.of(HOST), pos -> Optional.of(FAMILY)));
        assertEquals(0x5A5F66, ModuleTint.UNLINKED);
    }

    @Test
    void linkedTakesTheFamilyAccent() {
        assertEquals(0x123456, ModuleTint.color(true, Set.of(HOST), pos -> pos.equals(HOST) ? Optional.of(FAMILY) : Optional.empty()));
    }

    @Test
    void linkedWithoutFamilyFallsBack() {
        assertEquals(ModuleTint.FALLBACK, ModuleTint.color(true, Set.of(HOST), pos -> Optional.empty()));
        assertEquals(ModuleTint.FALLBACK, ModuleTint.color(true, Set.of(), pos -> Optional.of(FAMILY)));
        assertEquals(0x3EC9D5, ModuleTint.FALLBACK);
    }

    @Test
    void twoHostsFallBack() {
        assertEquals(ModuleTint.FALLBACK, ModuleTint.color(true, Set.of(HOST, HOST.above()), pos -> Optional.of(FAMILY)));
    }

    @Test
    void theDefaultHostHasNoFamily() {
        ModuleHost host = new ModuleHost() {
            @Override
            public int moduleQuality() {
                return 1;
            }

            @Override
            public ModuleLinks.Links modules() {
                return ModuleLinks.Links.NONE;
            }

            @Override
            public void setModules(ModuleLinks.Links links) {}
        };
        assertEquals(Optional.empty(), host.moduleFamily());
    }
}
