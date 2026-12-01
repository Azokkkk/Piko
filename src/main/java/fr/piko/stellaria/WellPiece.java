package fr.piko.stellaria;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * La piece unique du Puits : toute l'arene, de 19 blocs de chaque cote du centre, de 3 blocs sous le dessus de la plateforme (la
 * lentille) a 5 au-dessus (les pylones). Chaque troncon n'en pose que sa part, par {@link WellLayout#place}.
 */
public class WellPiece extends StructurePiece {
    public static final int REACH = 19;
    public static final int BELOW = 3;
    public static final int ABOVE = 5;

    private final BlockPos center;

    public WellPiece(BlockPos center) {
        super(StellariaStructures.WELL_PIECE.get(), 0, box(center));
        this.center = center;
    }

    public WellPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StellariaStructures.WELL_PIECE.get(), tag);
        this.center = new BlockPos(tag.getInt("cx"), tag.getInt("cy"), tag.getInt("cz"));
    }

    public static BoundingBox box(BlockPos center) {
        return new BoundingBox(center.getX() - REACH, center.getY() - BELOW, center.getZ() - REACH,
                center.getX() + REACH, center.getY() + ABOVE, center.getZ() + REACH);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("cx", center.getX());
        tag.putInt("cy", center.getY());
        tag.putInt("cz", center.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        WellLayout.place(level, center, chunkBox, random);
    }
}
