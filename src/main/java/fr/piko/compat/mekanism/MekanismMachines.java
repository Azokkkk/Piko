package fr.piko.compat.mekanism;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import fr.piko.api.autocraft.ChemicalPort;
import javax.annotation.Nullable;
import mekanism.api.Action;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IMekanismChemicalHandler;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.fluid.IMekanismFluidHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.inventory.IMekanismInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Une machine de Mekanism vue par toutes ses faces, pour le fournisseur de motifs. Mekanism n'ouvre chaque case que par certaines faces (ses
 * reglages de faces) : par defaut l'entree par l'avant, le haut, le bas et les cotes, la sortie par la droite, l'entree secondaire par le
 * dessous, et une face d'entree ne laisse rien sortir. Le fournisseur ne touche qu'une face ; cette vue fait passer chaque case par une face
 * qui l'ouvre, celle qu'il touche d'abord, puis les autres dans l'ordre de {@link Direction}. Elle passe par les poignees de Mekanism de ces
 * faces : les reglages du joueur restent la loi (une face fermee le reste, une sortie ne recoit rien, une entree ne se vide pas). Chaque case
 * et chaque reservoir n'y sont qu'une fois, meme si plusieurs faces les montrent : la simulation du fournisseur ne les compte pas deux fois.
 * Seul {@link MekanismCompat} l'appelle, derriere {@link MekanismCompat#isLoaded()}.
 */
final class MekanismMachines {
    // une face par laquelle passer pour une case : la poignee de Mekanism de cette face et le numero de la case dans cette poignee
    private record Route(IItemHandler handler, int index) {}

    private MekanismMachines() {}

    /** Les objets de la machine de Mekanism en {@code pos} par toutes ses faces, ou {@code null} : pas une machine de Mekanism, ou aucune case ouverte. */
    @Nullable
    static IItemHandler items(Level level, BlockPos pos, Direction touched) {
        if (!(level.getBlockEntity(pos) instanceof IMekanismInventory inventory) || !inventory.hasInventory()) {
            return null;
        }
        List<IInventorySlot> slots = inventory.getInventorySlots(null);
        Map<IInventorySlot, Integer> numbers = new IdentityHashMap<>();
        List<List<Route>> routes = new ArrayList<>(slots.size());
        for (int slot = 0; slot < slots.size(); slot++) {
            numbers.put(slots.get(slot), slot);
            routes.add(new ArrayList<>(2));
        }
        boolean open = false;
        for (Direction face : faces(touched)) {
            List<IInventorySlot> shown = inventory.getInventorySlots(face);
            IItemHandler handler = shown.isEmpty() ? null : level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
            // la poignee de la face numerote ses cases comme la liste de Mekanism ; une poignee qui ne le ferait pas n'est pas suivie
            if (handler == null || handler.getSlots() != shown.size()) {
                continue;
            }
            for (int index = 0; index < shown.size(); index++) {
                Integer slot = numbers.get(shown.get(index));
                if (slot != null) {
                    routes.get(slot).add(new Route(handler, index));
                    open = true;
                }
            }
        }
        return open ? new Items(slots, routes) : null;
    }

    /** Les liquides de la machine de Mekanism en {@code pos} par toutes ses faces, ou {@code null} : pas une machine de Mekanism, ou aucun reservoir ouvert. */
    @Nullable
    static IFluidHandler fluids(Level level, BlockPos pos, Direction touched) {
        if (!(level.getBlockEntity(pos) instanceof IMekanismFluidHandler machine) || !machine.canHandleFluid()) {
            return null;
        }
        List<IFluidHandler> handlers = new ArrayList<>(2);
        for (Direction face : faces(touched)) {
            IFluidHandler handler = machine.getFluidTanks(face).isEmpty() ? null : level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
            if (handler != null) {
                handlers.add(handler);
            }
        }
        return handlers.isEmpty() ? null : new Fluids(machine.getFluidTanks(null), handlers);
    }

    /**
     * Les produits chimiques du bloc en {@code pos}, ou {@code null} s'il n'en a pas. Une machine de Mekanism est vue par toutes ses faces qui
     * montrent un reservoir chimique, celle que touche le fournisseur d'abord ; un autre bloc qui offre la poignee chimique de Mekanism, par la
     * seule face touchee.
     */
    @Nullable
    static ChemicalPort chemicals(Level level, BlockPos pos, Direction touched) {
        List<IChemicalHandler> handlers = new ArrayList<>(2);
        if (level.getBlockEntity(pos) instanceof IMekanismChemicalHandler machine) {
            if (!machine.canHandleChemicals()) {
                return null;
            }
            for (Direction face : faces(touched)) {
                IChemicalHandler handler = machine.getChemicalTanks(face).isEmpty() ? null : level.getCapability(MekanismChemicals.BLOCK, pos, face);
                if (handler != null) {
                    handlers.add(handler);
                }
            }
        } else {
            IChemicalHandler handler = level.getCapability(MekanismChemicals.BLOCK, pos, touched);
            if (handler != null) {
                handlers.add(handler);
            }
        }
        return handlers.isEmpty() ? null : new Chemicals(handlers);
    }

