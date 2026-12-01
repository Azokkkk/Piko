package fr.piko.reactor;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.chem.Tanks;
import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Port a plasma : tant que le reacteur tourne, 5 mB/t de plasma stellaire, au prix de 200 FE/t du
 * reacteur, dans une petite reserve. Le port la pousse vers le bloc qu'il touche hors du cube (drain de forge, reservoir, tuyau d'un
 * autre mod) ; un tuyau Piko, qui aspire, la vide par un cote en extraction.
 */
public class PlasmaPortBlockEntity extends PikoBlockEntity implements ReactorLinked {
    public static final int PLASMA_PER_TICK = 5;
    public static final int ENERGY_PER_TICK = 200;
    /** Reserve du port : 20 ticks de plasma, peu a perdre si on le casse. */
    public static final int BUFFER = 100;
    private final FluidTank plasma = Tanks.tank(BUFFER, Tanks.only(PikoFluid.STELLAR_PLASMA), this::setChanged);
    private final ReactorLink link = new ReactorLink();

    public PlasmaPortBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.PLASMA_PORT.get(), pos, state);
    }

    /** Ce que voient les tuyaux : on ne remplit rien, on vide la reserve. Sans cette capacite, aucun tuyau ne se raccorde au port. */
    public IFluidHandler fluids() {
        return Tanks.ports(null, plasma);
    }

    @Override
    public void linkReactor(BlockPos controller) {
        link.link(controller);
    }

    @Override
    public void serverTick() {
        ReactorControllerBlockEntity controller = link.find(level, worldPosition);
        if (controller == null) {
            return;
        }
        if (plasma.getSpace() >= PLASMA_PER_TICK) {
            // la demande allume une cellule meme reserve pleine ; l'energie prise ici l'use comme celle de n'importe quel consommateur
            controller.demand();
            if (controller.cellLoaded() && controller.getEnergy().getEnergyStored() >= ENERGY_PER_TICK) {
                plasma.fill(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(PLASMA_PER_TICK), IFluidHandler.FluidAction.EXECUTE);
                controller.getEnergy().forceExtract(ENERGY_PER_TICK);
            }
        }
        if (plasma.isEmpty()) {
            return;
        }
        for (Direction direction : Direction.values()) {
            BlockPos target = worldPosition.relative(direction);
            if (controller.contains(target)) {
                continue;
            }
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, target, direction.getOpposite());
            int filled = handler == null ? 0 : handler.fill(plasma.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                plasma.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("plasma", plasma.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        plasma.readFromNBT(registries, tag.getCompound("plasma"));
    }
}
