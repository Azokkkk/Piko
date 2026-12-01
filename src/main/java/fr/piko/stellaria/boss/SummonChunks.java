package fr.piko.stellaria.boss;

import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;

/**
 * Ce que les invocations des boss (Couronne, Abime, Cadran, Puits) partagent : avant d'appeler un boss, savoir si les entites des chunks
 * autour du point d'appel sont chargees. Le niveau ne charge les entites d'un chunk qu'apres le chunk, et {@code getEntitiesOfClass} ne
 * voit pas ce qui n'est pas charge : un boss deja la pourrait ne pas se voir.
 */
public final class SummonChunks {
    private SummonChunks() {}

    /**
     * Les entites de chaque chunk a {@code range} blocs ou moins de {@code pos} (le carre qui couvre la boite de recherche
     * {@code new AABB(pos).inflate(range)}) sont-elles chargees ? {@code entitiesLoaded} le dit pour un chunk, sa position en long
     * ({@link ChunkPos#asLong}).
     */
    public static boolean entitiesLoadedAround(BlockPos pos, int range, LongPredicate entitiesLoaded) {
        int minX = SectionPos.blockToSectionCoord(pos.getX() - range), maxX = SectionPos.blockToSectionCoord(pos.getX() + range);
        int minZ = SectionPos.blockToSectionCoord(pos.getZ() - range), maxZ = SectionPos.blockToSectionCoord(pos.getZ() + range);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!entitiesLoaded.test(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }
}
