package fr.piko.storage;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Le reseau de stockage vu comme un reservoir : pour remplir ou vider un seau ou une bonbonne au terminal
 * (FluidUtil), et pour l'importeur et l'exportateur. {@code wanted} : le liquide a sortir quand on vide sans preciser.
 */
public record NetworkFluidHandler(StorageNetwork network, FluidStack wanted) implements IFluidHandler {
    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return wanted.isEmpty() ? FluidStack.EMPTY : wanted.copyWithAmount(Math.max(1, network.fluidAmount(wanted)));
    }

    @Override
    public int getTankCapacity(int tank) {
        return (int) Math.min(Integer.MAX_VALUE, network.fluidCapacity());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return resource.isEmpty() ? 0 : network.insertFluid(resource, action.simulate());
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return resource.isEmpty() ? FluidStack.EMPTY : network.extractFluid(resource, resource.getAmount(), action.simulate());
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return wanted.isEmpty() ? FluidStack.EMPTY : network.extractFluid(wanted, maxDrain, action.simulate());
    }
}
