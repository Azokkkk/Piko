package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Vignes d'aurore : elles pendent en grappes lumineuses sous les iles de Stellaria. On y grimpe comme a une echelle,
 * de quoi descendre d'une ile ; une vigne tient sous un bloc plein, sous des feuilles (les lianes nebuleuses du nebulier) ou sous une
 * autre vigne.
 */
public class AuroraVinesBlock extends Block {
    public static final MapCodec<AuroraVinesBlock> CODEC = simpleCodec(AuroraVinesBlock::new);
    /** Le dernier segment de la grappe : ses tiges s'achevent (texture « bout »). */
    public static final BooleanProperty TIP = BooleanProperty.create("tip");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public AuroraVinesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(TIP, !context.getLevel().getBlockState(context.getClickedPos().below()).is(this));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState holder = level.getBlockState(above);
        return holder.is(this) || holder.is(BlockTags.LEAVES) || holder.isFaceSturdy(level, above, Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        if (direction == Direction.UP && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (direction == Direction.DOWN) {
            return state.setValue(TIP, !neighbor.is(this));
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** Quelques poussieres d'etoiles tombent du bout des vignes. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(TIP) && random.nextInt(6) == 0) {
            level.addParticle(fr.piko.registry.PikoParticles.STARDUST.get(), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY(),
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, -0.02, 0);
        }
    }
}
