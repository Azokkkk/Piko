package fr.piko.machine;

import fr.piko.api.machine.UpgradeMath;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Distillateur : 40 FE/t, eau + un objet -> ether ou refrigerant.
 * De l'exterieur, on ne remplit que le reservoir d'eau et on ne vide que celui de sortie. Cartes (cases ajoutees apres l'entree) :
 * vitesse, efficacite et capacite, avec les effets des machines de traitement.
 */
public class DistillerBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int INPUT = 0, SPEED_SLOT = 1, EFFICIENCY_SLOT = 2, CAPACITY_SLOT = 3;
    public static final int TICKS = 100;
    public static final int ENERGY_PER_TICK = 40;
    public static final int TANK = 4_000;
    public static final int CAPACITY = 20_000, MAX_RECEIVE = 1_000;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.input(INPUT, 44, 35), UpgradeSlots.spec(SPEED_SLOT, PikoUpgradeTypes.SPEED),
                    UpgradeSlots.spec(EFFICIENCY_SLOT, PikoUpgradeTypes.EFFICIENCY), UpgradeSlots.spec(CAPACITY_SLOT, PikoUpgradeTypes.CAPACITY)),
            MachineLayout.Progress.ARROW, 93, 35, true, true, true);

    private final MachineItemHandler items = new MachineItemHandler(4, this::isItemValid, DistillerBlockEntity::slotLimit,
            slot -> setChanged());
    // les cartes ne sont pas une entree pour les tuyaux
    private final IItemHandler automation = new AutomationItemHandler(items, slot -> slot == INPUT, slot -> false);
    private final FluidTank water = new FluidTank(TANK, stack -> stack.is(FluidTags.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank output = new FluidTank(TANK) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler fluids = new Tanks();
    private int progress;

    public DistillerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.DISTILLER.get(), pos, state, CAPACITY, MAX_RECEIVE, 0);
    }

    private boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
        return switch (slot) {
            // les recettes piko:distilling du niveau (sans niveau, au chargement, rien n'entre par la case)
            case INPUT -> level != null && DistillerRecipes.find(level, stack).isPresent();
            case SPEED_SLOT -> UpgradeSlots.accepts(PikoUpgradeTypes.SPEED, stack);
            case EFFICIENCY_SLOT -> UpgradeSlots.accepts(PikoUpgradeTypes.EFFICIENCY, stack);
            case CAPACITY_SLOT -> UpgradeSlots.accepts(PikoUpgradeTypes.CAPACITY, stack);
            default -> false;
        };
    }

    private static int slotLimit(int slot) {
        return switch (slot) {
            case SPEED_SLOT -> UpgradeSlots.limit(PikoUpgradeTypes.SPEED);
            case EFFICIENCY_SLOT -> UpgradeSlots.limit(PikoUpgradeTypes.EFFICIENCY);
            case CAPACITY_SLOT -> UpgradeSlots.limit(PikoUpgradeTypes.CAPACITY);
            default -> 64;
        };
    }

    /** La duree d'une distillation, raccourcie par les cartes de vitesse. */
    public int ticks() {
        return UpgradeMath.ticks(TICKS, items.getStackInSlot(SPEED_SLOT).getCount());
    }

    /** L'energie par tick : plus avec la vitesse, moins avec l'efficacite. */
    public int energyPerTick() {
        return UpgradeMath.energyPerTick(ENERGY_PER_TICK, items.getStackInSlot(SPEED_SLOT).getCount(),
                items.getStackInSlot(EFFICIENCY_SLOT).getCount());
    }

    private void applyCapacity() {
        UpgradeSlots.applyCapacity(energy, CAPACITY, MAX_RECEIVE, items.getStackInSlot(CAPACITY_SLOT).getCount());
    }

    public IFluidHandler fluids() {
        return fluids;
    }

    public IItemHandler automationItems() {
        return automation;
    }

    public FluidTank water() {
        return water;
    }

    public FluidTank output() {
        return output;
    }

    @Override
    public void serverTick() {
        applyCapacity();
        var recipe = DistillerRecipes.find(level, items.getStackInSlot(INPUT)).orElse(null);
        boolean possible = recipe != null && water.getFluidAmount() >= recipe.water()
                && output.fill(recipe.result().copy(), IFluidHandler.FluidAction.SIMULATE) == recipe.result().getAmount();
        int perTick = energyPerTick();
        boolean working = possible && energy.getEnergyStored() >= perTick;
        if (!possible) {
            progress = 0;
        } else if (working) {
            energy.forceExtract(perTick);
            if (++progress >= ticks()) {
                progress = 0;
                water.drain(recipe.water(), IFluidHandler.FluidAction.EXECUTE);
                items.getStackInSlot(INPUT).shrink(1);
                output.fill(recipe.result().copy(), IFluidHandler.FluidAction.EXECUTE);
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
            case MAX_PROGRESS -> ticks();
            case FLUID -> water.getFluidAmount();
            case MAX_FLUID, MAX_FLUID2 -> TANK;
            case FLUID_KIND -> GuiValue.kindOf(net.minecraft.world.level.material.Fluids.WATER);
            case FLUID2 -> output.getFluidAmount();
            case FLUID2_KIND -> GuiValue.kindOf(output.getFluid());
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
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.put("output", output.writeToNBT(registries, new CompoundTag()));
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        // la reserve sauvee peut depasser la contenance de base (cartes de capacite) : on l'agrandit, puis on relit l'energie
        applyCapacity();
        if (tag.contains("energy", net.minecraft.nbt.Tag.TAG_INT)) {
            energy.deserializeNBT(registries, (net.minecraft.nbt.IntTag) tag.get("energy"));
        }
        water.readFromNBT(registries, tag.getCompound("water"));
        output.readFromNBT(registries, tag.getCompound("output"));
        progress = tag.getInt("progress");
    }

    /** Reservoir 0 : eau (entree seulement) ; reservoir 1 : sortie (vidange seulement). */
    private class Tanks implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? water.getFluid() : output.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return TANK;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && water.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return water.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return output.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return output.drain(maxDrain, action);
        }
    }
}
