package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterItem;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Importeur : aspire le contenu du bloc vise vers le reseau (16 objets toutes les 10 ticks), et l'XP d'un four qu'il vide. Des Ameliorations
 * de vitesse dans sa seconde case (8 au plus) multiplient ce qu'un passage aspire, comme dans les machines : jusqu'a 160 objets ou 10 000 mB
 * avec 8 (suggestion n° 13). Il reprend dans une meme case tant qu'elle donne : un tiroir, qui ne rend qu'une pile par prise, suit aussi.
 * <p>
 * Un filtre Piko dans sa case choisit ce qu'il aspire : objets, liquides et produits chimiques passent par le meme filtre (liste blanche : ce
 * qu'il nomme ; liste noire : tout sauf cela). Sans filtre, il aspire tout, comme un importeur d'avant le filtre (qui n'a rien sauvegarde).
 * Un filtre vide (aucune case reglee) fait de meme : dans l'importeur, il laisse tout passer au lieu de tout bloquer comme une liste blanche
 * vide dans un tuyau (decision du 23 novembre 2026).
 */
public class ImporterBlockEntity extends PikoBlockEntity implements MachineGuiHost {
    public static final int INTERVAL = 10;
    public static final int BATCH = 16;
    /** Liquides et gaz aspires a chaque passage (vers les disques de liquides). */
    public static final int FLUID_BATCH = 1_000;
    public static final int FILTER_SLOT = 0;
    /** La case des Ameliorations de vitesse (8 au plus). */
    public static final int SPEED_SLOT = 1;
    /** Prises au plus sur une meme case par passage : un tiroir ne rend qu'une pile par prise, un inventaire fautif ne bloque pas le tick. */
    public static final int MAX_PULLS_PER_SLOT = 16;
    private static final MachineLayout LAYOUT = new MachineLayout(List.of(SlotSpec.input(FILTER_SLOT, 80, 35),
            SlotSpec.upgrade(SPEED_SLOT, TransferSpeed.SLOT_X, TransferSpeed.SLOT_Y)),
            MachineLayout.Progress.NONE, 0, 0, false, false);

    // la case du filtre (un objet filtre Piko, un seul) et celle des cartes de vitesse ; un importeur d'avant les cartes n'a que le filtre
    private final MachineItemHandler items = new MachineItemHandler(2,
            (slot, stack) -> slot == FILTER_SLOT ? stack.getItem() instanceof PikoFilterItem : TransferSpeed.accepts(stack),
            slot -> slot == SPEED_SLOT ? TransferSpeed.MAX_CARDS : 1, slot -> setChanged());

    public ImporterBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.IMPORTER.get(), pos, state);
    }

    /** La case du filtre ({@value #FILTER_SLOT}). */
    public MachineItemHandler filterSlot() {
        return items;
    }

    /** Les cartes de vitesse posees (0 a 8). */
    public int speedCards() {
        return TransferSpeed.cards(items.getStackInSlot(SPEED_SLOT));
    }

    /** Le filtre pose, ou {@code null} : sans filtre, ou avec un filtre vide (aucune case reglee), tout passe. */
    @Nullable
    public PikoFilter filter() {
        PikoFilter filter = PikoFilterItem.filterOf(items.getStackInSlot(FILTER_SLOT));
        return filter == null || filter.isEmpty() ? null : filter;
    }

    @Override
    public void serverTick() {
        if (level.getGameTime() % INTERVAL != 0) {
            return;
        }
        StorageNetwork network = StorageNetworkManager.find(level, worldPosition);
        Direction facing = getBlockState().getValue(TransferBlock.FACING);
        if (network == null || !network.isActive()) {
            return;
        }
        PikoFilter filter = filter();
        int cards = speedCards();
        int fluidBudget = TransferSpeed.amount(FLUID_BATCH, cards);
        importFluid(network, facing, filter, fluidBudget);
        // une cuve ou une machine de Mekanism : ses produits chimiques vont aux disques chimiques (rien sans Mekanism)
        fr.piko.compat.mekanism.MekanismCompat.importChemicals(level, worldPosition.relative(facing), facing.getOpposite(), network,
                chemical -> filter == null || filter.allowsChemical(chemical), fluidBudget);
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(facing), facing.getOpposite());
        if (source == null) {
            return;
        }
        int budget = TransferSpeed.amount(BATCH, cards);
        boolean pulled = false;
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            // une case rend au plus une pile par prise : on y revient tant qu'elle donne, au plus MAX_PULLS_PER_SLOT fois
            for (int pull = 0; pull < MAX_PULLS_PER_SLOT && budget > 0; pull++) {
                ItemStack available = source.extractItem(slot, budget, true);
                if (available.isEmpty() || filter != null && !filter.allows(available)) {
                    break;
                }
                int fits = available.getCount() - network.insert(available, true).getCount();
                if (fits <= 0) {
                    break;
                }
                ItemStack moved = source.extractItem(slot, fits, false);
                if (moved.isEmpty()) {
                    // promis a la simulation, rien pour de vrai : on passe a la case suivante
                    break;
                }
                ItemStack rest = network.insert(moved, false);
                budget -= moved.getCount();
                pulled = true;
                if (!rest.isEmpty()) {
                    rest = source.insertItem(slot, rest, false);
                    if (!rest.isEmpty()) {
                        net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), rest);
                    }
                    break;
                }
            }
        }
        if (pulled) {
            // un four vide de sa sortie : l'XP de ses cuissons suit, si les disques d'experience la prennent toute
            FurnaceExperience.collect(level, worldPosition.relative(facing), network);
        }
    }

    /**
     * Reservoir, bonbonne ou machine : son liquide (ou gaz) part dans les disques de liquides du reseau. Avec un filtre, on lit d'abord ses
     * reservoirs et on ne vide que le premier liquide que le filtre laisse passer ; sans filtre, on vide ce qui vient, comme avant.
     */
    private void importFluid(StorageNetwork network, Direction facing, @Nullable PikoFilter filter, int budget) {
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(facing), facing.getOpposite());
        if (tank == null) {
            return;
        }
        if (filter == null) {
            drain(network, tank, tank.drain(budget, IFluidHandler.FluidAction.SIMULATE));
            return;
        }
        for (int i = 0; i < tank.getTanks(); i++) {
            FluidStack inside = tank.getFluidInTank(i);
            if (!inside.isEmpty() && filter.allowsFluid(inside)
                    && drain(network, tank, tank.drain(inside.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE))) {
                return;
            }
        }
    }

    /** Vide {@code offered} (ce que le reservoir donnerait) dans le reseau, autant qu'il en prend ; vrai si quelque chose est passe. */
    private static boolean drain(StorageNetwork network, IFluidHandler tank, FluidStack offered) {
        int fits = offered.isEmpty() ? 0 : network.insertFluid(offered, true);
        if (fits <= 0) {
            return false;
        }
        var drained = tank.drain(offered.copyWithAmount(fits), IFluidHandler.FluidAction.EXECUTE);
        int stored = network.insertFluid(drained, false);
        if (stored < drained.getAmount()) {
            tank.fill(drained.copyWithAmount(drained.getAmount() - stored), IFluidHandler.FluidAction.EXECUTE);
        }
        return stored > 0;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(slot));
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
    public GuiPanel guiPanel() {
        return GuiPanel.IMPORTER;
    }

    @Override
    public int guiValue(GuiValue value) {
        return 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("filter", items.serializeNBT(registries));
    }

    // un importeur d'avant le filtre n'a pas de balise « filter » : sa case reste vide, il aspire tout
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("filter")) {
            items.deserializeNBT(registries, tag.getCompound("filter"));
        }
    }
}
