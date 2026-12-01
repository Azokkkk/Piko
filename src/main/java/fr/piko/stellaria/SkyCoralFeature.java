package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.StellariaBiomeBlocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Corail geant des Recifs celestes : un tronc de 2 a 4 blocs d'une couleur tiree au hasard (rose, sarcelle ou lilas), puis 3 a 5
 * branches de 3 a 6 blocs qui montent en escalier (un bloc vers le haut, un vers l'exterieur, a tour de role) en s'ecartant du tronc.
 * Il ne se pose que sur le sable d'etoile et ne prend que la place de l'air : un bloc deja la arrete la branche, jamais il ne le remplace.
 */
public class SkyCoralFeature extends Feature<NoneFeatureConfiguration> {
    public SkyCoralFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        if (!level.getBlockState(origin.below()).is(StellariaBiomeBlocks.STAR_SAND.get()) || !level.isEmptyBlock(origin)) {
            return false;
        }
        BlockState coral = switch (random.nextInt(3)) {
            case 0 -> StellariaBiomeBlocks.SKY_CORAL_PINK.get().defaultBlockState();
            case 1 -> StellariaBiomeBlocks.SKY_CORAL_TEAL.get().defaultBlockState();
            default -> StellariaBiomeBlocks.SKY_CORAL_LILAC.get().defaultBlockState();
        };
        int trunk = 2 + random.nextInt(3);
        BlockPos top = origin;
        for (int y = 0; y < trunk; y++) {
            BlockPos pos = origin.above(y);
            if (!level.isEmptyBlock(pos)) {
                break;
            }
            setBlock(level, pos, coral);
            top = pos;
        }
        // Les 4 premieres branches partent du haut du tronc, une par cote (cotes dans un ordre tire au hasard) : un cran vers
        // l'exterieur puis un vers le haut, et ainsi de suite ; la 5e (une fois sur deux) est la cime, qui monte de deux crans d'abord
        List<Direction> sides = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        Collections.shuffle(sides, new java.util.Random(random.nextLong()));
        int branches = 3 + random.nextInt(3);
        for (int k = 0; k < branches; k++) {
            growBranch(level, top, sides.get(k % 4), k == 4, 3 + random.nextInt(4), coral);
        }
        return true;
    }

    /**
     * Une branche de {@code length} blocs : vers {@code side} puis vers le haut, a tour de role (la cime commence par deux crans vers le
     * haut). Elle s'arrete au premier bloc qui n'est pas de l'air.
     */
    private void growBranch(WorldGenLevel level, BlockPos from, Direction side, boolean crown, int length, BlockState coral) {
        BlockPos cur = from;
        for (int i = 0; i < length; i++) {
            boolean up = crown ? i < 2 || i % 2 == 1 : i % 2 == 1;
            BlockPos next = up ? cur.above() : cur.relative(side);
            if (!level.isEmptyBlock(next)) {
                return;
            }
            setBlock(level, next, coral);
            cur = next;
        }
    }
}
