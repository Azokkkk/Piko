package fr.pikofarm.machine.factory;

import fr.piko.api.storage.StackKey;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Les catalyseurs du reseau, lus une fois par relecture de l'usine dans le compte deja fait (revue finale) : le reseau n'est
 * plus relu ni trie a chaque consigne. Par objet, les exemplaires ranges (un par niveau d'usure) et leur nombre ; le plus use sort
 * d'abord, les neufs restent entiers. Chaque usage tient la table a jour jusqu'a la relecture suivante.
 */
public final class FactoryCatalysts {
    private final Map<StackKey, Long> stock;
    private final Map<Item, Map<StackKey, Long>> byItem = new HashMap<>();

    /** {@code stock} : le compte du reseau de cette relecture ; il n'est lu qu'a la premiere demande de chaque catalyseur. */
    public FactoryCatalysts(Map<StackKey, Long> stock) {
        this.stock = stock;
    }

    /** Le plus use des catalyseurs {@code item} du reseau, en un exemplaire ; vide s'il n'y en a pas. */
    public Optional<ItemStack> mostWorn(Item item) {
        ItemStack best = ItemStack.EMPTY;
        for (Map.Entry<StackKey, Long> entry : of(item).entrySet()) {
            ItemStack template = entry.getKey().stack();
            if (entry.getValue() > 0 && (best.isEmpty() || template.getDamageValue() > best.getDamageValue())) {
                best = template;
            }
        }
        return best.isEmpty() ? Optional.empty() : Optional.of(best.copyWithCount(1));
    }

    /** Un usage : {@code used} a quitte le reseau, {@code worn} y est revenu (vide s'il a casse ou n'a pas ete repris). */
    public void used(ItemStack used, ItemStack worn) {
        Map<StackKey, Long> entries = of(used.getItem());
        entries.computeIfPresent(new StackKey(used), (key, count) -> count > 1 ? count - 1 : null);
        if (!worn.isEmpty()) {
            entries.merge(new StackKey(worn), 1L, Long::sum);
        }
    }

    private Map<StackKey, Long> of(Item item) {
        return byItem.computeIfAbsent(item, wanted -> {
            Map<StackKey, Long> found = new HashMap<>();
            stock.forEach((key, count) -> {
                if (count > 0 && key.stack().is(wanted)) {
                    found.put(key, count);
                }
            });
            return found;
        });
    }
}
