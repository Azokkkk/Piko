package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

/**
 * Ce qui pend d'un arbre : sous chaque bloc de feuilles qui donne sur l'air, une chance {@code probability} de pendre de 1 a
 * {@code maxLength} blocs ({@code body}, puis {@code tip} au bout). Rideaux de feuilles du saule, lunebaies, lianes nebuleuses.
 * {@code trunk_clearance} (0 par defaut) : rien ne pend des feuilles proches du tronc, qui reste visible (frange exterieure seulement).
 * <p>
 * Des feuilles qui pendent recoivent leur vraie distance au tronc (Minecraft ne la calcule pas pour les decorations) : la colonne
 * s'arrete avant la distance 7, ou elles tomberaient. Classe et non record : un decorateur herite de {@link TreeDecorator}.
 */
public final class HangingDecorator extends TreeDecorator {
    public static final MapCodec<HangingDecorator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BlockStateProvider.CODEC.fieldOf("body").forGetter(HangingDecorator::body),
            BlockStateProvider.CODEC.fieldOf("tip").forGetter(HangingDecorator::tip),
            Codec.floatRange(0, 1).fieldOf("probability").forGetter(HangingDecorator::probability),
            Codec.intRange(1, 16).fieldOf("max_length").forGetter(HangingDecorator::maxLength),
            Codec.intRange(0, 8).optionalFieldOf("trunk_clearance", 0).forGetter(HangingDecorator::trunkClearance)
    ).apply(instance, HangingDecorator::new));

    private final BlockStateProvider body;
    private final BlockStateProvider tip;
    private final float probability;
    private final int maxLength;
    private final int trunkClearance;

    public HangingDecorator(BlockStateProvider body, BlockStateProvider tip, float probability, int maxLength) {
        this(body, tip, probability, maxLength, 0);
    }

    /** {@code trunkClearance} : rien ne pend des feuilles a {@code trunkClearance} blocs ou moins (a l'horizontale) d'une buche. */
    public HangingDecorator(BlockStateProvider body, BlockStateProvider tip, float probability, int maxLength, int trunkClearance) {
        this.body = body;
        this.tip = tip;
        this.probability = probability;
        this.maxLength = maxLength;
        this.trunkClearance = trunkClearance;
    }

    public BlockStateProvider body() {
        return body;
    }

    public BlockStateProvider tip() {
        return tip;
    }

    public float probability() {
        return probability;
    }

    public int maxLength() {
        return maxLength;
    }

    public int trunkClearance() {
        return trunkClearance;
    }

    @Override
    protected TreeDecoratorType<?> type() {
        return StellariaFeatures.HANGING.get();
    }

    @Override
    public void place(Context context) {
        RandomSource random = context.random();
        Map<BlockPos, Integer> distances = null;
        for (BlockPos leaf : context.leaves()) {
            if (!context.isAir(leaf.below()) || nearTrunk(context, leaf) || random.nextFloat() >= probability) {
                continue;
            }
            // longueur tiree, raccourcie par ce qui est en dessous (sol, tronc, autre rideau)
            int length = 1;
            int wanted = 1 + random.nextInt(maxLength);
            while (length < wanted && context.isAir(leaf.below(length + 1))) {
                length++;
            }
            for (int i = 1; i <= length; i++) {
                BlockPos pos = leaf.below(i);
                BlockState state = (i == length ? tip : body).getState(random, pos);
                if (state.hasProperty(LeavesBlock.DISTANCE)) {
                    if (distances == null) {
                        distances = leafDistances(context);
                    }
                    int distance = distances.getOrDefault(leaf, LeavesBlock.DECAY_DISTANCE) + i;
                    if (distance >= LeavesBlock.DECAY_DISTANCE) {
                        break;
                    }
                    state = state.setValue(LeavesBlock.DISTANCE, distance);
                }
                context.setBlock(pos, state);
            }
        }
    }

    /** La feuille est-elle a {@code trunkClearance} blocs ou moins d'une buche, a l'horizontale (quelle que soit la hauteur) ? */
    private boolean nearTrunk(Context context, BlockPos leaf) {
        if (trunkClearance <= 0) {
            return false;
        }
        for (BlockPos log : context.logs()) {
            if (Math.abs(log.getX() - leaf.getX()) <= trunkClearance && Math.abs(log.getZ() - leaf.getZ()) <= trunkClearance) {
                return true;
            }
        }
        return false;
    }

    /** Distance de chaque feuille de la couronne au tronc, en passant de feuille en feuille, comme le calcule Minecraft. */
    private static Map<BlockPos, Integer> leafDistances(Context context) {
        Set<BlockPos> leaves = new HashSet<>(context.leaves());
        Map<BlockPos, Integer> distances = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos log : context.logs()) {
            distances.put(log, 0);
            queue.add(log);
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            int next = distances.get(pos) + 1;
            if (next >= LeavesBlock.DECAY_DISTANCE) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pos.relative(direction);
                if (leaves.contains(neighbor) && !distances.containsKey(neighbor)) {
                    distances.put(neighbor, next);
                    queue.add(neighbor);
                }
            }
        }
        return distances;
    }
}
