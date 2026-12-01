package fr.pikofarm.machine.module;

import fr.piko.api.machine.module.MachineModule;
import fr.piko.api.machine.module.MachineModuleBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Un module de PikoFarm : une plaque de 6 px fixee a la face cliquee ({@code FACING} pointe a l'oppose de son support). */
public class FarmModuleBlock extends MachineModuleBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.UP, Block.box(0, 0, 0, 16, 6, 16));
        SHAPES.put(Direction.DOWN, Block.box(0, 10, 0, 16, 16, 16));
        SHAPES.put(Direction.NORTH, Block.box(0, 0, 10, 16, 16, 16));
        SHAPES.put(Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 6));
        SHAPES.put(Direction.WEST, Block.box(10, 0, 0, 16, 16, 16));
        SHAPES.put(Direction.EAST, Block.box(0, 0, 0, 6, 16, 16));
    }

    private final ResourceKey<MachineModule> module;

    public FarmModuleBlock(ResourceKey<MachineModule> module, Properties properties) {
        super(properties);
        this.module = module;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    public ResourceKey<MachineModule> module() {
        return module;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    /** Le support est derriere la plaque : le bloc contre lequel on l'a posee. Pose sur une machine, le module reste a elle. */
    @Override
    public Direction support(BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
