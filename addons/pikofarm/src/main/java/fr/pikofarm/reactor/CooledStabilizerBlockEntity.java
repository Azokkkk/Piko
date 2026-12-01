package fr.pikofarm.reactor;

import fr.pikofarm.registry.FarmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Le reservoir du stabilisateur refroidi : 4 000 mB de {@code piko:coolant} seulement (lu au registre, l'addon ne touche pas aux
 * classes de Piko). Le tick du reacteur le vide de 10 mB par seconde pendant qu'une cellule de Pikoium brule.
 */
public class CooledStabilizerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4000;
    /** Ce qu'il boit par seconde de combustion d'une cellule de Pikoium. */
    public static final int DRAIN_PER_SECOND = 10;
    public static final ResourceLocation COOLANT = ResourceLocation.fromNamespaceAndPath("piko", "coolant");

    private final FluidTank tank = new FluidTank(CAPACITY, stack -> isCoolant(stack.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    // la seconde deja payee : deux ticks de reacteur dans la meme seconde ne vident pas deux fois
    private long drainedAt = Long.MIN_VALUE;

    public CooledStabilizerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.COOLED_REACTOR_STABILIZER.get(), pos, state);
    }

    /** Le liquide de refroidissement de Piko, et rien d'autre (pas d'eau) ; sans Piko, aucun liquide. */
    static boolean isCoolant(Fluid fluid) {
        Fluid coolant = BuiltInRegistries.FLUID.get(COOLANT);
        return coolant != Fluids.EMPTY && fluid.isSame(coolant);
    }

    public FluidTank tank() {
        return tank;
    }

    /** Vrai s'il reste du liquide : il compte alors pour +8. */
    public boolean cooled() {
        return tank.getFluidAmount() > 0;
    }

    /** La seconde {@code now} de combustion : 10 mB, une seule fois par seconde. */
    void drain(long now) {
        if (now != drainedAt) {
            drainedAt = now;
            tank.drain(DRAIN_PER_SECOND, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tank.writeToNBT(registries, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag);
    }
}
