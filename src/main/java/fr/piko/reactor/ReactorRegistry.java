package fr.piko.reactor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Reacteurs formes de chaque niveau, avec leur cube. Un bloc de coque pose ou retire previent ainsi son controleur, qui se reverifie au
 * prochain multiple de 20 ticks au lieu d'attendre sa verification de routine (toutes les 100 ticks).
 */
public final class ReactorRegistry {
    private static final Map<Level, Map<BlockPos, ReactorScan>> FORMED = new WeakHashMap<>();

    private ReactorRegistry() {}

    static void put(Level level, BlockPos controller, ReactorScan scan) {
        FORMED.computeIfAbsent(level, l -> new HashMap<>()).put(controller.immutable(), scan);
    }

    static void remove(Level level, BlockPos controller) {
        Map<BlockPos, ReactorScan> reactors = FORMED.get(level);
        if (reactors != null) {
            reactors.remove(controller);
        }
    }

    /** Un bloc a change en {@code pos} : les reacteurs formes dont le cube le contient se reverifient bientot. */
    public static void changed(Level level, BlockPos pos) {
        Map<BlockPos, ReactorScan> reactors = level.isClientSide ? null : FORMED.get(level);
        if (reactors == null) {
            return;
        }
        for (var entry : List.copyOf(reactors.entrySet())) {
            if (entry.getValue().contains(pos) && level.isLoaded(entry.getKey())
                    && level.getBlockEntity(entry.getKey()) instanceof ReactorControllerBlockEntity controller) {
                controller.markDirty();
            }
        }
    }
}
