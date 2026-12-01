package fr.piko.generator;

import fr.piko.api.energy.SolarTier;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.api.energy.EnergyCable;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Produit de jour, a ciel ouvert (moitie sous la pluie). Pousse l'energie sur les cotes et en dessous. Le dessus est la face au soleil : il
 * n'expose pas d'energie, et un cable pose dessus ne s'y relie pas (il flottait a 8,5 pixels de la plaque, sans rien recevoir).
 */
public class SolarPanelBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    private static final List<Direction> OUTPUTS = List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);

    private final SolarTier tier;
    private int generation;
    /** Faux jusqu'au premier passage : un cable d'un monde d'avant pose dessus garde son bras vers le panneau, ce passage le lui fait lacher. */
    private boolean topChecked;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, ((SolarPanelBlock) state.getBlock()).tier());
    }

    private SolarPanelBlockEntity(BlockPos pos, BlockState state, SolarTier tier) {
        super(PikoBlockEntities.SOLAR_PANEL.get(), pos, state, tier.capacity(), 0, tier.capacity());
        this.tier = tier;
    }

    /** Le dessus n'expose rien : les cables de Piko n'y tendent pas leur bras. */
    @Nullable
    @Override
    public IEnergyStorage getEnergyCapability(@Nullable Direction side) {
        return side == Direction.UP ? null : super.getEnergyCapability(side);
    }

    @Override
    public void serverTick() {
        if (!topChecked) {
            topChecked = true;
            releaseCableAbove();
        }
        if (level.getGameTime() % 20 == 0) {
            generation = computeGeneration();
        }
        if (generation > 0) {
            energy.forceInsert(generation);
        }
        EnergyHelper.pushToNeighbors(level, worldPosition, energy, tier.capacity(), OUTPUTS);
    }

    /** Le cable d'energie pose sur le panneau revoit son bras vers lui (un monde d'avant l'a garde) : il le lache. */
    private void releaseCableAbove() {
        BlockPos above = worldPosition.above();
        BlockState cable = level.getBlockState(above);
        if (cable.getBlock() instanceof EnergyCable) {
            BlockState updated = cable.updateShape(Direction.DOWN, getBlockState(), level, above, worldPosition);
            if (updated != cable) {
                level.setBlock(above, updated, Block.UPDATE_ALL);
            }
        }
    }

    private int computeGeneration() {
        BlockPos above = worldPosition.above();
        return generation(tier, level.isDay() && level.canSeeSky(above), level.isRainingAt(above));
    }

    /** La production d'un panneau de palier {@code tier} : rien sans soleil, la moitie sous la pluie. */
    public static int generation(SolarTier tier, boolean sunny, boolean raining) {
        if (!sunny) {
            return 0;
        }
        return raining ? tier.rate() / 2 : tier.rate();
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return NO_ITEMS;
    }

    @Override
    public MachineLayout guiLayout() {
        return MachineLayout.energyOnly();
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case GENERATION -> generation;
            default -> 0;
        };
    }
}
