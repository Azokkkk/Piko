package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Epave de vaisseau : une coque d'acier en fuseau, a moitie enfoncee dans une ile et un peu de travers, hublots de
 * verre, moteur a fusion eventre (on voit encore le plasma) qui fume encore, un sillon d'atterrissage devant le nez,
 * des debris eparpilles alentour et un coffre de pieces techniques dans la soute.
 */
public class WreckFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Piko.id("chests/wreck"));
    private static final int LENGTH = 15;

    public WreckFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        if (!level.getBlockState(origin.below()).isSolid()) {
            return false;
        }
        boolean alongX = random.nextBoolean();
        BlockState hull = PikoBlocks.STEEL_BLOCK.get().defaultBlockState();
        BlockState plate = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState window = PikoBlocks.REACTOR_GLASS.get().defaultBlockState();
        BlockState stripe = PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState();
        // Le fuseau : rayon 3 au milieu, 1 au nez ; enfonce de 2 blocs, nez pique vers le sol
        for (int i = 0; i < LENGTH; i++) {
            double t = i / (double) (LENGTH - 1);
            double radius = 1 + 2.4 * Math.sin(Math.PI * Math.min(1, t * 1.15));
            int drop = (int) Math.round((1 - t) * 2.5);
            for (int a = -3; a <= 3; a++) {
                for (int b = -3; b <= 3; b++) {
                    double d = Math.sqrt(a * a + b * b);
                    if (d > radius + 0.3) {
                        continue;
                    }
                    BlockPos pos = at(origin, alongX, i - LENGTH / 2, b - drop + 1, a);
                    boolean shell = d > radius - 1;
                    BlockState state;
                    if (!shell) {
                        state = Blocks.AIR.defaultBlockState();
                    } else if (b == 1 && Math.abs(a) >= 2 && i % 3 == 1) {
                        state = window;
                    } else if (b == 0 && Math.abs(a) >= 2) {
                        state = stripe;
                    } else {
                        state = random.nextInt(9) == 0 ? Blocks.AIR.defaultBlockState() : (random.nextInt(4) == 0 ? plate : hull);
                    }
                    setBlock(level, pos, state);
                }
            }
        }
        // Moteur a l'arriere : carcasse de reacteur ouverte, coeur de plasma figee, cables qui pendent
        int back = LENGTH - LENGTH / 2;
        for (int a = -1; a <= 1; a++) {
            for (int b = 0; b <= 2; b++) {
                setBlock(level, at(origin, alongX, back, b, a), (a == 0 && b == 1)
                        ? PikoBlocks.ASTRALITE_BLOCK.get().defaultBlockState() : PikoBlocks.REACTOR_CASING.get().defaultBlockState());
            }
        }
        setBlock(level, at(origin, alongX, back + 1, 1, 0), PikoBlocks.COSMIC_CABLE.get().defaultBlockState());
        setBlock(level, at(origin, alongX, back + 1, 0, -1), PikoBlocks.COPPER_CABLE.get().defaultBlockState());
        // Le moteur fume encore : un feu de camp a fumee haute (une botte de foin cachee dessous)
        BlockPos fire = at(origin, alongX, back + 1, 0, 1);
        setBlock(level, fire.below(), Blocks.HAY_BLOCK.defaultBlockState());
        setBlock(level, fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
        // Sillon de l'atterrissage devant le nez, debris eparpilles autour : plaques, barreaux, trappes de fer, cables
        for (int i = -LENGTH / 2 - 6; i < -LENGTH / 2; i++) {
            for (int a = -1; a <= 1; a++) {
                BlockPos furrow = at(origin, alongX, i, -1, a);
                if (level.getBlockState(furrow).is(PikoBlocks.STELLAR_GRASS.get())) {
                    setBlock(level, furrow, PikoBlocks.ASTRAL_STONE.get().defaultBlockState());
                }
            }
        }
        BlockState[] debris = {hull, plate, Blocks.IRON_BARS.defaultBlockState(), Blocks.IRON_TRAPDOOR.defaultBlockState(),
                PikoBlocks.STEEL_CABLE.get().defaultBlockState(), Blocks.IRON_TRAPDOOR.defaultBlockState()};
        for (int k = 0; k < 12; k++) {
            int dx = random.nextInt(19) - 9, dz = random.nextInt(19) - 9;
            if (Math.abs(dx) < 4 && Math.abs(dz) < 4) {
                continue;
            }
            // Premier sol libre en descendant pres de la hauteur de l'epave (pas de carte des hauteurs : la halte
            // et l'epave se posent aussi dans un monde deja genere, pour les tests)
            for (int dy = 4; dy >= -4; dy--) {
                BlockPos pos = origin.offset(dx, dy, dz);
                if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).isSolid()) {
                    setBlock(level, pos, debris[random.nextInt(debris.length)]);
                    break;
                }
            }
        }
        // Soute : un coffre et une lanterne de secours
        BlockPos chest = at(origin, alongX, 1, 0, 0);
        setBlock(level, chest.below(), hull);
        setBlock(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, alongX ? Direction.SOUTH : Direction.EAST));
        RandomizableContainer.setBlockEntityLootTable(level, random, chest, LOOT);
        setBlock(level, at(origin, alongX, -1, 2, 0), PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
        return true;
    }

    /** Position le long du fuseau (i), en hauteur (b) et en travers (a). */
    private static BlockPos at(BlockPos origin, boolean alongX, int i, int b, int a) {
        return alongX ? origin.offset(i, b, a) : origin.offset(a, b, i);
    }
}
