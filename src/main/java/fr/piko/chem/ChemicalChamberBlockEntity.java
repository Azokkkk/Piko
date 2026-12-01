package fr.piko.chem;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.machine.AutomationItemHandler;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoTags;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Chambres chimiques : un minerai + 100 mB de gaz -> des poudres, en 10 s.
 * - Injecteur chimique : oxygene, 4 poudres, 120 FE/t.
 * - Dissolveur nebulaire : gaz nebulaire, 5 poudres, 300 FE/t.
 */
public class ChemicalChamberBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int GAS_PER_ORE = 100;
    /** Deuterium injecte dans une cellule de fusion (injecteur seulement). */
    public static final int DEUTERIUM_PER_CELL = 500;
    public static final int TICKS = 200;

    public enum Kind {
        INJECTOR(PikoFluid.OXYGEN, 4, 120), DISSOLVER(PikoFluid.NEBULA_GAS, 5, 300);

        final PikoFluid gas;
        final int multiplier;
        final int energy;

        Kind(PikoFluid gas, int multiplier, int energy) {
            this.gas = gas;
            this.multiplier = multiplier;
            this.energy = energy;
        }

        public PikoFluid gas() {
            return gas;
        }

        public int multiplier() {
            return multiplier;
        }

        public int energy() {
            return energy;
        }
    }

    /** Minerai -> poudre (la meme liste pour les deux chambres). */
    public record Ore(TagKey<Item> ores, Supplier<Item> dust) {}

    public static final List<Ore> ORES = List.of(
            new Ore(PikoTags.Items.ORES_STELLARITE, PikoItems.STELLARITE_DUST), new Ore(Tags.Items.ORES_IRON, PikoItems.IRON_DUST),
            new Ore(Tags.Items.ORES_GOLD, PikoItems.GOLD_DUST), new Ore(Tags.Items.ORES_COPPER, PikoItems.COPPER_DUST),
            new Ore(PikoTags.Items.ORES_ORICHALCUM, PikoItems.ORICHALCUM_DUST));

    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.input(INPUT, 44, 35), SlotSpec.output(OUTPUT, 116, 35)), MachineLayout.Progress.ARROW, 90, 35, true);

    private final Kind kind;
    private final MachineItemHandler items;
    private final IItemHandler automation;
    private final FluidTank gas;
    private int progress;

    public ChemicalChamberBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Kind kind) {
        super(type, pos, state, 80_000, 4_000, 0); // une operation complete du dissolveur : 60 000 FE
        this.kind = kind;
        this.items = new MachineItemHandler(2, (slot, stack) -> slot == INPUT
                && (dustFor(stack) != null || kind == Kind.INJECTOR && stack.is(PikoItems.FUSION_CELL.get())), slot -> 64, slot -> setChanged());
        this.automation = new AutomationItemHandler(items, slot -> slot == INPUT, slot -> slot == OUTPUT);
        this.gas = Tanks.tank(4_000, kind == Kind.INJECTOR ? Tanks.only(kind.gas).or(Tanks.only(PikoFluid.DEUTERIUM)) : Tanks.only(kind.gas),
                this::setChanged);
    }

    public static ChemicalChamberBlockEntity injector(BlockPos pos, BlockState state) {
        return new ChemicalChamberBlockEntity(PikoBlockEntities.CHEMICAL_INJECTOR.get(), pos, state, Kind.INJECTOR);
    }

    public static ChemicalChamberBlockEntity dissolver(BlockPos pos, BlockState state) {
        return new ChemicalChamberBlockEntity(PikoBlockEntities.NEBULA_DISSOLVER.get(), pos, state, Kind.DISSOLVER);
    }

    @Nullable
    public static Item dustFor(ItemStack stack) {
        for (Ore ore : ORES) {
            if (stack.is(ore.ores())) {
                return ore.dust().get();
            }
        }
        return null;
    }

    public Kind kind() {
        return kind;
    }

    public FluidTank gas() {
        return gas;
    }

    public IFluidHandler fluids() {
        return Tanks.ports(gas, null);
    }

    public IItemHandler automationItems() {
        return automation;
    }

    @Override
    public void serverTick() {
        ItemStack input = items.getStackInSlot(INPUT);
        PikoFluid inTank = PikoFluids.of(gas.getFluid());
        ItemStack result;
        int cost;
        if (kind == Kind.INJECTOR && input.is(PikoItems.FUSION_CELL.get())) {
            result = inTank == PikoFluid.DEUTERIUM ? new ItemStack(PikoItems.DEUTERIUM_FUSION_CELL.get()) : ItemStack.EMPTY;
            cost = DEUTERIUM_PER_CELL;
        } else {
            Item dust = inTank == kind.gas ? dustFor(input) : null;
            result = dust == null ? ItemStack.EMPTY : new ItemStack(dust, kind.multiplier);
            cost = GAS_PER_ORE;
        }
        boolean possible = !result.isEmpty() && gas.getFluidAmount() >= cost && items.fitsInOutput(OUTPUT, result);
        boolean working = possible && energy.getEnergyStored() >= kind.energy;
        if (!possible) {
            progress = 0;
        } else if (working) {
            energy.forceExtract(kind.energy);
            if (++progress >= TICKS) {
                progress = 0;
                items.getStackInSlot(INPUT).shrink(1);
                gas.drain(cost, IFluidHandler.FluidAction.EXECUTE);
                items.addToOutput(OUTPUT, result);
                setChanged();
            }
        }
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != working) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, working), Block.UPDATE_CLIENTS);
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
            case PROGRESS -> progress;
            case MAX_PROGRESS -> TICKS;
            case FLUID -> gas.getFluidAmount();
            case MAX_FLUID -> gas.getCapacity();
            case FLUID_KIND -> gas.isEmpty() ? GuiValue.kindOf(kind.gas) : GuiValue.kindOf(gas.getFluid());
            default -> 0;
        };
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("gas", gas.writeToNBT(registries, new CompoundTag()));
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        gas.readFromNBT(registries, tag.getCompound("gas"));
        progress = tag.getInt("progress");
    }
}
