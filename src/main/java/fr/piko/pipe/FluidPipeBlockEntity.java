package fr.piko.pipe;

import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Tuyau de liquide : garde sa part du liquide du reseau (sauvegardee, perdue si on le casse).
 * Le reseau fait tout le travail une fois par tick ; les clients ne recoivent que le liquide et un niveau sur 8.
 */
public class FluidPipeBlockEntity extends PipeBlockEntity {
    public static final int LEVELS = 8;

    private FluidStack share = FluidStack.EMPTY;
    private int shownLevel;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.FLUID_PIPE.get(), pos, state);
    }

    public FluidStack share() {
        return share;
    }

    /** Niveau affiche (0 a 8). */
    public int shownLevel() {
        return shownLevel;
    }

    public void setShare(FluidStack fluid) {
        boolean sameFluid = FluidStack.isSameFluidSameComponents(share, fluid);
        share = fluid;
        setChanged();
        int level = fluid.isEmpty() ? 0 : Math.max(1, (int) Math.ceil((double) fluid.getAmount() * LEVELS / tier().fluidCapacity()));
        if (!sameFluid || level != shownLevel) {
            shownLevel = level;
            sync();
        }
    }

    @Override
    public void serverTick() {
        FluidPipeNetwork.of(level, worldPosition).tick(level);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!share.isEmpty()) {
            tag.put("fluid", share.save(registries));
        }
        tag.putByte("shown", (byte) shownLevel);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        share = tag.contains("fluid") ? FluidStack.parseOptional(registries, tag.getCompound("fluid")) : FluidStack.EMPTY;
        shownLevel = tag.getByte("shown");
    }
}
