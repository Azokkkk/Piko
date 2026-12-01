package fr.piko.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Filtre d'une interface d'inventaire : {@value #SIZE} objets modeles, en liste blanche (seuls eux passent) ou noire (tous sauf eux), comme
 * le filtre de tuyau ; vide, il laisse tout passer. Il compare l'objet, pas ses composants : un tiroir de fer prend tout le fer. Un seau ou une
 * bonbonne pleine filtre aussi son liquide (les liquides du filtre sont donnes par l'interface, qui les tire de ces contenants).
 */
public record InterfaceFilter(List<ItemStack> items, boolean blacklist) {
    public static final int SIZE = 18;
    public static final InterfaceFilter EMPTY = new InterfaceFilter(List.of(), false);
    // comme le filtre de tuyau : la lecture ne refuse jamais un filtre en service, elle remplace un modele que PatternStacks refuse par l'objet nu
    public static final Codec<InterfaceFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
            PatternStacks.sanitized(ItemStack.OPTIONAL_CODEC.listOf(), "Filtre d'interface d'inventaire").fieldOf("items").forGetter(InterfaceFilter::items),
            Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(InterfaceFilter::blacklist)
    ).apply(i, InterfaceFilter::new));

    public ItemStack get(int slot) {
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    /** Aucun modele : tout passe, en liste blanche comme en liste noire. */
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    /** Un modele du filtre est-il cet objet (sans tenir compte des composants) ? */
    public boolean listed(ItemStack stack) {
        return items.stream().anyMatch(t -> !t.isEmpty() && ItemStack.isSameItem(t, stack));
    }

    public boolean allows(ItemStack stack) {
        return isEmpty() || blacklist != listed(stack);
    }

    /** {@code listedFluids} : les liquides des contenants pleins du filtre. */
    public boolean allowsFluid(FluidStack fluid, List<FluidStack> listedFluids) {
        if (isEmpty()) {
            return true;
        }
        boolean listed = listedFluids.stream().anyMatch(f -> FluidStack.isSameFluid(f, fluid));
        return blacklist != listed;
    }

    /** Une liste blanche qui nomme cet objet : l'interface passe avant les autres stockages de sa priorite, comme un bus partitionne d'AE2. */
    public boolean whitelists(ItemStack stack) {
        return !blacklist && listed(stack);
    }

    public InterfaceFilter with(int slot, ItemStack stack) {
        List<ItemStack> copy = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            copy.add(i == slot ? (stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1)) : get(i).copy());
        }
        return new InterfaceFilter(List.copyOf(copy), blacklist);
    }

    public InterfaceFilter withBlacklist(boolean value) {
        return new InterfaceFilter(items, value);
    }

    public int count() {
        return (int) items.stream().filter(s -> !s.isEmpty()).count();
    }

    // ItemStack n'a pas d'egalite par valeur : on compare objet + composants, case par case
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof InterfaceFilter that) || blacklist != that.blacklist) {
            return false;
        }
        for (int i = 0; i < SIZE; i++) {
            if (!ItemStack.matches(get(i), that.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = Boolean.hashCode(blacklist);
        for (int i = 0; i < SIZE; i++) {
            hash = 31 * hash + ItemStack.hashItemAndComponents(get(i));
        }
        return hash;
    }
}
