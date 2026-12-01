package fr.piko.chem;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.fluid.PikoFluid;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Generateur a gaz : brule un gaz pour produire du FE et le pousse dans les blocs voisins.
 * - Generateur a hydrogene : 5 mB/t -> 75 FE/t (15 FE par mB ; l'electrolyse en coute 20 : pas d'energie infinie).
 * - Turbine a vapeur : 40 mB/t de vapeur -> 400 FE/t.
 */
public class GasGeneratorBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public enum Kind {
        HYDROGEN(PikoFluid.HYDROGEN, 5, 75), TURBINE(PikoFluid.STEAM, 40, 400);

        final PikoFluid fuel;
        final int perTick;
        final int output;

        Kind(PikoFluid fuel, int perTick, int output) {
            this.fuel = fuel;
            this.perTick = perTick;
            this.output = output;
        }

        public PikoFluid fuel() {
            return fuel;
        }

        public int perTick() {
            return perTick;
        }

        public int output() {
            return output;
        }
    }

    private static final MachineLayout LAYOUT = new MachineLayout(List.of(), MachineLayout.Progress.FLAME, 100, 36, true);
    private static final List<Direction> ALL_SIDES = List.of(Direction.values());

    private final Kind kind;
    private final FluidTank tank;
    private final MachineItemHandler none = new MachineItemHandler(0, (s, i) -> false, s -> 0, s -> {});
    private boolean burning;

    public GasGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Kind kind) {
        super(type, pos, state, 80_000, 0, 4_000);
        this.kind = kind;
        this.tank = Tanks.tank(8_000, Tanks.only(kind.fuel), this::setChanged);
    }

    public static GasGeneratorBlockEntity hydrogen(BlockPos pos, BlockState state) {
        return new GasGeneratorBlockEntity(PikoBlockEntities.HYDROGEN_GENERATOR.get(), pos, state, Kind.HYDROGEN);
    }

    public static GasGeneratorBlockEntity turbine(BlockPos pos, BlockState state) {
        return new GasGeneratorBlockEntity(PikoBlockEntities.STEAM_TURBINE.get(), pos, state, Kind.TURBINE);
    }

    public Kind kind() {
        return kind;
    }

    public FluidTank tank() {
        return tank;
    }

    public IFluidHandler fluids() {
        return Tanks.ports(tank, null);
    }

    @Override
    public void serverTick() {
        burning = tank.getFluidAmount() >= kind.perTick && energy.getSpace() >= kind.output;
        if (burning) {
            tank.drain(kind.perTick, IFluidHandler.FluidAction.EXECUTE);
            energy.forceInsert(kind.output);
            setChanged();
        }
        EnergyHelper.pushToNeighbors(level, worldPosition, energy, 4_000, ALL_SIDES);
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != burning) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, burning), Block.UPDATE_CLIENTS);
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
            case FLUID_KIND -> GuiValue.kindOf(kind.fuel);
            case BURN -> burning ? 1 : 0;
            case MAX_BURN -> 1;
            case GENERATION -> burning ? kind.output : 0;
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
