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
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Observatoire en ruine : une esplanade ronde a ciel ouvert (le Gardien vole), dallee de pierre polie avec un anneau
 * d'amethyste et une rose des vents ciselee, bordee d'un rebord de dalles et de marches. Huit colonnes coiffees de
 * cristaux (certaines effondrees, leurs debris au sol), l'autel stellaire au centre, deux telescopes et un
 * planetaire tournes vers le ciel, un coffre de tresors.
 */
public class ObservatoryFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Piko.id("chests/observatory"));
    private static final int RADIUS = 5;

    public ObservatoryFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        // Il faut du sol sous presque toute l'esplanade, sinon elle flotterait a moitie dans le vide
        int solid = 0;
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                if (level.getBlockState(origin.offset(dx, -1, dz)).isSolid()) {
                    solid++;
                }
            }
        }
        if (solid < 20) {
            return false;
        }
        BlockState bricks = PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        BlockState polished = PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState();
        BlockState chiseled = PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState();
        for (int dx = -RADIUS - 2; dx <= RADIUS + 2; dx++) {
            for (int dz = -RADIUS - 2; dz <= RADIUS + 2; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > RADIUS + 1.7) {
                    continue;
                }
                BlockPos floorPos = origin.offset(dx, -1, dz);
                for (int dy = 0; dy <= 8; dy++) {
                    setBlock(level, origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
                if (d > RADIUS + 0.7) {
                    // Marches tout autour, qui descendent vers l'ile
                    setBlock(level, floorPos, PikoBlocks.ASTRAL_BRICK_STAIRS.get().defaultBlockState()
                            .setValue(StairBlock.FACING, outward(dx, dz).getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM));
                    setBlock(level, floorPos.below(), bricks);
                    continue;
                }
                BlockState floor;
                if (d > 2.6 && d < 3.5) {
                    floor = Blocks.AMETHYST_BLOCK.defaultBlockState();
                } else if (d < 1.6) {
                    floor = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
                } else if ((dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) && d < 2.6) {
                    floor = chiseled; // rose des vents
                } else {
                    floor = (dx + dz) % 2 == 0 ? polished : bricks;
                }
                setBlock(level, floorPos, floor);
                // Rebord de dalles sur le pourtour, ouvert aux quatre points cardinaux
                if (d > RADIUS - 0.3 && Math.abs(dx) > 1 && Math.abs(dz) > 1) {
                    setBlock(level, origin.offset(dx, 0, dz), PikoBlocks.ASTRAL_BRICK_SLAB.get().defaultBlockState()
                            .setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
        }
        // Huit colonnes sur socle poli, certaines effondrees (leurs debris roulent sur l'esplanade)
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4 + Math.PI / 8;
            BlockPos base = origin.offset((int) Math.round(Math.cos(angle) * (RADIUS - 1)), 0,
                    (int) Math.round(Math.sin(angle) * (RADIUS - 1)));
            boolean broken = random.nextInt(4) == 0;
            setBlock(level, base, polished);
            int height = broken ? 1 + random.nextInt(2) : 3;
            for (int dy = 1; dy <= height; dy++) {
                setBlock(level, base.above(dy), PikoBlocks.ASTRAL_BRICK_WALL.get().defaultBlockState());
            }
            if (broken) {
                BlockPos rubble = base.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
                if (level.isEmptyBlock(rubble)) {
                    setBlock(level, rubble, PikoBlocks.ASTRAL_BRICK_SLAB.get().defaultBlockState());
                }
            } else {
                setBlock(level, base.above(4), polished);
                setBlock(level, base.above(5), PikoBlocks.SKY_CRYSTAL.get().defaultBlockState()
                        .setValue(AmethystClusterBlock.FACING, Direction.UP));
            }
        }
        setBlock(level, origin, PikoBlocks.STELLAR_ALTAR.get().defaultBlockState());
        // Instruments : deux telescopes et un planetaire, tournes vers l'exterieur
        setBlock(level, origin.offset(2, 0, -2), PikoBlocks.TELESCOPE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.NORTH));
        if (random.nextBoolean()) {
            setBlock(level, origin.offset(-2, 0, -2), PikoBlocks.TELESCOPE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.WEST));
        }
        setBlock(level, origin.offset(2, 0, 2), PikoBlocks.ORRERY.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.SOUTH));
        BlockPos chest = origin.offset(-2, 0, 2);
        setBlock(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
        RandomizableContainer.setBlockEntityLootTable(level, random, chest, LOOT);
        return true;
    }

    /** Direction qui s'eloigne du centre (pour orienter les marches du pourtour). */
    private static Direction outward(int dx, int dz) {
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
    }
}
