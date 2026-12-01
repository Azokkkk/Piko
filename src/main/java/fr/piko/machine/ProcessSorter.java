package fr.piko.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.ItemStack;

/**
 * Le tri des entrees d'une machine a paliers (bouton « Trier »), repris de l'idee de Mekanism ({@code TileEntityFactory.sortInventory}, MIT) :
 * <ul>
 *   <li>une case garde l'objet qu'elle a, pour que son traitement continue ;</li>
 *   <li>une case vide va, une a une, a l'objet le plus charge par case, tant qu'il en reste au moins une operation pour chaque case ;</li>
 *   <li>chaque objet se partage par operations entieres (ce qu'une operation consomme), le reste allant aux premieres cases.</li>
 * </ul>
 */
public final class ProcessSorter {
    /** Le plus qu'une case d'entree de machine prenne. */
    private static final int SLOT_LIMIT = 64;

    private ProcessSorter() {}

    private static final class Group {
        final ItemStack template;
        final List<Integer> slots = new ArrayList<>();
        int total;
        int unit;

        Group(ItemStack template) {
            this.template = template;
        }

        int operations() {
            return total / unit;
        }
    }

    /**
     * Les piles des cases d'entree une fois triees, dans le meme ordre ({@code unit} : ce qu'une operation consomme de cet objet). Les piles
     * recues ne changent pas ; si le partage ne tenait pas dans les cases, elles reviennent telles quelles.
     */
    public static List<ItemStack> sort(List<ItemStack> inputs, ToIntFunction<ItemStack> unit) {
        List<Group> groups = new ArrayList<>();
        List<Integer> free = new ArrayList<>();
        for (int slot = 0; slot < inputs.size(); slot++) {
            ItemStack stack = inputs.get(slot);
            if (stack.isEmpty()) {
                free.add(slot);
                continue;
            }
            Group group = groups.stream().filter(g -> ItemStack.isSameItemSameComponents(g.template, stack)).findFirst().orElse(null);
            if (group == null) {
                group = new Group(stack.copyWithCount(1));
                groups.add(group);
            }
            group.slots.add(slot);
            group.total += stack.getCount();
        }
        List<ItemStack> unchanged = inputs.stream().map(ItemStack::copy).toList();
        if (groups.isEmpty()) {
            return new ArrayList<>(unchanged);
        }
        for (Group group : groups) {
            group.unit = Math.max(1, unit.applyAsInt(group.template.copyWithCount(group.total)));
        }

        // les cases vides, une a une, a l'objet qui a le plus d'operations par case (le premier venu a egalite)
        for (int slot : free) {
            Group best = null;
            for (Group group : groups) {
                if (group.operations() >= group.slots.size() + 1
                        && (best == null || (double) group.operations() / group.slots.size() > (double) best.operations() / best.slots.size())) {
                    best = group;
                }
            }
            if (best == null) {
                break;
            }
            best.slots.add(slot);
        }

        List<ItemStack> sorted = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            sorted.add(ItemStack.EMPTY);
        }
        for (Group group : groups) {
            group.slots.sort(Integer::compare);
            int limit = Math.min(SLOT_LIMIT, group.template.getMaxStackSize());
            int cap = limit / group.unit;
            int count = group.slots.size();
            int[] amounts = new int[count];
            int operations = group.operations();
            int pieces = group.total - operations * group.unit;
            for (int j = 0; j < count; j++) {
                int share = operations / count + (j < operations % count ? 1 : 0);
                int kept = Math.min(cap, share);
                amounts[j] = kept * group.unit;
                pieces += (share - kept) * group.unit;
            }
            // le reste (moins d'une operation, ou ce qui depassait une case) dans les premieres cases qui ont de la place
            for (int j = 0; j < count && pieces > 0; j++) {
                int added = Math.min(limit - amounts[j], pieces);
                amounts[j] += added;
                pieces -= added;
            }
            if (pieces > 0) {
                return new ArrayList<>(unchanged);
            }
            for (int j = 0; j < count; j++) {
                sorted.set(group.slots.get(j), amounts[j] > 0 ? group.template.copyWithCount(amounts[j]) : ItemStack.EMPTY);
            }
        }
        return sorted;
    }
}
