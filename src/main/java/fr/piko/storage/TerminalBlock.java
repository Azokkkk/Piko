package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import com.mojang.serialization.MapCodec;
import fr.piko.cable.CableSockets;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Terminal : ecran d'acces a tout le contenu du reseau de stockage. MOUNTED : il est pose sur une machine au bati industriel
 * (l'ordinateur central, un lecteur...) ; son pied devient une dalle qui couvre le dessus de la machine, et les deux s'emboitent.
 * <p>
 * Ses prises ({@link CableSockets}) : un cable de donnees qui tend son bras vers le dos ou le dessus du terminal y trouve un presse-etoupe
 * (terminal_sockets) qui va du bord de la case jusqu'a l'ecran incline ; sans lui, le cable flotterait a
 * 6 pixels. Les six booleens suivent les bras des cables sur les six faces (dans le monde, pas autour de l'ecran) : l'ecran qui tourne
 * garde des prises justes sans rien recalculer, et seules celles du dos et du dessus se voient ({@link #socket}). Rien devant l'ecran (une
 * prise le cacherait), rien sur les flancs (le cadre de l'ecran y arrive a 0,5 pixel du bord). Un monde d'avant n'a pas ces prises : le
 * cable de donnees allume qui tend son bras vers le terminal les lui fait revoir a chacun de ses passages ({@link CableSockets.Host}).
 */
public class TerminalBlock extends HorizontalDirectionalBlock implements NetworkBlock, CableSockets.Host {
    public static final MapCodec<TerminalBlock> CODEC = simpleCodec(TerminalBlock::new);
    public static final BooleanProperty MOUNTED = BooleanProperty.create("mounted");
    /** Pied + ecran du modele (terminal_stand), symetrique avant/arriere. */
    private static final VoxelShape SHAPE_Z = Block.box(1, 0, 3, 15, 15, 13);
    private static final VoxelShape SHAPE_X = Block.box(3, 0, 1, 13, 15, 15);
    /** La prise du dessus : le col de 6 pixels (la section du cable), du haut de l'ecran au bord de la case. */
    private static final VoxelShape TOP_SOCKET = Block.box(5, 14.5, 5, 11, 16, 11);
    /** La prise du dos, du dos du corps (a 3 pixels du bord) au bord de la case, selon la face ou elle est. */
    private static final Map<Direction, VoxelShape> BACK_SOCKETS = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 3),
            Direction.SOUTH, Block.box(5, 5, 13, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 3, 11, 11),
            Direction.EAST, Block.box(13, 5, 5, 16, 11, 11)));

    /** Les formes toutes faites : par orientation (4), avec ou sans prise au dos, avec ou sans prise dessus. Lues par plusieurs fils. */
    private final VoxelShape[] shapes = new VoxelShape[4 * 4];

    public TerminalBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MOUNTED, false);
        for (BooleanProperty socket : CableSockets.SOCKETS.values()) {
            state = state.setValue(socket, false);
        }
        registerDefaultState(state);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape body = bodyShape(facing);
            for (int mask = 0; mask < 4; mask++) {
                VoxelShape shape = body;
                if ((mask & 1) != 0) {
                    shape = Shapes.or(shape, BACK_SOCKETS.get(facing.getOpposite()));
                }
                if ((mask & 2) != 0) {
                    shape = Shapes.or(shape, TOP_SOCKET);
                }
                shapes[facing.get2DDataValue() * 4 + mask] = shape.optimize();
            }
        }
    }

    /** Un terminal s'emboite sur une machine au bati industriel. */
    public static boolean mountsOn(BlockState below) {
        return below.getBlock() instanceof fr.piko.block.MachineBlock machine && machine.isIndustrial();
    }

    /**
     * Vrai si l'etat montre une prise sur {@code side} : un cable y tend son bras, et c'est le dos de l'ecran ou le dessus. Les autres
     * booleens (devant, flancs, dessous) suivent aussi les cables, sans rien montrer.
     */
    public static boolean socket(BlockState state, Direction side) {
        BooleanProperty socket = CableSockets.SOCKETS.get(side);
        return (side == Direction.UP || side == state.getValue(FACING).getOpposite()) && state.hasProperty(socket) && state.getValue(socket);
    }

    /**
     * Le corps du terminal (sans ses prises) tourne vers {@code facing} : pied et ecran. Le terminal d'acces aux motifs monte plus haut.
     * Appele pendant la construction du bloc : la reponse ne doit dependre d'aucun champ.
     */
    protected VoxelShape bodyShape(Direction facing) {
        return facing.getAxis() == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MOUNTED);
        CableSockets.SOCKETS.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(MOUNTED, mountsOn(context.getLevel().getBlockState(context.getClickedPos().below())));
        return CableSockets.refresh(state, context.getLevel(), context.getClickedPos(), null);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        if (!updated.is(this)) {
            return updated;
        }
        updated = updated.setValue(CableSockets.SOCKETS.get(direction), CableSockets.plugged(neighborState, direction));
        return direction == Direction.DOWN ? updated.setValue(MOUNTED, mountsOn(neighborState)) : updated;
    }

    /** Recalcule les prises du terminal en {@code pos} et les montre si elles ont change (le passage d'un cable allume, un monde d'avant). */
    @Override
    public void refreshSockets(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this)) {
            BlockState plugged = CableSockets.refresh(state, level, pos, null);
            if (plugged != state) {
                level.setBlock(pos, plugged, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        int mask = (socket(state, facing.getOpposite()) ? 1 : 0) | (socket(state, Direction.UP) ? 2 : 0);
        return shapes[facing.get2DDataValue() * 4 + mask];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TerminalMenu(id, inventory, pos), getName()),
                    buf -> TerminalMenu.write(buf, pos, null));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
