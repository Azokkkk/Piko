package fr.piko.compat.mekanism;

import fr.piko.storage.ImporterBlockEntity;
import fr.piko.storage.StorageNetwork;
import java.util.Optional;
import javax.annotation.Nullable;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;

/**
 * Le cote Mekanism du disque chimique : la capacite {@code mekanism:chemical_handler} recreee par son nom (comme Applied Mekanistics), si bien
 * que seule l'API de Mekanism sert a la compilation. Ne se charge que si Mekanism est la ({@link MekanismCompat}).
 */
public final class MekanismChemicals {
    private static final ResourceLocation HANDLER = ResourceLocation.fromNamespaceAndPath(MekanismAPI.MEKANISM_MODID, "chemical_handler");
    public static final BlockCapability<IChemicalHandler, Direction> BLOCK = BlockCapability.createSided(HANDLER, IChemicalHandler.class);
    public static final ItemCapability<IChemicalHandler, Void> ITEM = ItemCapability.createVoid(HANDLER, IChemicalHandler.class);

    /** La cuve chimique de base de Mekanism, l'icone d'un produit chimique dans un motif. */
    private static final ResourceLocation TANK = ResourceLocation.fromNamespaceAndPath(MekanismAPI.MEKANISM_MODID, "basic_chemical_tank");

    /** Une cuve de Mekanism limite chaque transfert a son debit (1 000 mB pour la cuve de base) : le terminal recommence, au plus tant de fois. */
    private static final int ROUNDS = 64;

    private MekanismChemicals() {}

    /** Le produit enregistre sous {@code id} ; vide pour un nom inconnu (un produit d'un mod retire) ou le produit vide. */
    static Optional<Holder<Chemical>> chemical(ResourceLocation id) {
        return MekanismAPI.CHEMICAL_REGISTRY.getHolder(id).filter(holder -> !holder.is(MekanismAPI.EMPTY_CHEMICAL_KEY)).map(holder -> holder);
    }

    @Nullable
    static ResourceLocation id(ChemicalStack stack) {
        return stack.isEmpty() ? null : stack.getChemicalHolder().unwrapKey().map(key -> key.location()).orElse(null);
    }

    static boolean accepts(ResourceLocation id) {
        return chemical(id).map(holder -> !holder.value().isRadioactive()).orElse(false);
    }

    static Component name(ResourceLocation id) {
        return chemical(id).map(holder -> holder.value().getTextComponent()).orElseGet(() -> Component.literal(id.toString()));
    }

    static boolean isContainer(ItemStack stack) {
        return !stack.isEmpty() && stack.getCapability(ITEM) != null;
    }