    // les faces dans l'ordre ou on les essaie : celle que touche le fournisseur, puis les autres dans l'ordre de Direction
    private static List<Direction> faces(Direction touched) {
        List<Direction> out = new ArrayList<>(6);
        out.add(touched);
        for (Direction face : Direction.values()) {
            if (face != touched) {
                out.add(face);
            }
        }
        return out;
    }

    /**
     * Toutes les cases de la machine, chacune une fois, dans l'ordre de Mekanism. Une case entre et sort par la premiere de ses faces qui
     * accepte en simulation, et l'envoi reel passe par cette meme face : ce que la simulation promet est ce qui se fait. Une case qu'aucune
     * face n'ouvre se voit, mais ne prend ni ne rend rien.
     */
    private record Items(List<IInventorySlot> slots, List<List<Route>> routes) implements IItemHandler {
        @Override
        public int getSlots() {
            return slots.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slots.get(slot).getStack();
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return stack;
            }
            for (Route route : routes.get(slot)) {
                ItemStack rest = route.handler().insertItem(route.index(), stack, true);
                if (rest.getCount() < stack.getCount()) {
                    return simulate ? rest : route.handler().insertItem(route.index(), stack, false);
                }
            }
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            for (Route route : routes.get(slot)) {
                ItemStack out = route.handler().extractItem(route.index(), amount, true);
                if (!out.isEmpty()) {
                    return simulate ? out : route.handler().extractItem(route.index(), amount, false);
                }
            }
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slots.get(slot).getLimit(ItemStack.EMPTY);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slots.get(slot).isItemValid(stack);
        }
    }

    /**
     * Tous les reservoirs de la machine, chacun une fois, dans l'ordre de Mekanism. Un liquide entre par la face qui en prend le plus en
     * simulation (la premiere en cas d'egalite) et sort par la premiere face qui en rend : l'envoi reel passe par la face que la simulation
     * a choisie.
     */
    private record Fluids(List<IExtendedFluidTank> tanks, List<IFluidHandler> handlers) implements IFluidHandler {
        @Override
        public int getTanks() {
            return tanks.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tanks.get(tank).getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tanks.get(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tanks.get(tank).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            IFluidHandler best = null;
            int most = 0;
            for (IFluidHandler handler : handlers) {
                int filled = handler.fill(resource, FluidAction.SIMULATE);
                if (filled > most) {
                    best = handler;
                    most = filled;
                }
            }
            return best == null ? 0 : action.simulate() ? most : best.fill(resource, FluidAction.EXECUTE);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            for (IFluidHandler handler : handlers) {
                FluidStack out = handler.drain(resource, FluidAction.SIMULATE);
                if (!out.isEmpty()) {
                    return action.simulate() ? out : handler.drain(resource, FluidAction.EXECUTE);
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) {
                return FluidStack.EMPTY;
            }
            for (IFluidHandler handler : handlers) {
                FluidStack out = handler.drain(maxDrain, FluidAction.SIMULATE);
                if (!out.isEmpty()) {
                    return action.simulate() ? out : handler.drain(maxDrain, FluidAction.EXECUTE);
                }
            }
            return FluidStack.EMPTY;
        }
    }

    /**
     * Les produits chimiques d'une machine par ses faces, comme {@link Fluids} : un produit entre par la face qui en prend le plus en simulation
     * (la premiere en cas d'egalite) et sort par la premiere face qui en rend ; l'envoi reel passe par la face que la simulation a choisie. Les
     * faces montrent les memes reservoirs : on ne fait jamais la somme de leurs reponses.
     */
    private record Chemicals(List<IChemicalHandler> handlers) implements ChemicalPort {
        @Override
        public long insert(ResourceLocation id, long amount, boolean simulate) {
            Holder<Chemical> chemical = amount <= 0 ? null : MekanismChemicals.chemical(id).orElse(null);
            if (chemical == null) {
                return 0;
            }
            ChemicalStack offered = new ChemicalStack(chemical, amount);
            IChemicalHandler best = null;
            long most = 0;
            for (IChemicalHandler handler : handlers) {
                long taken = amount - handler.insertChemical(offered, Action.SIMULATE).getAmount();
                if (taken > most) {
                    best = handler;
                    most = taken;
                }
            }
            if (best == null || simulate) {
                return most;
            }
            return amount - best.insertChemical(offered, Action.EXECUTE).getAmount();
        }

        @Override
        public long extract(ResourceLocation id, long amount, boolean simulate) {
            Holder<Chemical> chemical = amount <= 0 ? null : MekanismChemicals.chemical(id).orElse(null);
            if (chemical == null) {
                return 0;
            }
            ChemicalStack wanted = new ChemicalStack(chemical, amount);
            for (IChemicalHandler handler : handlers) {
                ChemicalStack out = handler.extractChemical(wanted, Action.SIMULATE);
                if (!out.isEmpty() && id.equals(MekanismChemicals.id(out))) {
                    if (simulate) {
                        return out.getAmount();
                    }
                    ChemicalStack moved = handler.extractChemical(wanted, Action.EXECUTE);
                    return id.equals(MekanismChemicals.id(moved)) ? moved.getAmount() : 0;
                }
            }
            return 0;
        }

        @Override
        public boolean holds(ResourceLocation id) {
            for (IChemicalHandler handler : handlers) {
                for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
                    if (id.equals(MekanismChemicals.id(handler.getChemicalInTank(tank)))) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
