package fr.piko.cable;

import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.EnergyCable;
import java.util.function.Supplier;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Cable d'energie : se connecte aux autres cables et a tout bloc qui accepte des FE.
 * POWERED (flux lumineux anime) est gere par le reseau : allume quand du courant passe, eteint apres un temps mort.
 */
public class CableBlock extends Block implements EnergyCable {
    public static final Map<Direction, BooleanProperty> CONNECTIONS = PipeBlock.PROPERTY_BY_DIRECTION;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5),
            Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11),
            Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11),
            Direction.UP, Block.box(5, 11, 5, 11, 16, 11));

    private final Supplier<? extends CableTier> tier;
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    /** {@code tier} est lu a la demande : le registre des paliers est rempli apres celui des blocs. */
    public CableBlock(Supplier<? extends CableTier> tier, Properties properties) {
        super(properties);
        this.tier = tier;
        BlockState state = stateDefinition.any().setValue(POWERED, false);
        for (BooleanProperty property : CONNECTIONS.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
    }

    public CableTier tier() {
        return tier.get();
    }

    @Override
    public CableTier cableTier() {
        return tier();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CONNECTIONS.values().forEach(builder::add);
        builder.add(POWERED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.computeIfAbsent(state, s -> {
            VoxelShape shape = CORE;
            for (Direction direction : Direction.values()) {
                if (s.getValue(CONNECTIONS.get(direction))) {
                    shape = Shapes.or(shape, ARMS.get(direction));
                }
            }
            return shape;
        });
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            state = state.setValue(CONNECTIONS.get(direction), canConnect(context.getLevel(), context.getClickedPos(), direction));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return state.setValue(CONNECTIONS.get(direction), canConnect(level, pos, direction));
    }

    /** Tick programme par le reseau pour eteindre les cables quand le courant ne passe plus. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        CableNetworkManager.get(level, pos).refreshGlow(level);
    }

    private static boolean canConnect(LevelAccessor level, BlockPos pos, Direction direction) {
        BlockPos neighbor = pos.relative(direction);
        if (level.getBlockState(neighbor).getBlock() instanceof EnergyCable) {
            return true;
        }
        return level instanceof Level real
                && real.getCapability(Capabilities.EnergyStorage.BLOCK, neighbor, direction.getOpposite()) != null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            CableNetworkManager.invalidate(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock())) {
            CableNetworkManager.invalidate(level);
        }
    }
}
