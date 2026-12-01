package fr.piko.storage;

import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Lecture, rangement et retrait dans un inventaire exterieur, pour l'interface d'inventaire, d'apres l'{@code ExternalStorageFacade}
 * d'AE2. Seules les {@value #MAX_SLOTS} premieres cases comptent, pour la lecture comme pour le rangement et le retrait : ce qui ne se lit
 * pas ne recoit rien. Le retrait lit toujours le vrai inventaire, jamais ce que l'interface en garde en memoire.
 */
public final class ExternalInventory {
    /** Cases lues au plus par passage ; au-dela, l'inventaire est ignore (un mur de tiroirs relie a un seul controleur reste borne). */
    public static final int MAX_SLOTS = 2048;

    private ExternalInventory() {}

    private static int slots(IItemHandler handler) {
        return Math.min(handler.getSlots(), MAX_SLOTS);
    }

    /** Le contenu des premieres cases, regroupe par objet et composants, sans ce que {@code visible} refuse. */
    public static Map<StackKey, Long> read(IItemHandler handler, Predicate<ItemStack> visible) {
        Map<StackKey, Long> counts = new LinkedHashMap<>();
        int slots = slots(handler);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty() && visible.test(stack)) {
                counts.merge(new StackKey(stack), (long) stack.getCount(), Long::sum);
            }
        }
        return counts;
    }

    /**
     * Range jusqu'a {@code amount} objets comme {@code stack} : d'abord dans les cases qui ont deja cet objet, puis dans les vides, comme
     * {@code ItemHandlerHelper.insertItemStacked}. Renvoie le nombre accepte. Une case peut prendre plus qu'une pile (un tiroir).
     */
    public static int insert(IItemHandler handler, ItemStack stack, int amount, boolean simulate) {
        if (stack.isEmpty() || amount <= 0) {
            return 0;
        }
        int slots = slots(handler);
        ItemStack rest = stack.copyWithCount(amount);
        for (int slot = 0; slot < slots && !rest.isEmpty(); slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot);
            if (!inSlot.isEmpty() && ItemStack.isSameItemSameComponents(inSlot, rest)) {
                rest = handler.insertItem(slot, rest, simulate);
            }
        }
        for (int slot = 0; slot < slots && !rest.isEmpty(); slot++) {
            if (handler.getStackInSlot(slot).isEmpty()) {
                rest = handler.insertItem(slot, rest, simulate);
            }
        }
        return amount - rest.getCount();
    }

    /**
     * Retire jusqu'a {@code amount} objets identiques a {@code template}. Un tiroir rend au plus une pile par appel : on redemande a la meme
     * case tant qu'elle donne. En simulation rien ne bouge, donc une seule demande par case (la reponse peut etre en dessous du stock d'un
     * tiroir, jamais au-dessus). Avant chaque vrai retrait, une simulation verifie que la case rend bien cet objet : rien d'autre ne sort.
     */
    public static int extract(IItemHandler handler, ItemStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0) {
            return 0;
        }
        int slots = slots(handler);
        int taken = 0;
        for (int slot = 0; slot < slots && taken < amount; slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot);
            if (inSlot.isEmpty() || !ItemStack.isSameItemSameComponents(inSlot, template)) {
                continue;
            }
            while (taken < amount) {
                ItemStack peek = handler.extractItem(slot, amount - taken, true);
                if (peek.isEmpty() || !ItemStack.isSameItemSameComponents(peek, template)) {
                    break;
                }
                if (simulate) {
                    taken += peek.getCount();
                    break;
                }
                ItemStack got = handler.extractItem(slot, peek.getCount(), false);
                if (got.isEmpty()) {
                    break;
                }
                taken += got.getCount();
            }
        }
        return Math.min(taken, amount);
    }

    private static int tanks(IFluidHandler handler) {
        return Math.min(handler.getTanks(), MAX_SLOTS);
    }

    /** Les liquides des premiers reservoirs, regroupes, sans ce que {@code visible} refuse. */
    public static List<FluidStack> readFluids(IFluidHandler handler, Predicate<FluidStack> visible) {
        List<FluidStack> fluids = new ArrayList<>();
        int tanks = tanks(handler);
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack fluid = handler.getFluidInTank(tank);
            if (fluid.isEmpty() || !visible.test(fluid)) {
                continue;
            }
            FluidStack same = fluids.stream().filter(f -> FluidStack.isSameFluidSameComponents(f, fluid)).findFirst().orElse(null);
            if (same == null) {
                fluids.add(fluid.copy());
            } else {
                same.grow(fluid.getAmount());
            }
        }
        return fluids;
    }

    public static int insertFluid(IFluidHandler handler, FluidStack stack, boolean simulate) {
        return stack.isEmpty() ? 0 : handler.fill(stack.copy(), simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
    }

    /** Retire jusqu'a {@code amount} mB de ce liquide ; un reservoir qui rendrait un autre liquide ne donne rien (verifie en simulation d'abord). */
    public static int extractFluid(IFluidHandler handler, FluidStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0) {
            return 0;
        }
        FluidStack peek = handler.drain(template.copyWithAmount(amount), IFluidHandler.FluidAction.SIMULATE);
        if (peek.isEmpty() || !FluidStack.isSameFluidSameComponents(peek, template)) {
            return 0;
        }
        if (simulate) {
            return Math.min(peek.getAmount(), amount);
        }
        return Math.min(handler.drain(template.copyWithAmount(peek.getAmount()), IFluidHandler.FluidAction.EXECUTE).getAmount(), amount);
    }
}
