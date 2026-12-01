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
 * Port thermique (coque du reacteur) : tant que le reacteur tourne, sa chaleur change l'eau (recue par tuyau ou
 * pompe) en vapeur, gardee dans une reserve. Le port la pousse vers le bloc qu'il touche hors du cube (turbine, tuyau d'un autre
 * mod) ; un tuyau a gaz Piko, qui aspire, la vide par un cote en extraction. Un reacteur ne chauffe
 * que 40 mB/t x n² de vapeur en tout (n : cote de la chambre) : plusieurs ports se partagent cette quantite, ils ne la multiplient pas.
 */
public class ThermalPortBlockEntity extends PikoBlockEntity implements ReactorLinked {
    public static final int STEAM_PER_TICK = 40;
    private final FluidTank water = Tanks.tank(4_000, Tanks.water(), this::setChanged);
    /** Plus que la vapeur d'un tick du plus grand reacteur (40 x 7² x 1,5 = 2 940 mB) : la reserve ne bride jamais le debit. */
    private final FluidTank steam = Tanks.tank(4_000, Tanks.only(PikoFluid.STEAM), this::setChanged);
    private final ReactorLink link = new ReactorLink();

    public ThermalPortBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.THERMAL_PORT.get(), pos, state);
    }

    public FluidTank water() {
        return water;
    }

    public FluidTank steam() {
        return steam;
    }

    /** Ce que voient les tuyaux : l'eau entre, la vapeur sort. */
    public IFluidHandler fluids() {
        return Tanks.ports(water, steam);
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
        // la demande compte meme reserve pleine : le reacteur tourne pour la vapeur (voir claimSteam)
        int wanted = Math.min(water.getFluidAmount(), steam.getSpace());
        if (wanted > 0) {
            int made = controller.claimSteam(wanted);
            if (made > 0) {
                steam.fill(PikoFluids.get(PikoFluid.STEAM).stack(made), IFluidHandler.FluidAction.EXECUTE);
                water.drain(made, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        if (steam.isEmpty()) {
            return;
        }
        for (Direction direction : Direction.values()) {
            BlockPos target = worldPosition.relative(direction);
            if (controller.contains(target)) {
                continue;
            }
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, target, direction.getOpposite());
            int filled = handler == null ? 0 : handler.fill(steam.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                steam.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.put("steam", steam.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        steam.readFromNBT(registries, tag.getCompound("steam"));
    }
}
