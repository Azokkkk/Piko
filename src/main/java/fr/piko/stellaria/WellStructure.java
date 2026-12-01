package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Le Puits : l'arene du Devoreur d'etoiles, une plateforme de pierre d'horizon dans le vide de Stellaria, dont le dessus est a Y 24.
 * Il faut du vide libre autour : la colonne du centre vide de Y 5 a Y 70, et huit autres colonnes vides aussi, a 19 blocs du centre
 * (les quatre axes) ou en (13, 13) (les quatre diagonales). Le centre est le milieu du troncon de la case ; sans vide libre, pas de
 * Puits dans cette case.
 */
public class WellStructure extends Structure {
    public static final MapCodec<WellStructure> CODEC = simpleCodec(WellStructure::new);
    public static final int FLOOR_Y = 24;
    public static final int OPEN_FROM_Y = 5;
    public static final int OPEN_TO_Y = 70;
    /** Distance des colonnes de garde sur les axes : un bloc au-dela de l'anneau 18. */
    private static final int AXIS = WellPiece.REACH;
    /** Ecart des colonnes de garde en diagonale : 13 x 13 vaut 18,4 blocs, comme sur les axes (anneau 18, au bord). */
    private static final int DIAGONAL = 13;

    public WellStructure(StructureSettings settings) {
        super(settings);
    }

    /** Les huit colonnes de garde autour du centre : nord, est, sud, ouest a 19 blocs, puis les quatre diagonales. */
    public static List<BlockPos> guards(BlockPos center) {
        List<BlockPos> guards = new ArrayList<>();
        guards.add(center.north(AXIS));
        guards.add(center.east(AXIS));
        guards.add(center.south(AXIS));
        guards.add(center.west(AXIS));
        guards.add(center.offset(DIAGONAL, 0, DIAGONAL));
        guards.add(center.offset(-DIAGONAL, 0, DIAGONAL));
        guards.add(center.offset(DIAGONAL, 0, -DIAGONAL));
        guards.add(center.offset(-DIAGONAL, 0, -DIAGONAL));
        return guards;
    }

    /**
     * Le centre du Puits pour la case dont le milieu est ({@code midX}, {@code midZ}) : ce milieu, a Y 24, si la colonne du centre et
     * les huit colonnes de garde sont vides de Y 5 a Y 70 ; vide sinon. On lit d'abord la colonne du centre. {@code columns} donne la
     * colonne de bruit en (x, z).
     */
    public static Optional<BlockPos> pickCenter(int midX, int midZ, BiFunction<Integer, Integer, BlockColumn> columns) {
        BlockPos center = new BlockPos(midX, FLOOR_Y, midZ);
        if (AbyssLayout.openColumn(columns.apply(center.getX(), center.getZ()), OPEN_FROM_Y, OPEN_TO_Y)
                && guards(center).stream().allMatch(guard -> AbyssLayout.openColumn(columns.apply(guard.getX(), guard.getZ()), OPEN_FROM_Y, OPEN_TO_Y))) {
            return Optional.of(center);
        }
        return Optional.empty();
    }

    /** Le centre de la case {@code chunk}, lu dans le bruit du generateur : la generation et l'astrolabe se mettent d'accord par la. */
    public static Optional<BlockPos> centerIn(ChunkPos chunk, ChunkGenerator generator, LevelHeightAccessor height, RandomState random) {
        return pickCenter(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), (x, z) -> generator.getBaseColumn(x, z, height, random));
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return centerIn(context.chunkPos(), context.chunkGenerator(), context.heightAccessor(), context.randomState())
                .map(center -> new GenerationStub(center, builder -> builder.addPiece(new WellPiece(center))));
    }

    @Override
    public StructureType<?> type() {
        return StellariaStructures.GRAVITY_WELL_TYPE.get();
    }
}
