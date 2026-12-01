package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Comparator;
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
 * L'Abime : l'arene du Leviathan, des plateformes suspendues dans le vide de Stellaria. L'autel est a Y 56 sur un sol a Y 55, et il
 * faut du vide autour : la colonne du centre vide de Y 20 a Y 90, et sous chacune des quatre plateformes laterales une colonne vide
 * de Y 47 a Y 63 (le sol de l'Abime est a Y 55). On cherche d'abord au milieu du troncon, puis dans une grille de 16 blocs sur
 * +-48 blocs autour, du plus proche au plus loin ; sans rien de libre, pas d'Abime dans cette case. Le debut de la structure reste
 * dans le troncon de la case, sa piece peut s'en ecarter de 48 + 27 blocs : moins que les 8 troncons dont Minecraft garde la trace.
 */
public class AbyssStructure extends Structure {
    public static final MapCodec<AbyssStructure> CODEC = simpleCodec(AbyssStructure::new);
    public static final int ALTAR_Y = 56;
    public static final int OPEN_FROM_Y = 20;
    public static final int OPEN_TO_Y = 90;
    /** La bande autour du sol (Y 55) qui doit etre vide sous le centre de chaque plateforme laterale. */
    public static final int FLOOR_FROM_Y = 47;
    public static final int FLOOR_TO_Y = 63;
    /** Jusqu'ou l'autel peut s'ecarter du milieu du troncon, sur chaque axe, et le pas de la grille des essais. */
    public static final int SEARCH_RANGE = 48;
    public static final int SEARCH_STEP = 16;

    private record Offset(int dx, int dz) {}

    /** Les 49 ecarts a essayer, du plus proche du milieu au plus loin ; a egalite, le plus a l'ouest puis le plus au nord (toujours le meme ordre). */
    private static final List<Offset> OFFSETS = offsets();

    public AbyssStructure(StructureSettings settings) {
        super(settings);
    }

    private static List<Offset> offsets() {
        List<Offset> offsets = new ArrayList<>();
        for (int dx = -SEARCH_RANGE; dx <= SEARCH_RANGE; dx += SEARCH_STEP) {
            for (int dz = -SEARCH_RANGE; dz <= SEARCH_RANGE; dz += SEARCH_STEP) {
                offsets.add(new Offset(dx, dz));
            }
        }
        offsets.sort(Comparator.<Offset>comparingInt(o -> o.dx() * o.dx() + o.dz() * o.dz()).thenComparingInt(Offset::dx).thenComparingInt(Offset::dz));
        return List.copyOf(offsets);
    }

    /**
     * Ou poser l'autel pour la case dont le milieu est ({@code midX}, {@code midZ}) : le premier point de la liste, du plus proche au
     * plus loin, dont la colonne est vide de Y 20 a Y 90 et dont les quatre colonnes a {@link AbyssLayout#SIDE_DISTANCE} blocs (sous
     * les plateformes laterales) sont vides de Y 47 a Y 63. On lit d'abord la colonne du centre, qui refuse presque tous les points :
     * rien d'autre n'est lu avant. Vide si aucun point ne convient. {@code columns} donne la colonne de bruit en (x, z).
     */
    public static Optional<BlockPos> pickAltar(int midX, int midZ, BiFunction<Integer, Integer, BlockColumn> columns) {
        for (Offset offset : OFFSETS) {
            BlockPos altar = new BlockPos(midX + offset.dx(), ALTAR_Y, midZ + offset.dz());
            if (AbyssLayout.openColumn(columns.apply(altar.getX(), altar.getZ()), OPEN_FROM_Y, OPEN_TO_Y)
                    && AbyssLayout.pedestals(altar).stream().allMatch(side ->
                    AbyssLayout.openColumn(columns.apply(side.getX(), side.getZ()), FLOOR_FROM_Y, FLOOR_TO_Y))) {
                return Optional.of(altar);
            }
        }
        return Optional.empty();
    }

    /**
     * L'autel de la case {@code chunk}, lu dans le bruit du generateur, vide s'il n'y a pas d'Abime dans cette case. La generation et
     * l'astrolabe passent toutes les deux par la : elles se mettent toujours d'accord sur la place de l'autel.
     */
    public static Optional<BlockPos> altarIn(ChunkPos chunk, ChunkGenerator generator, LevelHeightAccessor height, RandomState random) {
        return pickAltar(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), (x, z) -> generator.getBaseColumn(x, z, height, random));
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return altarIn(context.chunkPos(), context.chunkGenerator(), context.heightAccessor(), context.randomState())
                .map(altar -> new GenerationStub(altar, builder -> builder.addPiece(new AbyssPiece(altar))));
    }

    @Override
    public StructureType<?> type() {
        return StellariaStructures.ABYSS_TYPE.get();
    }
}
