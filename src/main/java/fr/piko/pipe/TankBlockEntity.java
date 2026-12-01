package fr.piko.pipe;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Reservoir : 32 000 mB d'un seul liquide, garde son contenu quand on le casse, affiche son niveau. */
public class TankBlockEntity extends PikoBlockEntity {
    public static final int CAPACITY = 32_000;
    public static final int GAS_CAPACITY = 64_000;
    /** Paliers d'affichage : on ne previent les clients que si le niveau visible change. */
    private static final int DISPLAY_STEPS = 64;

    private final boolean gas;
    private final FluidTank tank;
    private int shownStep = -1;
    private FluidStack shownFluid = FluidStack.EMPTY;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.TANK.get(), pos, state);
        this.gas = state.getBlock() instanceof TankBlock block && block.gas();
        this.tank = new FluidTank(gas ? GAS_CAPACITY : CAPACITY, stack -> fr.piko.registry.PikoFluids.isGas(stack) == gas) {
            @Override
            protected void onContentsChanged() {
                setChanged();
                syncIfVisible();
            }
        };
    }

    public int capacity() {
        return tank.getCapacity();
    }

    public boolean gas() {
        return gas;
    }

    public FluidTank tank() {
        return tank;
    }

    private void syncIfVisible() {
        if (level == null || level.isClientSide) {
            return;
        }
        int step = tank.getFluidAmount() * DISPLAY_STEPS / tank.getCapacity() + (tank.isEmpty() ? 0 : 1);
        if (step != shownStep || !FluidStack.isSameFluidSameComponents(shownFluid, tank.getFluid())) {
            shownStep = step;
            shownFluid = tank.getFluid().copy();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) {
            components.set(PikoDataComponents.FLUID.get(), SimpleFluidContent.copyOf(tank.getFluid()));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SimpleFluidContent content = input.get(PikoDataComponents.FLUID.get());
        if (content != null) {
            tank.setFluid(content.copy());
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("tank");
    }
}
