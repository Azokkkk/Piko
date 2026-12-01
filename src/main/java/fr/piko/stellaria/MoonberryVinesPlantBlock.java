package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.StellariaBiomeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.GrowingPlantBodyBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Le corps des lianes a lunebaies : il porte aussi des baies, se cueille et tient sous des feuilles comme le bout ({@link MoonberryVinesBlock}). */
public class MoonberryVinesPlantBlock extends GrowingPlantBodyBlock implements BonemealableBlock {
    public static final MapCodec<MoonberryVinesPlantBlock> CODEC = simpleCodec(MoonberryVinesPlantBlock::new);

    public MoonberryVinesPlantBlock(Properties properties) {
        super(properties, Direction.DOWN, MoonberryVinesBlock.SHAPE, false);
        registerDefaultState(stateDefinition.any().setValue(MoonberryVinesBlock.BERRIES, false));
    }

    @Override
    protected MapCodec<MoonberryVinesPlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MoonberryVinesBlock.BERRIES);
    }

    @Override
    protected GrowingPlantHeadBlock getHeadBlock() {
        return StellariaBiomeBlocks.MOONBERRY_VINES.get();
    }

    @Override
    protected BlockState updateHeadAfterConvertedFromBody(BlockState body, BlockState head) {
        return head.setValue(MoonberryVinesBlock.BERRIES, body.getValue(MoonberryVinesBlock.BERRIES));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) || MoonberryVinesBlock.hangsFromLeaves(level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(StellariaBiomeBlocks.MOONBERRIES.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return MoonberryVinesBlock.pick(player, state, level, pos);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return !state.getValue(MoonberryVinesBlock.BERRIES);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(MoonberryVinesBlock.BERRIES, true), 2);
    }
}
