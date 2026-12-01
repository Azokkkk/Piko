package fr.piko.generator;

import fr.piko.PikoConfig;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.machine.AutomationItemHandler;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Brule de la lave : 100 mB = 200 ticks de production. Accepte seaux et tuyaux. */
public class GeothermalGeneratorBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int CAPACITY = 80_000;
    public static final int MAX_OUTPUT = 4_000;
    public static final int TANK = 4_000;
    public static final int LAVA_PER_CYCLE = 100;
    public static final int TICKS_PER_CYCLE = 200;
    private static final int BUCKET_IN = 0;
    private static final int BUCKET_OUT = 1;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.fuel(BUCKET_IN, 44, 20), SlotSpec.output(BUCKET_OUT, 44, 52)), MachineLayout.Progress.FLAME, 100, 36, true);
    private static final List<Direction> ALL_SIDES = List.of(Direction.values());

    private final MachineItemHandler items;
    private final IItemHandler automation;
    private final FluidTank tank;
    private int burnTime;

    public GeothermalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.GEOTHERMAL_GENERATOR.get(), pos, state, CAPACITY, 0, MAX_OUTPUT);
        this.items = new MachineItemHandler(2, (slot, stack) -> slot == BUCKET_IN && stack.is(Items.LAVA_BUCKET), slot -> slot == BUCKET_IN ? 1 : 16,
                slot -> setChanged());
        this.automation = new AutomationItemHandler(items, slot -> slot == BUCKET_IN, slot -> slot == BUCKET_OUT);
        this.tank = new FluidTank(TANK, fluid -> fluid.is(FluidTags.LAVA)) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    public IItemHandler automationItems() {
        return automation;
    }

    public IFluidHandler fluidHandler() {
        return tank;
    }

    public FluidTank tank() {
        return tank;
    }

    public int rate() {
        return PikoConfig.GEOTHERMAL_FE_PER_TICK.get();
    }

    @Override
    public void serverTick() {
        emptyBucket();
        if (burnTime <= 0 && energy.getSpace() > 0 && tank.getFluidAmount() >= LAVA_PER_CYCLE) {
            tank.drain(LAVA_PER_CYCLE, IFluidHandler.FluidAction.EXECUTE);
            burnTime = TICKS_PER_CYCLE;
        }
        boolean burning = burnTime > 0;
        if (burning) {
            burnTime--;
            energy.forceInsert(rate());
            setChanged();
        }
        EnergyHelper.pushToNeighbors(level, worldPosition, energy, MAX_OUTPUT, ALL_SIDES);
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != burning) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, burning), Block.UPDATE_CLIENTS);
        }
    }

    private void emptyBucket() {
        ItemStack in = items.getStackInSlot(BUCKET_IN);
        if (!in.is(Items.LAVA_BUCKET) || tank.getSpace() < 1000 || !items.fitsInOutput(BUCKET_OUT, new ItemStack(Items.BUCKET))) {
            return;
        }
        tank.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
        items.setStackInSlot(BUCKET_IN, ItemStack.EMPTY);
        items.addToOutput(BUCKET_OUT, new ItemStack(Items.BUCKET));
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return items;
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
            case BURN -> burnTime;
            case MAX_BURN -> TICKS_PER_CYCLE;
            case GENERATION -> burnTime > 0 ? rate() : 0;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("burn", burnTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
        tank.readFromNBT(registries, tag.getCompound("tank"));
        burnTime = tag.getInt("burn");
    }
}
