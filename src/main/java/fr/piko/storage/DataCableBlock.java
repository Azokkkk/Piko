package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.cable.CableBlock;
import fr.piko.cable.CableSockets;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cable de donnees : relie les blocs du reseau de stockage entre eux. S'allume (POWERED) quand l'ordinateur central est en marche. */
public class DataCableBlock extends Block implements NetworkBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Un cable allume reverifie son reseau a ce rythme (ordinateur casse, plus de courant...). */
    public static final int RECHECK_TICKS = 40;
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5),
            Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11),
            Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11),
            Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public DataCableBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(POWERED, false);
        for (BooleanProperty property : CableBlock.CONNECTIONS.values()) {
            state = state.setValue(property, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CableBlock.CONNECTIONS.values().forEach(builder::add);
        builder.add(POWERED);
    }

    /** Met le cable dans l'etat du reseau ; un cable allume se reverifie ensuite regulierement. */
    public static void show(Level level, BlockPos pos, BlockState state, boolean online) {
        if (state.getValue(POWERED) != online) {
            level.setBlock(pos, state.setValue(POWERED, online), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (online) {
            level.scheduleTick(pos, state.getBlock(), RECHECK_TICKS);
        }
    }

    /**
     * Le passage d'un cable allume : il remet ses bras d'aplomb, puis se met dans l'etat du reseau. Un monde d'avant garde des bras faux, car
     * rien ne recalcule la forme d'un bloc au chargement : le cable pose contre un assembleur moleculaire, qui n'etait pas encore un bloc du
     * reseau, n'a pas de bras vers lui. Une case voisine non chargee garde son bras tel quel (la lire chargerait son chunk).
     * <p>
     * Le bloc au bout de chaque bras revoit aussi ses prises ({@link CableSockets.Host}) : un terminal d'un monde d'avant les retrouve.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState linked = state;
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (level.isLoaded(neighbor)) {
                linked = linked.setValue(CableBlock.CONNECTIONS.get(direction), connects(level, pos, direction));
            }
        }
        if (linked != state) {
            level.setBlock(pos, linked, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (linked.getValue(CableBlock.CONNECTIONS.get(direction)) && level.isLoaded(neighbor)
                    && level.getBlockState(neighbor).getBlock() instanceof CableSockets.Host host) {
                host.refreshSockets(level, neighbor);
            }
        }
        show(level, pos, linked, StorageNetworkManager.isOnline(level, pos));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.computeIfAbsent(state, s -> {
            VoxelShape shape = CORE;
            for (Direction direction : Direction.values()) {
                if (s.getValue(CableBlock.CONNECTIONS.get(direction))) {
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
            state = state.setValue(CableBlock.CONNECTIONS.get(direction), connects(context.getLevel(), context.getClickedPos(), direction));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(CableBlock.CONNECTIONS.get(direction), neighbor.getBlock() instanceof NetworkBlock);
    }

    private static boolean connects(LevelAccessor level, BlockPos pos, Direction direction) {
        return level.getBlockState(pos.relative(direction)).getBlock() instanceof NetworkBlock;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PikoNetworks.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
