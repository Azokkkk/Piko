package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import fr.piko.api.autocraft.ChemicalPort;
import fr.piko.api.autocraft.MachineAccess;
import fr.piko.api.autocraft.MachineAdapter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MachineAdaptersTest {
    private static final ChemicalPort PORT = new ChemicalPort() {
        @Override
        public long insert(ResourceLocation id, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public long extract(ResourceLocation id, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public boolean holds(ResourceLocation id) {
            return false;
        }
    };

    private static MachineAdapter withPriority(int priority) {
        return new MachineAdapter() {
            @Override
            public MachineAccess access(net.minecraft.world.level.Level level, BlockPos pos, Direction touched) {
                return null;
            }

            @Override
            public int priority() {
                return priority;
            }
        };
    }

    @Test
    void orderedByPriorityThenId() {
        MachineAdapter bx = withPriority(0);
        MachineAdapter az = withPriority(5);
        MachineAdapter ay = withPriority(0);
        Map<ResourceLocation, MachineAdapter> all = new LinkedHashMap<>();
        all.put(ResourceLocation.parse("b:x"), bx);
        all.put(ResourceLocation.parse("a:z"), az);
        all.put(ResourceLocation.parse("a:y"), ay);
        assertEquals(List.of(az, ay, bx), MachineAdapters.ordered(all));
    }

    @Test
    void firstNonEmptyAccessWins() {
        MachineAccess wanted = new MachineAccess(null, null, PORT);
        List<MachineAdapter> adapters = List.of(
                (level, pos, touched) -> null,
                (level, pos, touched) -> new MachineAccess(null, null, null),
                (level, pos, touched) -> wanted);
        assertSame(wanted, MachineAdapters.access(null, BlockPos.ZERO, Direction.NORTH, adapters));
    }

    @Test
    void throwingAdapterIsSkipped() {
        MachineAccess wanted = new MachineAccess(null, null, PORT);
        List<MachineAdapter> adapters = List.of(
                (level, pos, touched) -> {
                    throw new IllegalStateException("addon fautif");
                },
                (level, pos, touched) -> wanted);
        assertSame(wanted, MachineAdapters.access(null, BlockPos.ZERO, Direction.NORTH, adapters));
    }

    @Test
    void noAdapterGivesNull() {
        assertNull(MachineAdapters.access(null, BlockPos.ZERO, Direction.NORTH, List.of()));
    }
}
