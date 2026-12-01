package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.StellariaBiomeBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lianes a lunebaies, le bout de la liane : elles pendent des feuilles du saule lunaire (ou sous un bloc plein) et poussent vers le
 * bas comme les lianes des cavernes. Avec leurs baies elles eclairent ; un clic droit les cueille (1 ou 2 lunebaies), l'engrais les
 * fait revenir. Le corps de la liane est {@link MoonberryVinesPlantBlock}.
 */
public class MoonberryVinesBlock extends GrowingPlantHeadBlock implements BonemealableBlock {
    public static final MapCodec<MoonberryVinesBlock> CODEC = simpleCodec(MoonberryVinesBlock::new);
    public static final BooleanProperty BERRIES = BlockStateProperties.BERRIES;
    static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    /** Chance qu'un nouveau bout de liane porte des baies, comme les lianes des cavernes. */
    private static final float BERRIES_ON_GROWTH = 0.11f;

    public MoonberryVinesBlock(Properties properties) {
        super(properties, Direction.DOWN, SHAPE, false, 0.1);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(BERRIES, false));
    }

    @Override
    protected MapCodec<MoonberryVinesBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BERRIES);
    }

    @Override
    protected int getBlocksToGrowWhenBonemealed(RandomSource random) {
        return 1;
    }

    @Override
    protected boolean canGrowInto(BlockState state) {
        return state.isAir();
    }

    @Override
    protected Block getBodyBlock() {
        return StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get();
    }

    @Override
    protected BlockState updateBodyAfterConvertedFromHead(BlockState head, BlockState body) {
        return body.setValue(BERRIES, head.getValue(BERRIES));
    }

    @Override
    protected BlockState getGrowIntoState(BlockState state, RandomSource random) {
        return super.getGrowIntoState(state, random).setValue(BERRIES, random.nextFloat() < BERRIES_ON_GROWTH);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) || hangsFromLeaves(level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(StellariaBiomeBlocks.MOONBERRIES.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return pick(player, state, level, pos);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return !state.getValue(BERRIES);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(BERRIES, true), 2);
    }

    /** La liane tient aussi sous des feuilles (les lianes vanilla ne tiennent que sous un bloc plein). */
    static boolean hangsFromLeaves(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).is(BlockTags.LEAVES);
    }

    /** Cueillette : 1 ou 2 lunebaies, la liane s'eteint. Sans baies, rien. */
    static InteractionResult pick(@Nullable Entity entity, BlockState state, Level level, BlockPos pos) {
        if (!state.getValue(BERRIES)) {
            return InteractionResult.PASS;
        }
        Block.popResource(level, pos, new ItemStack(StellariaBiomeBlocks.MOONBERRIES.get(), 1 + level.random.nextInt(2)));
        level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, Mth.randomBetween(level.random, 0.8f, 1.2f));
        BlockState picked = state.setValue(BERRIES, false);
        level.setBlock(pos, picked, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(entity, picked));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
