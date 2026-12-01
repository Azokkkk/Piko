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
 * Le Cadran : l'arene du Chronarque, un disque de pierre cercle d'or dans le ciel de Stellaria, dont le dessus est a Y 190. Il faut du
 * ciel libre autour : la colonne du centre vide de Y 170 a Y 215, et huit autres colonnes vides aussi, a 21 blocs du centre (les quatre
 * axes) ou en (15, 15) (les quatre diagonales). Le centre est le milieu du troncon de la case ; sans ciel libre, pas de Cadran dans cette case.
 */
public class DialStructure extends Structure {
    public static final MapCodec<DialStructure> CODEC = simpleCodec(DialStructure::new);
    public static final int DISK_Y = 190;
    public static final int OPEN_FROM_Y = 170;
    public static final int OPEN_TO_Y = 215;
    /** Distance des colonnes de garde sur les axes : un bloc au-dela du bord du disque. */
    private static final int AXIS = DialPiece.REACH;
    /** Ecart des colonnes de garde en diagonale : 15 x 15 vaut 21,2 blocs, comme sur les axes. */
    private static final int DIAGONAL = 15;

    public DialStructure(StructureSettings settings) {
        super(settings);
    }

    /** Les huit colonnes de garde autour du centre : nord, est, sud, ouest a 21 blocs, puis les quatre diagonales. */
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
     * Le centre du Cadran pour la case dont le milieu est ({@code midX}, {@code midZ}) : ce milieu, a Y 190, si la colonne du centre
     * et les huit colonnes de garde sont vides de Y 170 a Y 215 ; vide sinon. On lit d'abord la colonne du centre.
     * {@code columns} donne la colonne de bruit en (x, z).
     */
    public static Optional<BlockPos> pickCenter(int midX, int midZ, BiFunction<Integer, Integer, BlockColumn> columns) {
        BlockPos center = new BlockPos(midX, DISK_Y, midZ);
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
                .map(center -> new GenerationStub(center, builder -> builder.addPiece(new DialPiece(center))));
    }

    @Override
    public StructureType<?> type() {
        return StellariaStructures.STAR_DIAL_TYPE.get();
    }
}
