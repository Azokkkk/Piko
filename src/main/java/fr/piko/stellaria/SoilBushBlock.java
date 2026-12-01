package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Petite plante basse des biomes sombres de Stellaria : elle ne tient que sur quelques sols (champignon, fougere, brindille). */
public class SoilBushBlock extends BushBlock {
    public static final MapCodec<SoilBushBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("soils").forGetter(block -> block.soils),
            propertiesCodec()).apply(instance, SoilBushBlock::new));
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

    private final List<Block> soils;

    public SoilBushBlock(List<Block> soils, Properties properties) {
        super(properties);
        this.soils = List.copyOf(soils);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return soils.stream().anyMatch(state::is);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
