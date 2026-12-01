package fr.piko.chem;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Electrolyseur : 200 FE/t, 10 mB/t d'eau -> 10 mB/t d'hydrogene + 5 mB/t d'oxygene.
 * L'eau entre par toutes les faces ; l'oxygene sort par le dessus, l'hydrogene par les autres faces.
 */
public class ElectrolyzerBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int WATER_PER_TICK = 10;
    public static final int HYDROGEN_PER_TICK = 10;
    public static final int OXYGEN_PER_TICK = 5;
    public static final int ENERGY_PER_TICK = 200;
    private static final MachineLayout LAYOUT = new MachineLayout(List.of(), MachineLayout.Progress.ARROW, 94, 35, true, true, true, true);

    private final FluidTank water = Tanks.tank(4_000, Tanks.water().or(Tanks.only(PikoFluid.HEAVY_WATER)), this::setChanged);
    /** Hydrogene, ou deuterium quand l'electrolyseur recoit de l'eau lourde. */
    private final FluidTank hydrogen = Tanks.tank(4_000, Tanks.only(PikoFluid.HYDROGEN).or(Tanks.only(PikoFluid.DEUTERIUM)), this::setChanged);
    private final FluidTank oxygen = Tanks.tank(4_000, Tanks.only(PikoFluid.OXYGEN), this::setChanged);
    private final MachineItemHandler none = new MachineItemHandler(0, (s, i) -> false, s -> 0, s -> {});
    private boolean working;

    public ElectrolyzerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.ELECTROLYZER.get(), pos, state, 40_000, 2_000, 0);
    }

    /** Poignee de liquide d'une face : l'eau entre partout, l'oxygene sort par le dessus, l'hydrogene ailleurs. */
    public IFluidHandler fluids(@Nullable Direction side) {
        return Tanks.ports(water, side == Direction.UP ? oxygen : hydrogen);
    }

    public FluidTank water() {
        return water;
    }

    public FluidTank hydrogen() {
        return hydrogen;
    }

    public FluidTank oxygen() {
        return oxygen;
    }

    /** Ce que donne l'eau du reservoir : hydrogene pour l'eau, deuterium pour l'eau lourde. */
    public PikoFluid product() {
        return PikoFluids.of(water.getFluid()) == PikoFluid.HEAVY_WATER ? PikoFluid.DEUTERIUM : PikoFluid.HYDROGEN;
    }

    @Override
    public void serverTick() {
        FluidStack made = PikoFluids.get(product()).stack(HYDROGEN_PER_TICK);
        working = water.getFluidAmount() >= WATER_PER_TICK && hydrogen.fill(made, IFluidHandler.FluidAction.SIMULATE) == HYDROGEN_PER_TICK
                && oxygen.getSpace() >= OXYGEN_PER_TICK && energy.getEnergyStored() >= ENERGY_PER_TICK;
        if (working) {
            energy.forceExtract(ENERGY_PER_TICK);
            water.drain(WATER_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
            hydrogen.fill(made, IFluidHandler.FluidAction.EXECUTE);
            oxygen.fill(PikoFluids.get(PikoFluid.OXYGEN).stack(OXYGEN_PER_TICK), IFluidHandler.FluidAction.EXECUTE);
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
            case PROGRESS -> working ? 1 : 0;
            case MAX_PROGRESS -> 1;
            case FLUID -> water.getFluidAmount();
            case MAX_FLUID, MAX_FLUID2, MAX_FLUID3 -> 4_000;
            case FLUID_KIND -> PikoFluids.of(water.getFluid()) == PikoFluid.HEAVY_WATER ? GuiValue.kindOf(PikoFluid.HEAVY_WATER)
                    : GuiValue.kindOf(net.minecraft.world.level.material.Fluids.WATER);
            case FLUID2 -> hydrogen.getFluidAmount();
            case FLUID2_KIND -> hydrogen.isEmpty() ? GuiValue.kindOf(product()) : GuiValue.kindOf(hydrogen.getFluid());
            case FLUID3 -> oxygen.getFluidAmount();
            case FLUID3_KIND -> GuiValue.kindOf(PikoFluid.OXYGEN);
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.put("hydrogen", hydrogen.writeToNBT(registries, new CompoundTag()));
        tag.put("oxygen", oxygen.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        hydrogen.readFromNBT(registries, tag.getCompound("hydrogen"));
        oxygen.readFromNBT(registries, tag.getCompound("oxygen"));
    }
}
