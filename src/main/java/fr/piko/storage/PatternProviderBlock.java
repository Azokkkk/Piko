package fr.piko.storage;

import fr.piko.block.PushSides;
import fr.piko.block.WrenchTarget;
import fr.piko.registry.PikoBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fournisseur de motifs : un bloc du reseau qui pousse les entrees de ses motifs vers ses voisins. Comme celui d'AE2 : par defaut vers tous
 * (ALL_SIDES), et la cle ou l'ecran le fixent sur une seule face, sa plaque (FACING). En mode toutes faces, FACING ne fait que tourner le
 * modele. Meme invalidation du reseau que l'importeur ({@link TransferBlock}) ; mais un cube plein, pas un collier.
 * <p>
 * Un monde d'avant n'a pas ALL_SIDES : il vaut faux, le fournisseur garde sa face, et son entite verifie au premier tick s'il peut passer a
 * toutes les faces sans rien changer a ce qu'il sert ({@link PatternProviderBlockEntity}).
 */
public class PatternProviderBlock extends TransferBlock implements WrenchTarget {
    /** Vrai : il pousse vers tous ses voisins. Faux : seulement par sa plaque, la face FACING. */
    public static final BooleanProperty ALL_SIDES = BooleanProperty.create("all_sides");

    public PatternProviderBlock(Properties properties) {
        super(properties, PikoBlockEntities.PATTERN_PROVIDER);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ALL_SIDES, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ALL_SIDES);
    }

    /**
     * Pose : toutes les faces. La plaque du modele regarde le bloc clique s'il est a cote (une machine, d'ordinaire), sinon elle part devant le
     * joueur et l'ecran le regarde ; jamais vers le haut ou le bas, ou le modele serait couche.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked.getOpposite() : context.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, facing).setValue(ALL_SIDES, true);
    }

    /** Un cube plein : les cables le touchent deja, il n'a pas de prises. */
    @Override
    protected boolean hasSockets() {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** La face par laquelle il pousse, ou {@code null} : toutes. */
    @Nullable
    public static Direction pushSide(BlockState state) {
        return state.getValue(ALL_SIDES) ? null : state.getValue(FACING);
    }

    /**
     * L'etat qui pousse par {@code side} ({@code null} : toutes les faces). Passer a toutes les faces garde la plaque ou elle est, sauf en haut
     * ou en bas : le modele toutes faces se redresse vers {@code upright}.
     */
    public static BlockState withPushSide(BlockState state, @Nullable Direction side, Direction upright) {
        if (side != null) {
            return state.setValue(FACING, side).setValue(ALL_SIDES, false);
        }
        Direction facing = state.getValue(FACING);
        return state.setValue(FACING, facing.getAxis().isHorizontal() ? facing : upright).setValue(ALL_SIDES, true);
    }

    /** Un coup de cle : voir {@link PushSides#wrench} ; le joueur lit le resultat au-dessus de sa barre. */
    @Override
    public void wrench(Level level, BlockPos pos, Direction clicked, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        Direction side = PushSides.wrench(pushSide(state), clicked);
        level.setBlock(pos, withPushSide(state, side, player != null ? player.getDirection() : Direction.NORTH), Block.UPDATE_ALL);
        if (player != null) {
            player.displayClientMessage(PushSides.message(side), true);
        }
    }

    /** Un voisin casse : le fournisseur ne tire plus les produits de ce cote-la (voir {@link PatternProviderBlockEntity#forgetSide}). */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockState(neighborPos).isAir() && level.getBlockEntity(pos) instanceof PatternProviderBlockEntity provider) {
            Direction side = Direction.fromDelta(neighborPos.getX() - pos.getX(), neighborPos.getY() - pos.getY(), neighborPos.getZ() - pos.getZ());
            if (side != null) {
                provider.forgetSide(side);
            }
        }
    }
}
