package fr.piko.storage;

import fr.piko.api.storage.PikoNetworks;

import fr.piko.api.storage.NetworkBlock;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.block.PikoEntityBlock;
import fr.piko.cable.CableSockets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Importeur / exportateur (et l'acces d'energie, l'interface d'inventaire, faits sur eux) : la face FACING est collee au coffre (ou a la
 * machine) cible. Comme le bus d'import d'AE2, le bloc ne couvre pas la face de sa cible : sa tete (l'entonnoir de l'importeur, la buse de
 * l'exportateur, piko_machines.port) laisse un anneau libre de 3 pixels, ou le joueur vise encore la cible ; derriere, un moyeu de 8 pixels.
 * <p>
 * Sur chaque autre face, une prise ({@link CableSockets}) quand un cable y tend son bras : elle va du moyeu au bord de la case, ou le bras la
 * rejoint. Un monde d'avant n'a pas ces prises (elles valent faux) : le bloc les recalcule de lui-meme toutes les {@link #RECHECK_TICKS}.
 */
public class TransferBlock extends PikoEntityBlock implements NetworkBlock, CableSockets.Host {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;
    /** Le bloc reverifie ses prises a ce rythme : un monde d'avant les a toutes eteintes, et une mise a jour manquee se rattrape. */
    public static final int RECHECK_TICKS = 100;

    /** Le moyeu, au centre de la case. */
    private static final VoxelShape HUB = Block.box(4, 4, 4, 12, 12, 12);
    /** La prise de chaque face : un col de 6 pixels (la section du cable) du bord de la case au moyeu, cercle d'une bague pres du bord. */
    private static final Map<Direction, VoxelShape> SOCKET_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            SOCKET_SHAPES.put(side, Shapes.or(slab(side, 0, 4, 5, 11), slab(side, 0.75, 2.5, 4.5, 11.5)));
        }
    }

    /**
     * La tete collee a la cible : l'entonnoir qui aspire (importeur) ou la buse qui pousse (exportateur). Chacune a ses formes toutes faites,
     * une par orientation et par jeu de prises (6 x 64) : lues par plusieurs fils (rendu, serveur), elles ne changent jamais.
     */
    public enum Head {
        /** Embouchure de 10 pixels contre la cible, qui se resserre vers le moyeu. Chaque piece : profondeur [debut, fin], section [bas, haut]. */
        FUNNEL(new double[][] {{0, 1, 3, 13}, {1, 2.5, 4, 12}, {2.5, 4, 5, 11}}),
        /** Pointe de 6 pixels contre la cible, qui s'evase vers une bride de 10 pixels devant le moyeu. */
        NOZZLE(new double[][] {{0, 1, 5, 11}, {1, 2.5, 4, 12}, {2.5, 4, 3, 13}});

        private final VoxelShape[] shapes = new VoxelShape[6 * 64];

        Head(double[][] pieces) {
            for (Direction facing : Direction.values()) {
                VoxelShape body = HUB;
                for (double[] piece : pieces) {
                    body = Shapes.or(body, slab(facing, piece[0], piece[1], piece[2], piece[3]));
                }
                for (int mask = 0; mask < 64; mask++) {
                    VoxelShape shape = body;
                    for (Direction side : Direction.values()) {
                        if (side != facing && (mask & (1 << side.ordinal())) != 0) {
                            shape = Shapes.or(shape, SOCKET_SHAPES.get(side));
                        }
                    }
                    shapes[facing.ordinal() * 64 + mask] = shape.optimize();
                }
            }
        }

        /** La forme du bloc dans l'etat {@code state} : sa tete tournee vers FACING, le moyeu et ses prises ({@link #socket}). */
        public VoxelShape shape(BlockState state) {
            int mask = 0;
            for (Direction side : Direction.values()) {
                if (socket(state, side)) {
                    mask |= 1 << side.ordinal();
                }
            }
            return shapes[state.getValue(FACING).ordinal() * 64 + mask];
        }
    }

    private final Head head;

    public TransferBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        this(properties, type, Head.FUNNEL);
    }

    public TransferBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type, Head head) {
        super(properties, type);
        this.head = head;
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH);
        if (hasSockets()) {
            for (BooleanProperty socket : CableSockets.SOCKETS.values()) {
                state = state.setValue(socket, false);
            }
        }
        registerDefaultState(state);
    }

    /**
     * Vrai : le bloc a des prises pour les cables. Un sous-bloc qui remplit sa case (le fournisseur de motifs) n'en a pas besoin. Appele pendant
     * la construction du bloc (la definition de ses etats) : la reponse ne doit dependre d'aucun champ.
     */
    protected boolean hasSockets() {
        return true;
    }

    public Head head() {
        return head;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        if (hasSockets()) {
            CableSockets.SOCKETS.values().forEach(builder::add);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withSockets(defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite()), context.getLevel(),
                context.getClickedPos());
    }

    /** L'etat avec ses prises recalculees d'apres ses voisins (inchange pour un bloc sans prises). */
    public BlockState withSockets(BlockState state, Level level, BlockPos pos) {
        return hasSockets() ? CableSockets.refresh(state, level, pos, state.getValue(FACING)) : state;
    }

    /** Vrai si l'etat montre une prise sur {@code side} : jamais sur la face collee a la cible. */
    public static boolean socket(BlockState state, Direction side) {
        BooleanProperty socket = CableSockets.SOCKETS.get(side);
        return side != state.getValue(FACING) && state.hasProperty(socket) && state.getValue(socket);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        if (!hasSockets()) {
            return state;
        }
        return state.setValue(CableSockets.SOCKETS.get(direction), direction != state.getValue(FACING) && CableSockets.plugged(neighbor, direction));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return head.shape(state);
    }

    /**
     * Le tick de l'entite, et de temps en temps (decale d'un bloc a l'autre) la verification des prises. Un bloc sans prises garde le tick de
     * l'entite seul.
     */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        BlockEntityTicker<T> entity = super.getTicker(level, state, blockEntityType);
        if (entity == null || !hasSockets()) {
            return entity;
        }
        return (l, pos, s, blockEntity) -> {
            entity.tick(l, pos, s, blockEntity);
            if (Math.floorMod(l.getGameTime() + pos.asLong(), RECHECK_TICKS) == 0 && !blockEntity.isRemoved()) {
                refreshSockets(l, pos);
            }
        };
    }

    /** Recalcule les prises du bloc en {@code pos} et les montre si elles ont change. */
    @Override
    public void refreshSockets(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this)) {
            BlockState plugged = withSockets(state, level, pos);
            if (plugged != state) {
                level.setBlock(pos, plugged, Block.UPDATE_ALL);
            }
        }
    }

    /** Boite collee a la face {@code side} : profondeur [near, far] depuis cette face, section [lo, hi] sur les deux autres axes. */
    private static VoxelShape slab(Direction side, double near, double far, double lo, double hi) {
        boolean negative = side.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        double min = negative ? near : 16 - far;
        double max = negative ? far : 16 - near;
        return switch (side.getAxis()) {
            case X -> Block.box(min, lo, lo, max, hi, hi);
            case Y -> Block.box(lo, min, lo, hi, max, hi);
            case Z -> Block.box(lo, lo, min, hi, hi, max);
        };
    }

    /**
     * Pose ou changement d'etat : le reseau se recalcule quand le bloc arrive. La cle qui tourne le bloc deplace sa face collee : ses prises se
     * recalculent au tick suivant (l'ancienne face collee peut avoir un cable, la nouvelle n'en montre jamais). Pas tout de suite : changer
     * l'etat pendant sa propre pose laisserait a l'entite l'etat d'avant.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PikoNetworks.onPlace(state, level, pos, oldState);
        if (!level.isClientSide && hasSockets() && oldState.is(this) && oldState.getValue(FACING) != state.getValue(FACING)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (hasSockets()) {
            refreshSockets(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
