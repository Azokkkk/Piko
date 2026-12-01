package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La surface du portail stellaire. Elle n'existe que tant que le controleur la garde ouverte ; c'est lui qui choisit
 * la destination et paye le passage.
 */
public class StellarPortalBlock extends Block implements Portal {
    public static final MapCodec<StellarPortalBlock> CODEC = simpleCodec(StellarPortalBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final VoxelShape X_SHAPE = box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape Z_SHAPE = box(6, 0, 0, 10, 16, 16);

    public StellarPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    /** Un voisin du plan qui n'est plus portail, cadre ou controleur : le portail s'efface (comme celui du Nether). */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        boolean inPlane = direction.getAxis() == state.getValue(AXIS) || direction.getAxis() == Direction.Axis.Y;
        boolean holds = neighbor.is(this) || neighbor.is(PikoBlocks.STELLAR_PORTAL_FRAME.get())
                || neighbor.is(PikoBlocks.STELLAR_PORTAL_CONTROLLER.get());
        return inPlane && !holds ? Blocks.AIR.defaultBlockState() : state;
    }

    /** Seules les creatures traversent : un objet jete ne coute pas 25 kFE. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof net.minecraft.world.entity.LivingEntity && entity.canUsePortal(false)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    /** Deux secondes pour un joueur en survie (le temps de reculer), immediat sinon. */
    @Override
    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return entity instanceof Player player ? (player.getAbilities().invulnerable ? 1 : 40) : 0;
    }

    @Nullable
    @Override
    public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        StellarPortalControllerBlockEntity controller = controller(level, pos, level.getBlockState(pos));
        return controller == null ? null : controller.travel(level, entity);
    }

    @Override
    public Transition getLocalTransition() {
        return Transition.CONFUSION;
    }

    /** Le controleur est au milieu de la rangee du bas, sous l'ouverture de 3 x 3. */
    @Nullable
    public static StellarPortalControllerBlockEntity controller(Level level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(AXIS)) {
            return null;
        }
        Direction right = state.getValue(AXIS) == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        for (int down = 1; down <= 3; down++) {
            for (int side = -1; side <= 1; side++) {
                if (level.getBlockEntity(pos.below(down).relative(right, side)) instanceof StellarPortalControllerBlockEntity found) {
                    return found;
                }
            }
        }
        return null;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(100) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, fr.piko.registry.PikoSounds.PORTAL_AMBIENT.get(),
                    SoundSource.BLOCKS, 0.5f, 0.85f + random.nextFloat() * 0.3f, false);
        }
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        for (int i = 0; i < 2; i++) {
            double px = pos.getX() + (x ? random.nextDouble() : 0.5 + (random.nextDouble() - 0.5) * 0.3);
            double pz = pos.getZ() + (x ? 0.5 + (random.nextDouble() - 0.5) * 0.3 : random.nextDouble());
            double py = pos.getY() + random.nextDouble();
            double out = (random.nextDouble() - 0.5) * 0.08;
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, px, py, pz,
                    x ? 0 : out, 0.01, x ? out : 0);
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}
