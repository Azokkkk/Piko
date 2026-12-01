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
 * La Couronne celeste : l'arene de l'Etoile mourante, un anneau de pierre dans le ciel de Stellaria, dont le dessus est a Y 231. Il
 * faut du ciel libre autour : la colonne du centre vide de Y 215 a Y 250, et huit autres colonnes vides aussi, a 16 blocs du centre
 * (les quatre axes et les quatre diagonales). Le centre est le milieu du troncon de la case ; sans ciel libre, pas de Couronne dans cette case.
 */
public class CrownStructure extends Structure {
    public static final MapCodec<CrownStructure> CODEC = simpleCodec(CrownStructure::new);
    public static final int RING_Y = 231;
    public static final int OPEN_FROM_Y = 215;
    public static final int OPEN_TO_Y = 250;
    /** Ecart des colonnes de garde en diagonale : 16 blocs du centre, comme sur les axes (11 x 11 vaut 15,6). */
    private static final int DIAGONAL = 11;

    public CrownStructure(StructureSettings settings) {
        super(settings);
    }

    /** Les huit colonnes de garde autour du centre : nord, est, sud, ouest a 16 blocs, puis les quatre diagonales. */
    public static List<BlockPos> guards(BlockPos center) {
        List<BlockPos> guards = new ArrayList<>();
        guards.add(center.north(CrownLayout.RING_OUTER));
        guards.add(center.east(CrownLayout.RING_OUTER));
        guards.add(center.south(CrownLayout.RING_OUTER));
        guards.add(center.west(CrownLayout.RING_OUTER));
        guards.add(center.offset(DIAGONAL, 0, DIAGONAL));
        guards.add(center.offset(-DIAGONAL, 0, DIAGONAL));
        guards.add(center.offset(DIAGONAL, 0, -DIAGONAL));
        guards.add(center.offset(-DIAGONAL, 0, -DIAGONAL));
        return guards;
    }

    /**
     * Le centre de la Couronne pour la case dont le milieu est ({@code midX}, {@code midZ}) : ce milieu, a Y 231, si la colonne du
     * centre et les huit colonnes de garde sont vides de Y 215 a Y 250 ; vide sinon. On lit d'abord la colonne du centre.
     * {@code columns} donne la colonne de bruit en (x, z).
     */
    public static Optional<BlockPos> pickCenter(int midX, int midZ, BiFunction<Integer, Integer, BlockColumn> columns) {
        BlockPos center = new BlockPos(midX, RING_Y, midZ);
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
                .map(center -> new GenerationStub(center, builder -> builder.addPiece(new CrownPiece(center))));
    }

    @Override
    public StructureType<?> type() {
        return StellariaStructures.CELESTIAL_CROWN_TYPE.get();
    }
}
