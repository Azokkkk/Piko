package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaWoods;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Arbre mort de la Lande cendree : un tronc de 5 a 7 buches calcinees qui penche d'un cran une fois sur deux, et 3 ou 4 branches sur
 * des cotes differents : deux branches en escalier (un cran vers l'exterieur, un cran vers le haut, 2 a 4 fois : elles montent en
 * diagonale) et des moignons d'une buche. Aucune poutre plate suivie d'un montant, aucune feuille.
 * Il ne se pose que sur la cendre d'etoile et ne pose rien sous lui ; ses branches ne prennent que la place de l'air.
 */
public class CharredTreeFeature extends Feature<NoneFeatureConfiguration> {
    public CharredTreeFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        if (!level.getBlockState(origin.below()).is(StellariaBiomeBlocks.STAR_ASH.get())) {
            return false;
        }
        int height = 5 + random.nextInt(3);
        List<Direction> sides = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        Collections.shuffle(sides, new java.util.Random(random.nextLong()));
        // Tronc : droit, ou decale d'un cran vers le cote `lean` a partir de la hauteur `leanAt` (une buche couchee fait le raccord)
        boolean leaning = random.nextInt(10) < 6;
        Direction lean = sides.get(0);
        int leanAt = 3 + random.nextInt(height - 4);
        BlockPos[] trunk = new BlockPos[height];
        for (int y = 0; y < height; y++) {
            trunk[y] = leaning && y >= leanAt ? origin.relative(lean).above(y) : origin.above(y);
        }
        BlockPos jog = origin.relative(lean).above(leanAt - 1);
        for (BlockPos pos : trunk) {
            if (!level.isEmptyBlock(pos)) {
                return false;
            }
        }
        if (leaning && !level.isEmptyBlock(jog)) {
            return false;
        }
        BlockState log = StellariaWoods.CHARWOOD.log().get().defaultBlockState();
        for (BlockPos pos : trunk) {
            setBlock(level, pos, log);
        }
        if (leaning) {
            setBlock(level, jog, log.setValue(RotatedPillarBlock.AXIS, lean.getAxis()));
        }
        // Branches : une par cote (cotes tires au hasard) ; la basse et la haute en escalier, les autres en moignon d'une buche
        int branches = 3 + random.nextInt(2);
        for (int k = 0; k < branches; k++) {
            int y = switch (k) {
                case 0 -> 2 + random.nextInt(2);
                case 1 -> Math.max(4, height - 2) + random.nextInt(2);
                default -> 2 + random.nextInt(height - 2);
            };
            y = Math.min(y, height - 1);
            BlockPos from = leaning && y == leanAt - 1 ? origin.above(y) : trunk[y];
            growBranch(level, from, sides.get(k), k < 2 ? 2 + random.nextInt(3) : 1, log);
        }
        return true;
    }

    /**
     * Une branche qui part du tronc en {@code from} vers {@code side} : {@code steps} fois, une buche couchee vers l'exterieur puis,
     * sauf au dernier cran, une buche debout. Elle s'arrete au premier bloc qui n'est pas de l'air.
     */
    private boolean growBranch(WorldGenLevel level, BlockPos from, Direction side, int steps, BlockState log) {
        BlockState lying = log.setValue(RotatedPillarBlock.AXIS, side.getAxis());
        BlockPos cur = from;
        boolean placed = false;
        for (int i = 1; i <= steps; i++) {
            BlockPos out = cur.relative(side);
            if (!level.isEmptyBlock(out)) {
                break;
            }
            setBlock(level, out, lying);
            cur = out;
            placed = true;
            if (i < steps) {
                if (!level.isEmptyBlock(cur.above())) {
                    break;
                }
                cur = cur.above();
                setBlock(level, cur, log);
            }
        }
        return placed;
    }
}
