package fr.piko.chem;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Pompe : 50 mB/t d'eau depuis une source d'eau juste dessous (sans la vider), poussee vers le bloc du dessus. */
public class PumpBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int RATE = 50;
    public static final int ENERGY_PER_TICK = 10;
    private static final MachineLayout LAYOUT = new MachineLayout(List.of(), MachineLayout.Progress.NONE, 0, 0, true);

    private final FluidTank tank = Tanks.tank(4_000, Tanks.water(), this::setChanged);
    private final MachineItemHandler none = new MachineItemHandler(0, (s, i) -> false, s -> 0, s -> {});

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.PUMP.get(), pos, state, 10_000, 500, 0);
    }

    public IFluidHandler fluids() {
        return Tanks.ports(null, tank);
    }

    public FluidTank tank() {
        return tank;
    }

    @Override
    public void serverTick() {
        var below = level.getFluidState(worldPosition.below());
        boolean working = below.isSource() && below.is(FluidTags.WATER) && energy.getEnergyStored() >= ENERGY_PER_TICK
                && tank.getSpace() >= RATE;
        if (working) {
            energy.forceExtract(ENERGY_PER_TICK);
            tank.fill(new FluidStack(Fluids.WATER, RATE), IFluidHandler.FluidAction.EXECUTE);
        }
        IFluidHandler above = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.above(), Direction.DOWN);
        if (above != null && !tank.isEmpty()) {
            int moved = above.fill(tank.getFluid().copyWithAmount(Math.min(tank.getFluidAmount(), RATE * 2)), IFluidHandler.FluidAction.EXECUTE);
            tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != working) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, working), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return none;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case FLUID -> tank.getFluidAmount();
            case MAX_FLUID -> tank.getCapacity();
            case FLUID_KIND -> GuiValue.kindOf(net.minecraft.world.level.material.Fluids.WATER);
            default -> 0;
        };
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
}
