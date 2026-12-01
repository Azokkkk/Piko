package fr.piko.storage;

import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Les stockages d'un reseau ranges par priorite, d'apres le {@code NetworkStorage} d'AE2. L'insertion part de la priorite la plus haute ; a
 * priorite egale, d'abord le disque massif de l'objet ({@link ItemStore#DEDICATED}), puis ce qui l'a deja ou dont le filtre le nomme
 * ({@link ItemStore#PREFERRED}), puis le reste, dans l'ordre du reseau. L'extraction part de la priorite la plus basse. Les tris sont
 * stables : a priorite et rang egaux, l'ordre du reseau est garde. Tout a 0 (le cas d'avant les priorites), on retrouve la regle d'avant :
 * d'abord les disques qui ont deja l'objet, puis les autres, et l'extraction dans l'ordre des disques.
 */
public final class NetworkStores {
    private final List<ItemStore> items;
    private final List<ItemStore> itemsToExtract;
    private final List<FluidStore> fluids;
    private final List<FluidStore> fluidsToExtract;

    public NetworkStores(List<ItemStore> items, List<FluidStore> fluids) {
        this.items = new ArrayList<>(items);
        this.items.sort(Comparator.comparingInt(ItemStore::priority).reversed());
        this.itemsToExtract = new ArrayList<>(items);
        this.itemsToExtract.sort(Comparator.comparingInt(ItemStore::priority));
        this.fluids = new ArrayList<>(fluids);
        this.fluids.sort(Comparator.comparingInt(FluidStore::priority).reversed());
        this.fluidsToExtract = new ArrayList<>(fluids);
        this.fluidsToExtract.sort(Comparator.comparingInt(FluidStore::priority));
    }

    /** Ce qu'un stockage accepte de {@code remaining} unites. */
    @FunctionalInterface
    private interface Insertion<S> {
        int insert(S store, int remaining);
    }

    /** Range {@code amount} unites, par priorite decroissante puis par rang ; renvoie ce qui a ete accepte. */
    private static <S> int insertByPriority(List<S> stores, ToIntFunction<S> priority, ToIntFunction<S> preference, Insertion<S> insertion, int amount) {
        int remaining = amount;
        int start = 0;
        while (start < stores.size() && remaining > 0) {
            int level = priority.applyAsInt(stores.get(start));
            int end = start;
            while (end < stores.size() && priority.applyAsInt(stores.get(end)) == level) {
                end++;
            }
            int[] ranks = new int[end - start];
            for (int i = start; i < end; i++) {
                ranks[i - start] = preference.applyAsInt(stores.get(i));
            }
            for (int rank = ItemStore.DEDICATED; rank >= ItemStore.ANY && remaining > 0; rank--) {
                for (int i = start; i < end && remaining > 0; i++) {
                    if (ranks[i - start] == rank) {
                        remaining -= Math.max(0, insertion.insert(stores.get(i), remaining));
                    }
                }
            }
            start = end;
        }
        return amount - remaining;
    }

    public int insert(ItemStack stack, int amount, boolean simulate) {
        if (stack.isEmpty() || amount <= 0) {
            return 0;
        }
        return insertByPriority(items, ItemStore::priority, store -> store.preference(stack),
                (store, remaining) -> store.insert(stack, remaining, simulate), amount);
    }

    public int extract(ItemStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0) {
            return 0;
        }
        int taken = 0;
        for (ItemStore store : itemsToExtract) {
            if (taken >= amount) {
                break;
            }
            taken += Math.max(0, store.extract(template, amount - taken, simulate));
        }
        return taken;
    }

    public Map<StackKey, Long> counts() {
        Map<StackKey, Long> merged = new LinkedHashMap<>();
        for (ItemStore store : items) {
            store.addCounts(merged);
        }
        return merged;
    }

    public long used() {
        return items.stream().mapToLong(ItemStore::used).sum();
    }

    public long capacity() {
        return items.stream().mapToLong(ItemStore::capacity).sum();
    }

    public int insertFluid(FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return 0;
        }
        return insertByPriority(fluids, FluidStore::priority, store -> store.preference(stack),
                (store, remaining) -> store.insert(stack.copyWithAmount(remaining), simulate), stack.getAmount());
    }

    public int extractFluid(FluidStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0) {
            return 0;
        }
        int taken = 0;
        for (FluidStore store : fluidsToExtract) {
            if (taken >= amount) {
                break;
            }
            taken += Math.max(0, store.extract(template, amount - taken, simulate));
        }
        return taken;
    }

    /** Les liquides de tous les stockages, regroupes, du plus abondant au plus rare. */
    public List<FluidStack> fluids() {
        List<FluidStack> all = new ArrayList<>();
        for (FluidStore store : fluids) {
            store.addFluids(all);
        }
        List<FluidStack> merged = new ArrayList<>();
        for (FluidStack fluid : all) {
            FluidStack same = null;
            for (FluidStack known : merged) {
                if (FluidStack.isSameFluidSameComponents(known, fluid)) {
                    same = known;
                    break;
                }
            }
            if (same == null) {
                merged.add(fluid.copy());
            } else {
                same.grow(fluid.getAmount());
            }
        }
        merged.sort(Comparator.comparingInt(FluidStack::getAmount).reversed());
        return merged;
    }

    public long fluidUsed() {
        return fluids.stream().mapToLong(FluidStore::used).sum();
    }

    public long fluidCapacity() {
        return fluids.stream().mapToLong(FluidStore::capacity).sum();
    }
}
