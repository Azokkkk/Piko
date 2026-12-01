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
 * La piece unique de l'Abime : toute l'arene, de 27 blocs de chaque cote de l'autel, de 2 blocs sous lui a 33 au-dessus (le haut
 * du rocher renverse). Chaque troncon n'en pose que sa part, par {@link AbyssLayout#place}.
 */
public class AbyssPiece extends StructurePiece {
    public static final int REACH = 27;
    public static final int BELOW = 2;
    public static final int ABOVE = 33;

    private final BlockPos altar;

    public AbyssPiece(BlockPos altar) {
        super(StellariaStructures.ABYSS_PIECE.get(), 0, box(altar));
        this.altar = altar;
    }

    public AbyssPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StellariaStructures.ABYSS_PIECE.get(), tag);
        this.altar = new BlockPos(tag.getInt("ax"), tag.getInt("ay"), tag.getInt("az"));
    }

    public static BoundingBox box(BlockPos altar) {
        return new BoundingBox(altar.getX() - REACH, altar.getY() - BELOW, altar.getZ() - REACH,
                altar.getX() + REACH, altar.getY() + ABOVE, altar.getZ() + REACH);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("ax", altar.getX());
        tag.putInt("ay", altar.getY());
        tag.putInt("az", altar.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        AbyssLayout.place(level, altar, chunkBox, random);
    }
}
