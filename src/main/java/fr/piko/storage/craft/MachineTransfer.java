package fr.piko.storage.craft;

import fr.piko.api.autocraft.ChemicalPort;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;

/**
 * Echanges d'un fournisseur de motifs avec la machine posee devant lui, sur ses poignees d'objets et de liquides et sur ses produits
 * chimiques ({@link ChemicalPort}), sans etat, sans monde. Une poignee {@code null} vaut une machine qui n'a pas ce type de contenu.
 * <p>
 * L'envoi est tout ou rien. Une simulation d'ensemble choisit d'abord, pour chaque entree, les cases et les quantites ; l'envoi
 * reel rejoue exactement ces choix, de sorte que ce que la simulation a accepte est bien ce qui entre. Rien ne part si une entree
 * ne trouve pas sa place. Si une poignee accepte pourtant moins qu'en simulation, ce qui n'est pas entre est rendu : rien ne se perd.
 * Le tirage ne retire de la machine que ce que le routeur accepte, et remet dans sa case d'origine ce qu'il refuse ensuite.
 */
public final class MachineTransfer {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Destination d'un objet ou d'un liquide tire de la machine : rend la quantite acceptee, sans rien deplacer si {@code simulate}. */
    @FunctionalInterface
    public interface Router {
        long route(CraftKey key, long amount, boolean simulate);
    }

    // une insertion retenue par la simulation : la cle, la case et ce que la case a accepte
    private record ItemStep(CraftKey key, int slot, ItemStack stack) {}

    // un remplissage retenu par la simulation : la cle et le liquide a verser en entier
    private record FluidStep(CraftKey key, FluidStack stack) {}

    // un produit chimique retenu par la simulation : la cle, son identifiant et la quantite a verser en entier
    private record ChemicalStep(CraftKey key, ResourceLocation id, long amount) {}

    // ce que la simulation a decide pour l'ensemble des entrees
    private record Plan(List<ItemStep> items, List<FluidStep> fluids, List<ChemicalStep> chemicals) {}

    // une extraction reelle d'un tirage : la case d'ou elle vient et ce qu'elle a rendu
    private record Taken(int slot, int count) {}

    private MachineTransfer() {}

    /** Toutes les entrees tiennent-elles ensemble dans la machine ? Simulation seule : rien ne change. */
    public static boolean fits(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, Map<CraftKey, Long> inputs) {
        return fits(items, fluids, null, inputs);
    }

    /** Comme {@link #fits(IItemHandler, IFluidHandler, Map)}, avec les produits chimiques de la machine. */
    public static boolean fits(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals,
                               Map<CraftKey, Long> inputs) {
        return plan(items, fluids, chemicals, inputs) != null;
    }

    /**
     * Envoie toutes les entrees ou aucune. Rend ce qui n'est pas entre : tout si la simulation refuse, sinon ce qu'une poignee
     * a pris de moins que prevu (une poignee dont la simulation mentait). Vide quand tout est entre.
     */
    public static Map<CraftKey, Long> insert(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, Map<CraftKey, Long> inputs) {
        return insert(items, fluids, null, inputs);
    }

    /** Comme {@link #insert(IItemHandler, IFluidHandler, Map)}, avec les produits chimiques de la machine. */
    public static Map<CraftKey, Long> insert(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals,
                                             Map<CraftKey, Long> inputs) {
        Map<CraftKey, Long> left = new LinkedHashMap<>();
        Plan plan = plan(items, fluids, chemicals, inputs);
        if (plan == null) {
            inputs.forEach((key, amount) -> {
                if (amount > 0) {
                    left.put(key, amount);
                }
            });
            return left;
        }
        for (ItemStep step : plan.items()) {
            int sent = step.stack().getCount();
            int rest = items.insertItem(step.slot(), step.stack(), false).getCount();
            if (rest > 0) {
                left.merge(step.key(), (long) Math.min(rest, sent), Long::sum);
            }
        }
        for (FluidStep step : plan.fluids()) {
            int sent = step.stack().getAmount();
            int filled = fluids.fill(step.stack(), IFluidHandler.FluidAction.EXECUTE);
            if (filled < sent) {
                left.merge(step.key(), (long) (sent - Math.max(filled, 0)), Long::sum);
            }
        }
        for (ChemicalStep step : plan.chemicals()) {
            long poured = chemicals.insert(step.id(), step.amount(), false);
            if (poured < step.amount()) {
                left.merge(step.key(), step.amount() - Math.max(poured, 0), Long::sum);
            }
        }
        return left;
    }

