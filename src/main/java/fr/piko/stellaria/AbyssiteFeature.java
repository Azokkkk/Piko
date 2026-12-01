package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.PikoBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Abyssite : elle ne se cache pas dans la roche, elle se prend au plafond des iles qui donnent sur le vide, la ou l'on ne
 * monte qu'en vol. Cherche les plafonds de pierre astrale dans quelques colonnes du troncon, comme le dessous des iles, et
 * y forme au plus quatre grappes de 2 a 4 blocs.
 */
public class AbyssiteFeature extends Feature<NoneFeatureConfiguration> {
    private static final int COLUMNS = 16;
    private static final int MAX_CLUSTERS = 4;

    public AbyssiteFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        int clusters = 0;
        int top = Math.min(level.getMaxBuildHeight() - 2, 250);
        for (int i = 0; i < COLUMNS && clusters < MAX_CLUSTERS; i++) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(origin.getX() + random.nextInt(16), top, origin.getZ() + random.nextInt(16));
            boolean solidAbove = false;
            for (int y = top; y > level.getMinBuildHeight() + 4 && clusters < MAX_CLUSTERS; y--) {
                pos.setY(y);
                boolean solid = level.getBlockState(pos).isSolid();
                // Un bloc d'air sous un bloc plein : le plafond est celui du dessus, s'il est de la roche des iles
                if (solidAbove && !solid && level.isEmptyBlock(pos) && isVoidCeiling(level, pos.above()) && cluster(level, pos.above(), random)) {
                    clusters++;
                }
                solidAbove = solid;
            }
        }
        return clusters > 0;
    }

    /** Pierre astrale seulement : pas sous les plafonds des batiments (sanctuaires, epaves, tentes), comme pour les vignes. */
    private static boolean isVoidCeiling(WorldGenLevel level, BlockPos ceiling) {
        BlockState state = level.getBlockState(ceiling);
        return state.is(PikoBlocks.ASTRAL_STONE.get()) && state.isFaceSturdy(level, ceiling, Direction.DOWN);
    }

    /**
     * Change en abyssite 2 a 4 blocs de pierre astrale : le plafond, puis ses voisins pris au hasard dans une boite de 3 x 2 x 3
     * qui part du plafond et monte dans la roche. Une roche trop mince en donne moins (au moins le plafond). Faux, sans rien
     * changer, si le bloc donne n'est pas de la pierre astrale.
     */
    public boolean cluster(WorldGenLevel level, BlockPos ceiling, RandomSource random) {
        if (!level.getBlockState(ceiling).is(PikoBlocks.ASTRAL_STONE.get())) {
            return false;
        }
        int wanted = 2 + random.nextInt(3);
        List<BlockPos> neighbors = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(ceiling.offset(-1, 0, -1), ceiling.offset(1, 1, 1))) {
            if (!pos.equals(ceiling) && level.getBlockState(pos).is(PikoBlocks.ASTRAL_STONE.get())) {
                neighbors.add(pos.immutable());
            }
        }
        Util.shuffle(neighbors, random);
        BlockState abyssite = PikoBlocks.ABYSSITE_ORE.get().defaultBlockState();
        setBlock(level, ceiling, abyssite);
        for (BlockPos pos : neighbors.subList(0, Math.min(wanted - 1, neighbors.size()))) {
            setBlock(level, pos, abyssite);
        }
        return true;
    }
}
