package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.StellariaBiomeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Cratere de meteorite de la Lande cendree : une cuvette de rayon 4 a 7, creusee de 2 a 4 blocs au centre dans la surface, bordee de
 * scorie ; le fond est de la braise d'astre (60 %) et de la scorie.
 * Il ne se pose que sur la cendre d'etoile. Avant de creuser, il verifie toute l'empreinte (cuvette et bord) : chaque colonne doit avoir
 * une surface a 3 blocs ou moins de celle du centre et etre pleine sur 6 blocs d'epaisseur au moins. Sinon (ile mince, bord d'ile,
 * falaise), il renvoie false et ne change rien : le bord ne perce jamais le dessous d'une ile.
 */
public class CraterFeature extends Feature<NoneFeatureConfiguration> {
    /** Chaque colonne de l'empreinte est pleine jusqu'a ce nombre de blocs sous la surface du centre (6 blocs d'epaisseur avec elle). */
    static final int MIN_DEPTH_BELOW = 5;

    public CraterFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos surface = context.origin().below();
        RandomSource random = context.random();
        if (!level.getBlockState(surface).is(StellariaBiomeBlocks.STAR_ASH.get())) {
            return false;
        }
        int radius = 4 + random.nextInt(4);
        int depth = 2 + random.nextInt(3);
        int reach = radius + 1; // le bord de scorie est a un bloc au-dela de la cuvette
        int y0 = surface.getY();
        // La surface de chaque colonne de l'empreinte : le premier bloc non vide en descendant de y0 + 3 a y0 - 3 ; elle doit exister
        // (sinon : bord d'ile, trou, falaise de plus de 3 blocs) et la colonne doit etre pleine de la surface jusqu'a y0 - 5 : le fond
        // de la cuvette (y0 - 4 au plus bas) garde toujours un bloc dessous.
        int[][] top = new int[2 * reach + 1][2 * reach + 1];
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach + 1) {
                    continue;
                }
                int t = Integer.MIN_VALUE;
                for (int y = y0 + 3; y >= y0 - 3; y--) {
                    if (!level.getBlockState(new BlockPos(surface.getX() + dx, y, surface.getZ() + dz)).isAir()) {
                        t = y == y0 + 3 ? Integer.MIN_VALUE : y;
                        break;
                    }
                }
                if (t == Integer.MIN_VALUE) {
                    return false;
                }
                for (int y = t; y >= y0 - MIN_DEPTH_BELOW; y--) {
                    BlockState state = level.getBlockState(new BlockPos(surface.getX() + dx, y, surface.getZ() + dz));
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        return false;
                    }
                }
                top[dx + reach][dz + reach] = t;
            }
        }
        BlockState scoria = StellariaBiomeBlocks.SCORIA.get().defaultBlockState();
        BlockState ember = StellariaBiomeBlocks.EMBER_ASH.get().defaultBlockState();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > reach) {
                    continue;
                }
                int t = top[dx + reach][dz + reach];
                BlockPos column = new BlockPos(surface.getX() + dx, t, surface.getZ() + dz);
                if (distance > radius) {
                    setBlock(level, column, scoria); // le bord : la surface devient de la scorie
                    continue;
                }
                // Le fond : de `depth` sous la surface du centre a 1 au bord de la cuvette (calotte) ; ce qui depasse est creuse
                int dug = Math.max(1, (int) Math.round(depth * (1 - distance * distance / ((radius + 1.0) * (radius + 1.0)))));
                int floor = y0 - dug + 1;
                if (t < floor) {
                    setBlock(level, column, scoria); // terrain deja plus bas que le fond : juste un bord de scorie
                    continue;
                }
                for (int y = t; y >= floor; y--) {
                    setBlock(level, new BlockPos(column.getX(), y, column.getZ()), Blocks.AIR.defaultBlockState());
                }
                boolean slope = distance > radius - 1.5;
                setBlock(level, new BlockPos(column.getX(), floor - 1, column.getZ()), !slope && random.nextInt(100) < 60 ? ember : scoria);
            }
        }
        return true;
    }
}
