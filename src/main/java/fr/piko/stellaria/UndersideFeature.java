package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Dessous des iles : sous la pierre astrale pendent des grappes de vignes d'aurore (on y grimpe) et des cristaux
 * celestes tournes vers le vide. Cherche les plafonds sur toute la hauteur de quelques colonnes du troncon.
 */
public class UndersideFeature extends Feature<NoneFeatureConfiguration> {
    private static final int COLUMNS = 20;

    public UndersideFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        boolean placed = false;
        int top = Math.min(level.getMaxBuildHeight() - 2, 250);
        for (int i = 0; i < COLUMNS; i++) {
            int x = origin.getX() + random.nextInt(16) - 8, z = origin.getZ() + random.nextInt(16) - 8;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
            boolean solidAbove = false;
            for (int y = top; y > level.getMinBuildHeight() + 4; y--) {
                pos.setY(y);
                boolean solid = level.getBlockState(pos).isSolid();
                if (solidAbove && !solid && level.isEmptyBlock(pos) && random.nextInt(3) == 0) {
                    placed |= hang(level, pos.immutable(), random);
                }
                solidAbove = solid;
            }
        }
        return placed;
    }

    /** Sous le plafond (pos est le premier bloc d'air) : une grappe de vignes, ou plus rarement un cristal. */
    public boolean hang(WorldGenLevel level, BlockPos pos, RandomSource random) {
        // Sous la roche des iles seulement : pas sous les plafonds des batiments (sanctuaires, epaves, tentes).
        // Une grappe d'abyssite en fait partie : sinon rien ne pend sous elle.
        var ceiling = level.getBlockState(pos.above());
        if (!(ceiling.is(PikoBlocks.ASTRAL_STONE.get()) || ceiling.is(PikoBlocks.CELESTIUM_ORE.get()) || ceiling.is(PikoBlocks.ABYSSITE_ORE.get()))
                || !ceiling.isFaceSturdy(level, pos.above(), Direction.DOWN)) {
            return false;
        }
        if (random.nextInt(4) == 0) {
            setBlock(level, pos, PikoBlocks.SKY_CRYSTAL.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
            return true;
        }
        int length = 2 + random.nextInt(6);
        int k = 0;
        while (k < length && level.isEmptyBlock(pos.below(k))) {
            k++;
        }
        for (int i = 0; i < k; i++) {
            setBlock(level, pos.below(i), PikoBlocks.AURORA_VINES.get().defaultBlockState().setValue(AuroraVinesBlock.TIP, i == k - 1));
        }
        return k > 0;
    }
}