    /** La machine contient-elle deja l'un de ces objets ou liquides ? On compare l'objet ou le liquide, sans les composants. */
    public static boolean holdsAny(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, Collection<CraftKey> keys) {
        return holdsAny(items, fluids, null, keys);
    }

    /** Comme {@link #holdsAny(IItemHandler, IFluidHandler, Collection)}, avec les produits chimiques de la machine. */
    public static boolean holdsAny(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals,
                                   Collection<CraftKey> keys) {
        if (chemicals != null) {
            for (CraftKey key : keys) {
                if (key instanceof CraftKey.ChemicalKey chemical && chemicals.holds(chemical.id())) {
                    return true;
                }
            }
        }
        if (items != null) {
            int slots = items.getSlots();
            for (int slot = 0; slot < slots; slot++) {
                ItemStack held = items.getStackInSlot(slot);
                if (held.isEmpty()) {
                    continue;
                }
                for (CraftKey key : keys) {
                    if (key instanceof CraftKey.ItemKey item && ItemStack.isSameItem(held, item.stack().stack())) {
                        return true;
                    }
                }
            }
        }
        if (fluids != null) {
            int tanks = fluids.getTanks();
            for (int tank = 0; tank < tanks; tank++) {
                FluidStack held = fluids.getFluidInTank(tank);
                if (held.isEmpty()) {
                    continue;
                }
                for (CraftKey key : keys) {
                    if (key instanceof CraftKey.FluidKey fluid && FluidStack.isSameFluid(held, fluid.template())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Parmi ces cles, celles que la machine contient vraiment et laisse sortir : un objet de meme type et de memes composants, un liquide de meme
     * type et de memes composants (la meme egalite que le tirage, qui ne retire que ce qu'il reconnait), et dont la poignee rend au moins
     * un exemplaire a une extraction simulee ({@code extractItem(case, 1, true)}, {@code drain(liquide, SIMULATE)}) : une cle posee dans une
     * case d'entree que la face collee au fournisseur n'ouvre pas (un four vu de cote) est vue, mais le tirage n'en retirerait rien, et elle
     * ne doit pas prendre la place d'une cle que la machine rend. Une seule lecture de chaque case et de chaque reservoir, une seule simulation
     * par case ou reservoir qui montre une cle voulue pas encore trouvee, et on s'arrete des que tout est trouve.
     */
    public static Set<CraftKey> heldKeys(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, Collection<CraftKey> candidates) {
        return heldKeys(items, fluids, null, candidates);
    }

    /**
     * Comme {@link #heldKeys(IItemHandler, IFluidHandler, Collection)}, avec les produits chimiques de la machine : un produit compte s'il en
     * sort au moins 1 mB a une extraction simulee.
     */
    public static Set<CraftKey> heldKeys(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals,
                                         Collection<CraftKey> candidates) {
        Set<CraftKey> wanted = new HashSet<>(candidates);
        Set<CraftKey> held = new HashSet<>();
        if (chemicals != null) {
            for (CraftKey key : wanted) {
                if (key instanceof CraftKey.ChemicalKey chemical && chemicals.extract(chemical.id(), 1, true) > 0) {
                    held.add(key);
                }
            }
        }
        if (items != null) {
            int slots = items.getSlots();
            for (int slot = 0; slot < slots && held.size() < wanted.size(); slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                CraftKey key = stack.isEmpty() ? null : CraftKey.of(stack);
                if (key != null && wanted.contains(key) && !held.contains(key) && letsOut(items, slot, stack)) {
                    held.add(key);
                }
            }
        }
        if (fluids != null) {
            int tanks = fluids.getTanks();
            for (int tank = 0; tank < tanks && held.size() < wanted.size(); tank++) {
                FluidStack stack = fluids.getFluidInTank(tank);
                CraftKey key = stack.isEmpty() ? null : CraftKey.of(stack);
                if (key != null && wanted.contains(key) && !held.contains(key) && letsOut(fluids, stack)) {
                    held.add(key);
                }
            }
        }
        return held;
    }

    // la case rend-elle, en simulation, un exemplaire de cet objet ? Ce que rend la simulation est ce que le tirage verra
    private static boolean letsOut(IItemHandler items, int slot, ItemStack shown) {
        ItemStack out = items.extractItem(slot, 1, true);
        return !out.isEmpty() && ItemStack.isSameItemSameComponents(out, shown);
    }

    // la poignee rend-elle, en simulation, 1 mB de ce liquide ?
    private static boolean letsOut(IFluidHandler fluids, FluidStack shown) {
        FluidStack out = fluids.drain(shown.copyWithAmount(1), IFluidHandler.FluidAction.SIMULATE);
        return !out.isEmpty() && FluidStack.isSameFluidSameComponents(out, shown);
    }

    /**
     * Tire au plus {@code max} de la machine vers le routeur et rend ce qui a vraiment ete deplace. On ne retire jamais plus que ce
     * que le routeur accepte en simulation. Ce que le routeur refuse ensuite est remis dans la machine ; ce qui ne peut meme pas y
     * retourner part dans {@code spill} (un objet) ou est journalise (un liquide, qu'on ne peut pas jeter). Un objet n'est remis que
     * dans la case d'ou il vient, jamais dans une autre.
     */
    public static long pull(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, CraftKey key, long max, Router router,
                            Consumer<ItemStack> spill) {
        return pull(items, fluids, null, key, max, router, spill);
    }

    /**
     * Comme {@link #pull(IItemHandler, IFluidHandler, CraftKey, long, Router, Consumer)}, avec les produits chimiques de la machine : un
     * produit que le routeur refuse apres coup retourne dans la machine, ou se signale dans le journal (on ne le jette pas).
     */
    public static long pull(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals, CraftKey key,
                            long max, Router router, Consumer<ItemStack> spill) {
        if (max <= 0) {
            return 0;
        }
        return switch (key) {
            case CraftKey.ItemKey item -> items == null ? 0 : pullItems(items, item, max, router, spill);
            case CraftKey.FluidKey fluid -> fluids == null ? 0 : pullFluid(fluids, fluid, max, router);
            case CraftKey.ChemicalKey chemical -> chemicals == null ? 0 : pullChemical(chemicals, chemical, max, router);
        };
    }

    /**
     * La simulation d'ensemble, ou {@code null} si une entree ne trouve pas sa place. Pour chaque cle d'objet, dans l'ordre des
     * entrees, on essaie une seule fois chaque case qui a deja cet objet, puis chaque case vide ; une case vide qui accepte quelque chose
     * est prise pour toutes les cles suivantes, car la simulation ne la remplit pas et deux cles se la disputeraient. Les liquides suivent
     * la meme regle avec les reservoirs : chacun a le sien, qui doit le contenir en entier, puis la poignee le confirme en simulation.
     */
    @Nullable
    private static Plan plan(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals,
                             Map<CraftKey, Long> inputs) {
        List<ItemStep> itemSteps = new ArrayList<>();
        List<FluidStep> fluidSteps = new ArrayList<>();
        List<ChemicalStep> chemicalSteps = new ArrayList<>();
        Set<Integer> taken = new HashSet<>();
        Set<Integer> takenTanks = new HashSet<>();
        for (Map.Entry<CraftKey, Long> input : inputs.entrySet()) {
            if (input.getValue() <= 0) {
                continue;
            }
            boolean placed = switch (input.getKey()) {
                case CraftKey.ItemKey item -> planItem(items, item, input.getValue(), taken, itemSteps);
                case CraftKey.FluidKey fluid -> planFluid(fluids, fluid, input.getValue(), takenTanks, fluidSteps);
                case CraftKey.ChemicalKey chemical -> planChemical(chemicals, chemical, input.getValue(), chemicalSteps);
            };
            if (!placed) {
                return null;
            }
        }
        return new Plan(itemSteps, fluidSteps, chemicalSteps);
    }

    // un produit chimique tient si la machine le prend en entier en simulation ; chaque produit a son reservoir dans une machine de Mekanism,
    // et une cle n'apparait qu'une fois dans les entrees : deux produits ne se disputent pas la meme place
    private static boolean planChemical(@Nullable ChemicalPort port, CraftKey.ChemicalKey key, long amount, List<ChemicalStep> steps) {
        if (port == null || key.isEmpty() || port.insert(key.id(), amount, true) != amount) {
            return false;
        }
        steps.add(new ChemicalStep(key, key.id(), amount));
        return true;
    }

    // repartit un objet : d'abord les cases qui en ont deja (on complete leurs piles), puis les cases vides, comme insertItemStacked ;
    // une case n'est vue que dans une seule des deux passes, donc un seul appel par case et par cle, par piles d'au plus la taille de pile
    private static boolean planItem(@Nullable IItemHandler handler, CraftKey.ItemKey key, long amount, Set<Integer> taken, List<ItemStep> steps) {
        ItemStack template = key.stack().stack();
        if (handler == null || template.isEmpty()) {
            return false;
        }
        int stackSize = template.getMaxStackSize();
        int slots = handler.getSlots();
        long left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int slot = 0; slot < slots && left > 0; slot++) {
                ItemStack held = handler.getStackInSlot(slot);
                boolean wanted = pass == 0 ? ItemStack.isSameItemSameComponents(held, template) : held.isEmpty() && !taken.contains(slot);
                if (!wanted) {
                    continue;
                }
                int tried = (int) Math.min(left, stackSize);
                int accepted = tried - handler.insertItem(slot, template.copyWithCount(tried), true).getCount();
                if (accepted > 0) {
                    left -= accepted;
                    steps.add(new ItemStep(key, slot, template.copyWithCount(accepted)));
                    if (pass == 1) {
                        taken.add(slot); // la simulation ne la remplit pas : elle ne doit pas etre proposee a une autre cle
                    }
                }
            }
        }
        return left <= 0;
    }

    // un liquide tient s'il a un reservoir a lui ou il entre en entier, et si la poignee le promet en simulation
    private static boolean planFluid(@Nullable IFluidHandler handler, CraftKey.FluidKey key, long amount, Set<Integer> takenTanks,
                                    List<FluidStep> steps) {
        if (handler == null || amount > Integer.MAX_VALUE || key.template().isEmpty()) {
            return false;
        }
        FluidStack stack = key.template().copyWithAmount((int) amount);
        if (!claimTank(handler, stack, takenTanks) || handler.fill(stack, IFluidHandler.FluidAction.SIMULATE) != amount) {
            return false;
        }
        steps.add(new FluidStep(key, stack));
        return true;
    }

    /**
     * Cherche le reservoir d'un liquide, qui doit le contenir en entier (un liquide ne se coupe pas entre deux reservoirs) : d'abord un
     * reservoir qui en contient deja et a la place, puis un reservoir vide qui l'accepte. Un reservoir vide choisi est pris pour les
     * liquides suivants : la simulation ne le remplit pas et deux liquides se le disputeraient. Un seul coup d'oeil par reservoir.
     */
    private static boolean claimTank(IFluidHandler handler, FluidStack stack, Set<Integer> takenTanks) {
        int tanks = handler.getTanks();
        for (int pass = 0; pass < 2; pass++) {
            for (int tank = 0; tank < tanks; tank++) {
                FluidStack held = handler.getFluidInTank(tank);
                boolean usable = pass == 0
                        ? FluidStack.isSameFluidSameComponents(held, stack) && handler.getTankCapacity(tank) - held.getAmount() >= stack.getAmount()
                        : held.isEmpty() && !takenTanks.contains(tank) && handler.getTankCapacity(tank) >= stack.getAmount()
                                && handler.isFluidValid(tank, stack);
                if (usable) {
                    if (pass == 1) {
                        takenTanks.add(tank);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private static long pullItems(IItemHandler handler, CraftKey.ItemKey key, long max, Router router, Consumer<ItemStack> spill) {
        long accepted = clamp(router.route(key, max, true), max);
        if (accepted <= 0) {
            return 0;
        }
        ItemStack template = key.stack().stack();
        List<Taken> taken = new ArrayList<>();
        long total = 0;
        int slots = handler.getSlots();
        for (int slot = 0; slot < slots && total < accepted; slot++) {
            ItemStack held = handler.getStackInSlot(slot);
            if (held.isEmpty() || !ItemStack.isSameItemSameComponents(held, template)) {
                continue;
            }
            ItemStack out = handler.extractItem(slot, (int) Math.min(accepted - total, held.getCount()), false);
            if (out.isEmpty()) {
                continue;
            }
            if (!ItemStack.isSameItemSameComponents(out, template)) {
                putBack(handler, slot, out, spill); // une poignee qui rend autre chose que ce qu'elle montrait : on ne le compte pas
                continue;
            }
            taken.add(new Taken(slot, out.getCount()));
            total += out.getCount();
        }
        if (total <= 0) {
            return 0;
        }
        long routed = clamp(router.route(key, total, false), total);
        long back = total - routed;
        for (Taken piece : taken) {
            if (back <= 0) {
                break;
            }
            int give = (int) Math.min(back, piece.count());
            putBack(handler, piece.slot(), template.copyWithCount(give), spill);
            back -= give;
        }
        return routed;
    }

    private static long pullFluid(IFluidHandler handler, CraftKey.FluidKey key, long max, Router router) {
        long accepted = clamp(router.route(key, max, true), Math.min(max, Integer.MAX_VALUE));
        if (accepted <= 0) {
            return 0;
        }
        FluidStack drained = handler.drain(key.template().copyWithAmount((int) accepted), IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return 0;
        }
        long routed = 0;
        if (FluidStack.isSameFluidSameComponents(drained, key.template())) {
            routed = clamp(router.route(key, drained.getAmount(), false), drained.getAmount());
        }
        int back = drained.getAmount() - (int) routed;
        if (back > 0) {
            int filled = handler.fill(drained.copyWithAmount(back), IFluidHandler.FluidAction.EXECUTE);
            if (filled < back) {
                LOGGER.warn("{} mB de {} tires d'une machine n'ont pas pu y retourner", back - Math.max(filled, 0), key.name().getString());
            }
        }
        return routed;
    }

    private static long pullChemical(ChemicalPort port, CraftKey.ChemicalKey key, long max, Router router) {
        long accepted = clamp(router.route(key, max, true), max);
        if (accepted <= 0) {
            return 0;
        }
        long taken = port.extract(key.id(), accepted, false);
        if (taken <= 0) {
            return 0;
        }
        long routed = clamp(router.route(key, taken, false), taken);
        long back = taken - routed;
        if (back > 0) {
            long returned = port.insert(key.id(), back, false);
            if (returned < back) {
                LOGGER.warn("{} mB de {} tires d'une machine n'ont pas pu y retourner", back - Math.max(returned, 0), key.id());
            }
        }
        return routed;
    }

    // remet un objet dans sa case d'origine et nulle part ailleurs : dans une autre case (une entree), la machine le traiterait de
    // nouveau. Ce que la case refuse part dans le deversoir, rien ne se perd
    private static void putBack(IItemHandler handler, int slot, ItemStack stack, Consumer<ItemStack> spill) {
        ItemStack rest = handler.insertItem(slot, stack, false);
        if (!rest.isEmpty()) {
            spill.accept(rest);
        }
    }

    // une quantite annoncee par un routeur ou une poignee, ramenee dans [0, upper]
    private static long clamp(long value, long upper) {
        return Math.max(0, Math.min(value, upper));
    }
}
