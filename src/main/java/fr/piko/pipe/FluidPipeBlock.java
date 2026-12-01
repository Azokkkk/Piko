package fr.piko.pipe;

import fr.piko.api.pipe.PipeTier;
import java.util.function.Supplier;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Tuyau de liquide (tube de 6 px) : se relie aux tuyaux de liquide et aux blocs qui ont un reservoir.
 * Pose entre deux reseaux de liquides differents, il ne rejoint que le premier compatible : jamais de melange.
 */
public class FluidPipeBlock extends PipeBlock {
    private final boolean gas;

    public FluidPipeBlock(Supplier<? extends PipeTier> tier, Properties properties) {
        this(tier, false, properties);
    }

    /** {@code gas} : tuyau a gaz, qui ne se relie qu'aux tuyaux a gaz et ne porte que des gaz. */
    public FluidPipeBlock(Supplier<? extends PipeTier> tier, boolean gas, Properties properties) {
        super(tier, 3, properties, PikoBlockEntities.FLUID_PIPE);
        this.gas = gas;
    }

    public boolean gas() {
        return gas;
    }

    @Override
    protected boolean sameFamily(BlockState state) {
        return state.getBlock() instanceof FluidPipeBlock other && other.gas == gas;
    }

    @Override
    protected boolean hasEndpoint(Level level, BlockPos neighbor, Direction face) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, neighbor, face) != null;
    }

    @Override
    protected boolean canJoin(Level level, BlockPos pos, Direction direction) {
        FluidStack wanted = fluidOf(level, pos.relative(direction));
        if (wanted.isEmpty()) {
            return true;
        }
        // Le premier voisin rempli (dans l'ordre des directions) fixe le liquide du nouveau tuyau
        for (Direction earlier : Direction.values()) {
            if (earlier == direction) {
                return true;
            }
            BlockPos other = pos.relative(earlier);
            if (sameFamily(level.getBlockState(other))) {
                FluidStack fluid = fluidOf(level, other);
                if (!fluid.isEmpty()) {
                    return FluidStack.isSameFluidSameComponents(fluid, wanted);
                }
            }
        }
        return true;
    }

    private static FluidStack fluidOf(Level level, BlockPos pipe) {
        return level.getBlockEntity(pipe) instanceof FluidPipeBlockEntity entity ? entity.share() : FluidStack.EMPTY;
    }

    @Override
    protected void networkChanged(Level level) {
        FluidPipeNetwork.invalidate(level);
    }
}