    static boolean holdsChemical(ItemStack stack) {
        IChemicalHandler handler = stack.isEmpty() ? null : stack.getCapability(ITEM);
        if (handler == null) {
            return false;
        }
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            if (!handler.getChemicalInTank(tank).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Au plus {@code budget} mB par passage ({@link ImporterBlockEntity#FLUID_BATCH} sans carte), cuve par cuve ; ce que les disques refusent reste dans le bloc. */
    static void importFrom(Level level, BlockPos target, Direction side, StorageNetwork network, java.util.function.Predicate<ResourceLocation> allowed,
                           long budget) {
        IChemicalHandler handler = level.getCapability(BLOCK, target, side);
        if (handler == null) {
            return;
        }
        for (int tank = 0; tank < handler.getChemicalTanks() && budget > 0; tank++) {
            ChemicalStack offered = handler.extractChemical(tank, budget, Action.SIMULATE);
            ResourceLocation id = id(offered);
            if (id == null || !allowed.test(id)) {
                continue;
            }
            long fits = network.insertChemical(id, offered.getAmount(), true);
            if (fits <= 0) {
                continue;
            }
            ChemicalStack moved = handler.extractChemical(tank, fits, Action.EXECUTE);
            long stored = network.insertChemical(id, moved.getAmount(), false);
            if (stored < moved.getAmount()) {
                handler.insertChemical(tank, moved.copyWithAmount(moved.getAmount() - stored), Action.EXECUTE);
            }
            budget -= stored;
        }
    }

    /** Les mB envoyes ({@code 0} si rien ne passe), ou {@code -1} si {@code filter} n'est pas une cuve chimique remplie. */
    static long exportTo(Level level, BlockPos target, Direction side, ItemStack filter, StorageNetwork network, long budget) {
        ChemicalStack wanted = firstChemical(filter);
        ResourceLocation id = id(wanted);
        if (id == null) {
            return -1;
        }
        IChemicalHandler handler = level.getCapability(BLOCK, target, side);
        if (handler == null) {
            return 0;
        }
        long available = network.extractChemical(id, budget, true);
        if (available <= 0) {
            return 0;
        }
        long accepted = available - handler.insertChemical(wanted.copyWithAmount(available), Action.SIMULATE).getAmount();
        if (accepted <= 0) {
            return 0;
        }
        long moved = network.extractChemical(id, accepted, false);
        long rest = handler.insertChemical(wanted.copyWithAmount(moved), Action.EXECUTE).getAmount();
        if (rest > 0) {
            network.insertChemicalToStorage(id, rest, false);
        }
        return moved - rest;
    }

    /** Une seule cuve a la fois (elle ne s'empile pas) ; la cuve tenue change en place, remplie ou videe autant qu'elle le peut. */
    static boolean terminal(ItemStack carried, StorageNetwork network, boolean fill, ResourceLocation id) {
        IChemicalHandler handler = carried.getCount() != 1 ? null : carried.getCapability(ITEM);
        if (handler == null) {
            return false;
        }
        boolean changed = false;
        if (fill) {
            Holder<Chemical> chemical = chemical(id).orElse(null);
            for (int round = 0; chemical != null && round < ROUNDS; round++) {
                long available = network.extractChemical(id, Long.MAX_VALUE, true);
                long accepted = available <= 0 ? 0 : available - handler.insertChemical(new ChemicalStack(chemical, available), Action.SIMULATE).getAmount();
                if (accepted <= 0) {
                    break;
                }
                long moved = network.extractChemical(id, accepted, false);
                long rest = handler.insertChemical(new ChemicalStack(chemical, moved), Action.EXECUTE).getAmount();
                if (rest > 0) {
                    network.insertChemicalToStorage(id, rest, false);
                }
                if (moved <= rest) {
                    break;
                }
                changed = true;
            }
            return changed;
        }
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            for (int round = 0; round < ROUNDS; round++) {
                ChemicalStack inside = handler.getChemicalInTank(tank);
                ResourceLocation inId = id(inside);
                long fits = inId == null ? 0 : network.insertChemical(inId, inside.getAmount(), true);
                if (fits <= 0) {
                    break;
                }
                ChemicalStack drained = handler.extractChemical(tank, fits, Action.EXECUTE);
                long stored = network.insertChemical(inId, drained.getAmount(), false);
                if (stored < drained.getAmount()) {
                    handler.insertChemical(tank, drained.copyWithAmount(drained.getAmount() - stored), Action.EXECUTE);
                }
                if (stored <= 0) {
                    break;
                }
                changed = true;
            }
        }
        return changed;
    }

    @Nullable
    static ResourceLocation chemicalIn(ItemStack stack) {
        return id(firstChemical(stack));
    }

    @Nullable
    static ResourceLocation chemicalOf(Object ingredient) {
        return ingredient instanceof ChemicalStack stack ? id(stack) : null;
    }

    static long chemicalAmount(Object ingredient) {
        return ingredient instanceof ChemicalStack stack ? stack.getAmount() : 0;
    }

    /** La cuve chimique de base remplie au maximum de ce produit, si Mekanism a cette cuve et connait le produit ; vide sinon. */
    static ItemStack tankIcon(ResourceLocation id) {
        ItemStack tank = new ItemStack(BuiltInRegistries.ITEM.get(TANK));
        if (tank.isEmpty() || chemical(id).isEmpty()) {
            return ItemStack.EMPTY;
        }
        insertAll(tank.getCapability(ITEM), id, Long.MAX_VALUE / 2);
        return tank;
    }

    private static ChemicalStack firstChemical(ItemStack stack) {
        IChemicalHandler handler = stack.isEmpty() ? null : stack.getCapability(ITEM);
        if (handler != null) {
            for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
                ChemicalStack inside = handler.getChemicalInTank(tank);
                if (!inside.isEmpty()) {
                    return inside;
                }
            }
        }
        return ChemicalStack.EMPTY;
    }

    /** Pour les tests : verse {@code amount} mB de {@code id} dans le bloc en {@code pos} ; renvoie ce qui est entre. */
    public static long fill(Level level, BlockPos pos, Direction side, ResourceLocation id, long amount) {
        return insertAll(level.getCapability(BLOCK, pos, side), id, amount);
    }

    /** Verse jusqu'a {@code amount} mB, en plusieurs fois si le debit de la cuve l'exige ; renvoie ce qui est entre. */
    private static long insertAll(@Nullable IChemicalHandler handler, ResourceLocation id, long amount) {
        Holder<Chemical> chemical = chemical(id).orElseThrow();
        long poured = 0;
        for (int round = 0; handler != null && poured < amount && round < ROUNDS; round++) {
            long rest = handler.insertChemical(new ChemicalStack(chemical, amount - poured), Action.EXECUTE).getAmount();
            if (rest >= amount - poured) {
                break;
            }
            poured = amount - rest;
        }
        return poured;
    }

    /** Pour les tests : les mB de {@code id} dans le bloc en {@code pos}. */
    public static long amount(Level level, BlockPos pos, @Nullable Direction side, ResourceLocation id) {
        IChemicalHandler handler = level.getCapability(BLOCK, pos, side);
        long total = 0;
        if (handler != null) {
            for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
                ChemicalStack inside = handler.getChemicalInTank(tank);
                if (!inside.isEmpty() && id.equals(id(inside))) {
                    total += inside.getAmount();
                }
            }
        }
        return total;
    }

    /** Pour les tests : les mB de tous les produits chimiques du bloc en {@code pos}. */
    public static long total(Level level, BlockPos pos, @Nullable Direction side) {
        IChemicalHandler handler = level.getCapability(BLOCK, pos, side);
        long total = 0;
        for (int tank = 0; handler != null && tank < handler.getChemicalTanks(); tank++) {
            total += handler.getChemicalInTank(tank).getAmount();
        }
        return total;
    }

    /** Pour les tests : les mB de {@code id} dans l'objet (une cuve chimique). */
    public static long amount(ItemStack stack, ResourceLocation id) {
        IChemicalHandler handler = stack.isEmpty() ? null : stack.getCapability(ITEM);
        long total = 0;
        if (handler != null) {
            for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
                ChemicalStack inside = handler.getChemicalInTank(tank);
                if (!inside.isEmpty() && id.equals(id(inside))) {
                    total += inside.getAmount();
                }
            }
        }
        return total;
    }

    /** Pour les tests : verse {@code amount} mB de {@code id} dans l'objet ; renvoie ce qui est entre. */
    public static long fill(ItemStack stack, ResourceLocation id, long amount) {
        return insertAll(stack.getCapability(ITEM), id, amount);
    }
}
