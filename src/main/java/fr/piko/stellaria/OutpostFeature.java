package fr.piko.stellaria;

import com.mojang.serialization.Codec;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Halte du marchand stellaire : un ponton de planches d'astre cerne d'une barriere (avec son portillon), une tente
 * rayee d'ou pendent des lanternes d'ame, un comptoir de tonneaux et de trappes (cristal et planetaire en vitrine), un
 * feu de camp d'ame, un telescope pour guetter les clients, le marchand et parfois un lapin lunaire de compagnie.
 */
public class OutpostFeature extends Feature<NoneFeatureConfiguration> {
    public OutpostFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!level.getBlockState(origin.below()).isSolid()) {
            return false;
        }
        BlockState planks = PikoBlocks.STARWOOD_PLANKS.get().defaultBlockState();
        BlockState log = PikoBlocks.STARWOOD_LOG.get().defaultBlockState();
        BlockState wool = Blocks.PURPLE_WOOL.defaultBlockState();
        BlockState stripe = Blocks.MAGENTA_WOOL.defaultBlockState();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                setBlock(level, origin.offset(x, -1, z), Math.abs(x) == 4 || Math.abs(z) == 4 ? log : planks);
                for (int y = 0; y <= 5; y++) {
                    setBlock(level, origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // Barriere sur le pourtour, portillon au sud
        List<BlockPos> fences = new ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if ((Math.abs(x) == 4 || Math.abs(z) == 4) && !(z == 4 && x == 0)) {
                    BlockPos pos = origin.offset(x, 0, z);
                    setBlock(level, pos, PikoBlocks.STARWOOD_FENCE.get().defaultBlockState());
                    fences.add(pos);
                }
            }
        }
        setBlock(level, origin.offset(0, 0, 4), PikoBlocks.STARWOOD_FENCE_GATE.get().defaultBlockState()
                .setValue(FenceGateBlock.FACING, Direction.SOUTH).setValue(FenceGateBlock.OPEN, true));
        // Tente : deux pans de laine rayee, poteaux d'astre aux coins, lanternes d'ame pendues sous le faite
        for (int z = -2; z <= 2; z++) {
            for (int x = -2; x <= 2; x++) {
                int y = 3 - Math.abs(x);
                if (y >= 1) {
                    setBlock(level, origin.offset(x, y, z), z % 2 == 0 ? wool : stripe);
                }
            }
        }
        for (int[] c : new int[][] {{-3, -2}, {3, -2}, {-3, 2}, {3, 2}}) {
            setBlock(level, origin.offset(c[0], 0, c[1]), log);
            setBlock(level, origin.offset(c[0], 1, c[1]), PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
        }
        for (int z : new int[] {-1, 1}) {
            setBlock(level, origin.offset(0, 2, z), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // Comptoir : tonneaux et trappes d'astre en plateau, cristaux exposes dessus
        for (int x = -2; x <= 2; x++) {
            BlockPos counter = origin.offset(x, 0, -3);
            if (Math.abs(x) == 2) {
                setBlock(level, counter, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            } else {
                setBlock(level, counter, PikoBlocks.STARWOOD_TRAPDOOR.get().defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                        .setValue(TrapDoorBlock.FACING, Direction.SOUTH));
            }
        }
        setBlock(level, origin.offset(-1, 1, -3), PikoBlocks.SKY_CRYSTAL.get().defaultBlockState());
        setBlock(level, origin.offset(1, 1, -3), PikoBlocks.ORRERY.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.SOUTH));
        // Feu de camp d'ame devant la tente, banc de dalles, telescope dans un coin
        setBlock(level, origin.offset(-2, 0, 3), Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        setBlock(level, origin.offset(-3, 0, 3), PikoBlocks.STARWOOD_SLAB.get().defaultBlockState());
        setBlock(level, origin.offset(-2, 0, 2), PikoBlocks.STARWOOD_SLAB.get().defaultBlockState());
        setBlock(level, origin.offset(3, 0, 3), PikoBlocks.TELESCOPE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.EAST));
        // Les barrieres se raccordent une fois toutes posees
        for (BlockPos pos : fences) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), Block.UPDATE_CLIENTS);
        }
        var merchant = PikoEntities.STELLAR_MERCHANT.get().create(level.getLevel());
        if (merchant != null) {
            merchant.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, context.random().nextFloat() * 360, 0);
            merchant.setPersistenceRequired();
            merchant.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.STRUCTURE, null);
            level.addFreshEntityWithPassengers(merchant);
        }
        if (context.random().nextInt(2) == 0) {
            var rabbit = PikoEntities.MOON_RABBIT.get().create(level.getLevel());
            if (rabbit != null) {
                rabbit.moveTo(origin.getX() + 2.5, origin.getY(), origin.getZ() + 1.5, 0, 0);
                rabbit.setPersistenceRequired();
                rabbit.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.STRUCTURE, null);
                level.addFreshEntityWithPassengers(rabbit);
            }
        }
        return true;
    }
}
