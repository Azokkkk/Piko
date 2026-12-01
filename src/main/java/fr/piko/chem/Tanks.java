package fr.piko.chem;

import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoFluids;
import java.util.function.Predicate;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Petits outils communs aux machines de la chimie stellaire : reservoirs filtres et poignees d'entree/sortie. */
public final class Tanks {
    private Tanks() {}

    public static Predicate<FluidStack> water() {
        return stack -> stack.is(FluidTags.WATER);
    }

    public static Predicate<FluidStack> only(PikoFluid fluid) {
        return stack -> PikoFluids.of(stack) == fluid;
    }

    /** Reservoir qui previent son entite a chaque changement. */
    public static FluidTank tank(int capacity, Predicate<FluidStack> valid, Runnable changed) {
        return new FluidTank(capacity, valid) {
            @Override
            protected void onContentsChanged() {
                changed.run();
            }
        };
    }

    /** Ce que voient les tuyaux : on remplit {@code input} (peut etre null), on vide {@code output} (peut etre null). */
    public static IFluidHandler ports(FluidTank input, FluidTank output) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return 2;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                FluidTank t = tank == 0 ? input : output;
                return t == null ? FluidStack.EMPTY : t.getFluid();
            }

            @Override
            public int getTankCapacity(int tank) {
                FluidTank t = tank == 0 ? input : output;
                return t == null ? 0 : t.getCapacity();
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return tank == 0 && input != null && input.isFluidValid(stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return input == null ? 0 : input.fill(resource, action);
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return output == null ? FluidStack.EMPTY : output.drain(resource, action);
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return output == null ? FluidStack.EMPTY : output.drain(maxDrain, action);
            }
        };
    }
}
