package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.StellariaBiomeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Pic de glace d'etoile des Glaces d'etoile : un cone de 6 a 14 blocs de haut (une fois sur 15 un grand de 20 a 30), de rayon de
 * base 2 ou 3, dont les bords sont un peu irreguliers. Il part d'un bloc de neige ou de glace d'etoile, ne pose que de la glace
 * d'etoile, seulement dans l'air et seulement au-dessus de la surface ; une colonne dont le dessous est vide (bord d'ile) reste vide.
 */
public class StarIceSpikeFeature extends Feature<NoneFeatureConfiguration> {
    public StarIceSpikeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        BlockState ground = level.getBlockState(origin.below());
        if (!ground.is(StellariaBiomeBlocks.STAR_SNOW.get()) && !ground.is(StellariaBiomeBlocks.STAR_ICE.get())) {
            return false;
        }
        boolean giant = random.nextInt(15) == 0;
        int height = giant ? 20 + random.nextInt(11) : 6 + random.nextInt(9);
        int radius = 2 + random.nextInt(2);
        BlockState ice = StellariaBiomeBlocks.STAR_ICE.get().defaultBlockState();
        int placed = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > radius + 0.3) {
                    continue;
                }
                // Hauteur de la colonne : le cone, un cran de plus ou de moins hors du centre ; au moins 1
                int column = (int) Math.round(height * (1 - distance / (radius + 1.0)));
                if (distance > 0) {
                    column += random.nextInt(3) - 1;
                }
                column = Math.max(1, Math.min(column, height));
                if (dx == 0 && dz == 0) {
                    column = height;
                }
                BlockPos base = origin.offset(dx, 0, dz);
                if (level.isEmptyBlock(base.below())) {
                    continue; // le bord de l'ile : pas de glace qui flotte
                }
                for (int y = 0; y < column; y++) {
                    BlockPos pos = base.above(y);
                    if (!level.isEmptyBlock(pos)) {
                        break;
                    }
                    setBlock(level, pos, ice);
                    placed++;
                }
            }
        }
        return placed > 0;
    }
}
