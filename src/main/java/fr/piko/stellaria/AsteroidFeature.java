package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Asteroide : un rocher bossele qui flotte seul entre les iles. Pierre astrale veinee de celestium, une touffe
 * d'herbe stellaire sur le dessus, des cristaux celestes qui poussent sur ses flancs.
 */
public class AsteroidFeature extends Feature<NoneFeatureConfiguration> {
    public AsteroidFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        int r = 2 + random.nextInt(3);
        // Il flotte seul : tout l'air autour doit etre libre (on ne l'incruste pas dans une ile)
        for (int dx = -r - 2; dx <= r + 2; dx += 2) {
            for (int dy = -r - 2; dy <= r + 2; dy += 2) {
                for (int dz = -r - 2; dz <= r + 2; dz += 2) {
                    if (!level.isEmptyBlock(origin.offset(dx, dy, dz))) {
                        return false;
                    }
                }
            }
        }
        double rx = r + random.nextDouble(), ry = r * 0.75 + random.nextDouble() * 0.5, rz = r + random.nextDouble();
        double phase = random.nextDouble() * 10;
        BlockState stone = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        BlockState ore = PikoBlocks.CELESTIUM_ORE.get().defaultBlockState();
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dy = -r - 1; dy <= r + 1; dy++) {
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    double bump = 0.18 * Math.sin(dx * 1.3 + phase) * Math.cos(dz * 1.1 - phase) + 0.12 * Math.sin(dy * 1.7 + phase);
                    double d = (dx * dx) / (rx * rx) + (dy * dy) / (ry * ry) + (dz * dz) / (rz * rz);
                    if (d + bump <= 1) {
                        setBlock(level, origin.offset(dx, dy, dz), random.nextInt(14) == 0 ? ore : stone);
                    }
                }
            }
        }
        // Dessus herbeux, flancs cristallins
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                for (int dy = r + 1; dy >= -r - 1; dy--) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (level.getBlockState(pos).is(PikoBlocks.ASTRAL_STONE.get())) {
                        setBlock(level, pos, PikoBlocks.STELLAR_GRASS.get().defaultBlockState());
                        if (random.nextInt(3) == 0) {
                            setBlock(level, pos.above(), PikoBlocks.STAR_GRASS.get().defaultBlockState());
                        }
                        break;
                    }
                }
            }
        }
        for (int i = 0; i < 6 + r * 2; i++) {
            Direction side = Direction.getRandom(random);
            if (side == Direction.UP) {
                continue;
            }
            BlockPos pos = origin.offset(random.nextInt(2 * r + 1) - r, random.nextInt(2 * r + 1) - r, random.nextInt(2 * r + 1) - r);
            while (level.getBlockState(pos).is(PikoBlocks.ASTRAL_STONE.get()) || level.getBlockState(pos).is(PikoBlocks.CELESTIUM_ORE.get())) {
                pos = pos.relative(side);
            }
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.relative(side.getOpposite())).isSolid()) {
                setBlock(level, pos, PikoBlocks.SKY_CRYSTAL.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, side));
            }
        }
        return true;
    }
}
