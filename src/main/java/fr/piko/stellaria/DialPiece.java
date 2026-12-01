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
 * La piece unique du Cadran : toute l'arene, de 21 blocs de chaque cote du centre, de 2 blocs sous le disque a 2 au-dessus (les
 * socles). Chaque troncon n'en pose que sa part, par {@link DialLayout#place}.
 */
public class DialPiece extends StructurePiece {
    public static final int REACH = 21;
    public static final int BELOW = 2;
    public static final int ABOVE = 2;

    private final BlockPos center;

    public DialPiece(BlockPos center) {
        super(StellariaStructures.DIAL_PIECE.get(), 0, box(center));
        this.center = center;
    }

    public DialPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StellariaStructures.DIAL_PIECE.get(), tag);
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
        DialLayout.place(level, center, chunkBox, random);
    }
}
