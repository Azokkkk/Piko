package fr.piko.pipe;

import fr.piko.api.pipe.PipeTier;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.block.PikoEntityBlock;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Base des tuyaux. Chaque cote a un mode (dans l'entite, regle a la cle) et un etat de bloc pour le modele
 * (rien / bras / bras avec bride d'extraction). Un tuyau se relie aux tuyaux de sa famille et aux blocs
 * qui ont la bonne capacite (inventaire ou reservoir).
 */
public abstract class PipeBlock extends PikoEntityBlock {
    public static final Map<Direction, EnumProperty<PipeSide>> SIDES = new EnumMap<>(Direction.class);

    static {
        for (Direction direction : Direction.values()) {
            SIDES.put(direction, EnumProperty.create(direction.getName(), PipeSide.class));
        }
    }

    private final Supplier<? extends PipeTier> tier;
    /** Demi-epaisseur du tube en pixels (4 = tube de 8 px). */
    private final int radius;
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    /** {@code tier} est lu a la demande : le registre des paliers est rempli apres celui des blocs. */
    protected PipeBlock(Supplier<? extends PipeTier> tier, int radius, Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
        this.tier = tier;
        this.radius = radius;
        BlockState state = stateDefinition.any();
        for (EnumProperty<PipeSide> side : SIDES.values()) {
            state = state.setValue(side, PipeSide.NONE);
        }
        registerDefaultState(state);
    }

    public PipeTier tier() {
        return tier.get();
    }

    /** Meme famille de tuyau (objets avec objets, liquides avec liquides). */
    protected abstract boolean sameFamily(BlockState state);

    /** Le voisin offre-t-il la capacite voulue sur la face qui nous regarde ? */
    protected abstract boolean hasEndpoint(Level level, BlockPos neighbor, Direction face);

    /** Peut-on se relier a ce tuyau voisin au moment de la pose ? (les liquides refusent de se melanger) */
    protected boolean canJoin(Level level, BlockPos pos, Direction direction) {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.computeIfAbsent(state, s -> {
            double lo = 8 - radius;
            double hi = 8 + radius;
            VoxelShape shape = Block.box(lo, lo, lo, hi, hi, hi);
            for (Direction d : Direction.values()) {
                if (s.getValue(SIDES.get(d)) != PipeSide.NONE) {
                    shape = Shapes.or(shape, Block.box(
                            d.getStepX() < 0 ? 0 : d.getStepX() > 0 ? hi : lo, d.getStepY() < 0 ? 0 : d.getStepY() > 0 ? hi : lo,
                            d.getStepZ() < 0 ? 0 : d.getStepZ() > 0 ? hi : lo, d.getStepX() < 0 ? lo : d.getStepX() > 0 ? 16 : hi,
                            d.getStepY() < 0 ? lo : d.getStepY() > 0 ? 16 : hi, d.getStepZ() < 0 ? lo : d.getStepZ() > 0 ? 16 : hi));
                }
            }
            return shape;
        });
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placementState(context.getLevel(), context.getClickedPos());
    }

    /** Cotes d'un tuyau qu'on vient de poser : relie aux tuyaux compatibles et aux blocs qui ont la capacite. */
    private BlockState placementState(Level level, BlockPos pos) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            BlockState other = level.getBlockState(neighbor);
            boolean link = sameFamily(other)
                    ? notDisabled(level, neighbor, direction.getOpposite()) && canJoin(level, pos, direction)
                    : hasEndpoint(level, neighbor, direction.getOpposite());
            state = state.setValue(SIDES.get(direction), link ? PipeSide.CONNECTED : PipeSide.NONE);
        }
        return state;
    }

    /**
     * Recalcule tous les cotes comme a la pose, en gardant les modes de la cle, et aligne les tuyaux voisins.
     * Sert aux tuyaux poses sans joueur (tests, structures).
     */
    public void refresh(Level level, BlockPos pos) {
        BlockState state = placementState(level, pos);
        PipeBlockEntity pipe = level.getBlockEntity(pos) instanceof PipeBlockEntity entity ? entity : null;
        for (Direction direction : Direction.values()) {
            SideMode mode = pipe == null ? SideMode.NORMAL : pipe.mode(direction);
            PipeSide side = state.getValue(SIDES.get(direction));
            boolean towardPipe = sameFamily(level.getBlockState(pos.relative(direction)));
            if (mode == SideMode.DISABLED) {
                side = PipeSide.NONE;
            } else if (mode == SideMode.EXTRACT && side == PipeSide.CONNECTED && !towardPipe) {
                side = PipeSide.EXTRACT;
            }
            state = state.setValue(SIDES.get(direction), side);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.relative(direction);
            BlockState neighbor = level.getBlockState(neighborPos);
            if (sameFamily(neighbor)) {
                PipeSide value = state.getValue(SIDES.get(direction)) != PipeSide.NONE ? PipeSide.CONNECTED : PipeSide.NONE;
                level.setBlock(neighborPos, neighbor.setValue(SIDES.get(direction.getOpposite()), value), Block.UPDATE_ALL);
            }
        }
        networkChanged(level);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(SIDES.get(direction), computeSide(state, level, pos, direction, neighbor));
    }

    /** Etat d'un cote d'apres son mode et le voisin ; entre tuyaux, on suit la decision du voisin (pose, cle). */
    private PipeSide computeSide(BlockState state, LevelAccessor access, BlockPos pos, Direction direction, BlockState neighbor) {
        SideMode mode = access.getBlockEntity(pos) instanceof PipeBlockEntity pipe ? pipe.mode(direction) : SideMode.NORMAL;
        if (mode == SideMode.DISABLED) {
            return PipeSide.NONE;
        }
        if (sameFamily(neighbor)) {
            return neighbor.getValue(SIDES.get(direction.getOpposite())) != PipeSide.NONE ? PipeSide.CONNECTED : PipeSide.NONE;
        }
        if (!(access instanceof Level level) || !hasEndpoint(level, pos.relative(direction), direction.getOpposite())) {
            return PipeSide.NONE;
        }
        return mode == SideMode.EXTRACT ? PipeSide.EXTRACT : PipeSide.CONNECTED;
    }

    private boolean notDisabled(LevelAccessor level, BlockPos pipe, Direction side) {
        return !(level.getBlockEntity(pipe) instanceof PipeBlockEntity entity) || entity.mode(side) != SideMode.DISABLED;
    }

    /**
     * Cle a molette sur un cote : Normal -> Extraction -> Coupe -> Normal (sans extraction vers un autre tuyau).
     * Met a jour ce tuyau et, entre deux tuyaux, le cote d'en face.
     */
    public SideMode cycleSide(Level level, BlockPos pos, Direction side, Player player) {
        if (!(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) {
            return SideMode.NORMAL;
        }
        BlockPos neighborPos = pos.relative(side);
        boolean towardPipe = sameFamily(level.getBlockState(neighborPos));
        SideMode mode = pipe.mode(side).next(!towardPipe);
        setMode(level, pos, side, mode);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.piko.pipe.mode",
                    Component.translatable("message.piko.side." + side.getName()),
                    Component.translatable("message.piko.pipe.mode." + mode.name().toLowerCase(java.util.Locale.ROOT))), true);
        }
        return mode;
    }

    /** Change le mode d'un cote et redessine les deux tuyaux concernes. */
    public void setMode(Level level, BlockPos pos, Direction side, SideMode mode) {
        if (!(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) {
            return;
        }
        pipe.setMode(side, mode);
        BlockPos neighborPos = pos.relative(side);
        BlockState neighbor = level.getBlockState(neighborPos);
        BlockState state = level.getBlockState(pos);
        if (sameFamily(neighbor)) {
            boolean linked = mode != SideMode.DISABLED && notDisabled(level, neighborPos, side.getOpposite());
            PipeSide value = linked ? PipeSide.CONNECTED : PipeSide.NONE;
            level.setBlock(pos, state.setValue(SIDES.get(side), value), Block.UPDATE_ALL);
            level.setBlock(neighborPos, neighbor.setValue(SIDES.get(side.getOpposite()), value), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, state.setValue(SIDES.get(side), computeSide(state, level, pos, side, neighbor)), Block.UPDATE_ALL);
        }
        networkChanged(level);
    }

    /** Cote vise par un clic : le bras touche, ou la face cliquee si on vise le centre du tuyau. */
    public Direction targetSide(BlockPos pos, Vec3 hit, Direction clickedFace) {
        Vec3 local = hit.subtract(Vec3.atCenterOf(pos));
        double limit = radius / 16.0 + 0.01;
        Direction best = clickedFace;
        double max = limit;
        for (Direction direction : Direction.values()) {
            double along = local.x * direction.getStepX() + local.y * direction.getStepY() + local.z * direction.getStepZ();
            if (along > max) {
                max = along;
                best = direction;
            }
        }
        return best;
    }

    /** Appele quand la forme du reseau change (pose, casse, cle, voisin). */
    protected void networkChanged(Level level) {}

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState != state) {
            networkChanged(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock())) {
            networkChanged(level);
        }
    }
}
