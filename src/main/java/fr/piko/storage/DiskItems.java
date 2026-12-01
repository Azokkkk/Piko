package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/**
 * Objets d'un disque de donnees, ranges par type. Aucune limite de types : seule la capacite du disque compte.
 * Indexe par objet + composants, pour qu'un disque de plusieurs milliers de types reste rapide a lire et a remplir.
 */
public final class DiskItems {
    private final Map<StackKey, Long> counts = new LinkedHashMap<>();
    private long total;

    public long total() {
        return total;
    }

    public int types() {
        return counts.size();
    }

    public long count(ItemStack template) {
        return template.isEmpty() ? 0 : counts.getOrDefault(new StackKey(template), 0L);
    }

    /** Ajoute jusqu'a {@code amount} objets dans la limite de {@code capacity} ; renvoie le nombre accepte. */
    public int insert(ItemStack template, int amount, long capacity, boolean simulate) {
        int accepted = (int) Math.min(amount, Math.max(0, capacity - total));
        if (accepted <= 0 || template.isEmpty()) {
            return 0;
        }
        if (!simulate) {
            counts.merge(new StackKey(template), (long) accepted, Long::sum);
            total += accepted;
        }
        return accepted;
    }

    /** Retire jusqu'a {@code amount} objets de ce type ; renvoie le nombre retire. */
    public int extract(ItemStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0) {
            return 0;
        }
        StackKey key = new StackKey(template);
        long stored = counts.getOrDefault(key, 0L);
        int taken = (int) Math.min(amount, stored);
        if (taken > 0 && !simulate) {
            if (taken == stored) {
                counts.remove(key);
            } else {
                counts.put(key, stored - taken);
            }
            total -= taken;
        }
        return taken;
    }

    public Map<StackKey, Long> view() {
        return java.util.Collections.unmodifiableMap(counts);
    }

    public List<StoredItem> list() {
        List<StoredItem> out = new ArrayList<>(counts.size());
        counts.forEach((key, count) -> out.add(new StoredItem(key.stack(), count)));
        return out;
    }

    /** Remplace tout le contenu (lecture des donnees du monde, conversion d'un ancien disque). */
    public void load(List<StoredItem> items) {
        counts.clear();
        total = 0;
        for (StoredItem item : items) {
            if (!item.template().isEmpty() && item.count() > 0) {
                counts.merge(new StackKey(item.template()), item.count(), Long::sum);
                total += item.count();
            }
        }
    }
}
