package fr.piko.cable;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Cache des reseaux par monde, reconstruit paresseusement apres chaque pose/casse de cable. */
public final class CableNetworkManager {
    private static final Map<Level, Map<BlockPos, CableNetwork>> NETWORKS = new WeakHashMap<>();

    private CableNetworkManager() {}

    public static CableNetwork get(Level level, BlockPos cable) {
        Map<BlockPos, CableNetwork> byPos = NETWORKS.computeIfAbsent(level, l -> new HashMap<>());
        CableNetwork network = byPos.get(cable);
        if (network == null) {
            network = CableNetwork.build(level, cable);
            for (BlockPos pos : network.cables()) {
                byPos.put(pos, network);
            }
        }
        return network;
    }

    public static void invalidate(Level level) {
        NETWORKS.remove(level);
    }
}
