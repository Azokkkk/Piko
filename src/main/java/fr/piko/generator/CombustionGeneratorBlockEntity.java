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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Premiere centrale : brule n'importe quel combustible du four, sauf la lave, et produit des FE. */
public class CombustionGeneratorBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int CAPACITY = 40_000;
    public static final int MAX_OUTPUT = 2_000;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.fuel(0, 80, 44)), MachineLayout.Progress.FLAME, 81, 25, false);
    private static final List<Direction> ALL_SIDES = List.of(Direction.values());

    private final MachineItemHandler items;
    private final IItemHandler automation;
    private int burnTime;
    private int burnTotal;

    public CombustionGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.COMBUSTION_GENERATOR.get(), pos, state, CAPACITY, 0, MAX_OUTPUT);
        this.items = new MachineItemHandler(1, (slot, stack) -> fuelTicks(stack) > 0, slot -> 64, slot -> setChanged());
        this.automation = new AutomationItemHandler(items, slot -> true, slot -> !items.isItemValid(slot, items.getStackInSlot(slot)));
    }

    public IItemHandler automationItems() {
        return automation;
    }

    public int rate() {
        return PikoConfig.COMBUSTION_FE_PER_TICK.get();
    }

    /**
     * Duree de combustion d'un objet. La lave va au generateur geothermique : ici, un seau (20 000 ticks) donnait
     * 800 000 FE, cinq fois ce qu'en tire le geothermique.
     */
    private static int fuelTicks(ItemStack stack) {
        boolean lava = FluidUtil.getFluidContained(stack).map(fluid -> fluid.is(FluidTags.LAVA)).orElse(false);
        return lava ? 0 : stack.getBurnTime(RecipeType.SMELTING);
    }

    @Override
    public void serverTick() {
        if (burnTime <= 0 && energy.getSpace() > 0) {
            ItemStack fuel = items.getStackInSlot(0);
            int time = fuelTicks(fuel);
            if (time > 0) {
                ItemStack remainder = fuel.getCraftingRemainingItem();
                items.extractItem(0, 1, false);
                if (!remainder.isEmpty() && items.getStackInSlot(0).isEmpty()) {
                    items.setStackInSlot(0, remainder);
                }
                burnTime = burnTotal = time;
            }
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

    @Override
    public void dropContents(Level level, BlockPos pos) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(0));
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
            case BURN -> burnTime;
            case MAX_BURN -> burnTotal;
            case GENERATION -> burnTime > 0 ? rate() : 0;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("burn", burnTime);
        tag.putInt("burnTotal", burnTotal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
        burnTime = tag.getInt("burn");
        burnTotal = tag.getInt("burnTotal");
    }
}
