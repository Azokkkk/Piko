package fr.piko.storage;

import fr.piko.api.storage.ResourceKind;
import fr.piko.api.storage.ResourceStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Les stockages de ressources d'addon d'un reseau mis en commun : un type a la fois, les stockages de plus haute priorite d'abord (a egalite,
 * dans l'ordre du reseau), et des sommes plafonnees a {@link Long#MAX_VALUE} (des stockages enormes ne repassent pas en negatif).
 * <p>
 * Un stockage d'addon fautif ne fait pas tomber le tick de Piko : un appel qui leve une exception compte pour rien (un avertissement au
 * journal par stockage), un type ou une priorite illisibles l'ecartent, et les valeurs ou quantites nulles sont ignorees.
 */
public final class NetworkResources {
    public static final NetworkResources NONE = new NetworkResources(List.of());

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    // les stockages deja signales : un avertissement chacun, oublies avec eux
    private static final Set<ResourceStore<?>> WARNED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /** Un stockage, son type et sa priorite lus une fois. */
    private record Held(ResourceStore<?> store, ResourceKind<?> kind, int priority) {}

    private final List<Held> stores;

    public NetworkResources(List<ResourceStore<?>> stores) {
        List<Held> held = new ArrayList<>(stores.size());
        for (ResourceStore<?> store : stores) {
            try {
                ResourceKind<?> kind = store.kind();
                if (kind != null) {
                    held.add(new Held(store, kind, store.priority()));
                }
            } catch (RuntimeException | LinkageError error) {
                warn(store, error);
            }
        }
        // tri stable : a egalite de priorite, l'ordre du reseau
        held.sort(Comparator.comparingInt(Held::priority).reversed());
        this.stores = List.copyOf(held);
    }

    public <T> long insert(ResourceKind<T> kind, T value, long amount, boolean simulate) {
        long left = amount;
        for (ResourceStore<T> store : of(kind)) {
            if (left <= 0) {
                break;
            }
            long in = left;
            left -= Math.max(0, Math.min(left, safe(store, () -> store.insert(value, in, simulate), 0L)));
        }
        return amount - Math.max(0, left);
    }

    public <T> long extract(ResourceKind<T> kind, T value, long amount, boolean simulate) {
        long left = amount;
        for (ResourceStore<T> store : of(kind)) {
            if (left <= 0) {
                break;
            }
            long out = left;
            left -= Math.max(0, Math.min(left, safe(store, () -> store.extract(value, out, simulate), 0L)));
        }
        return amount - Math.max(0, left);
    }

    /** Le contenu de tous les stockages du type, valeur par valeur. */
    public <T> Map<T, Long> contents(ResourceKind<T> kind) {
        Map<T, Long> out = new LinkedHashMap<>();
        for (ResourceStore<T> store : of(kind)) {
            Map<T, Long> contents = safe(store, store::contents, null);
            if (contents == null) {
                continue;
            }
            safe(store, () -> {
                contents.forEach((value, count) -> {
                    if (value != null && count != null && count > 0) {
                        out.merge(value, count, NetworkResources::add);
                    }
                });
                return null;
            }, null);
        }
        return out;
    }

    public long used(ResourceKind<?> kind) {
        long total = 0;
        for (ResourceStore<?> store : of(kind)) {
            total = add(total, Math.max(0, safe(store, store::used, 0L)));
        }
        return total;
    }

    public long capacity(ResourceKind<?> kind) {
        long total = 0;
        for (ResourceStore<?> store : of(kind)) {
            total = add(total, Math.max(0, safe(store, store::capacity, 0L)));
        }
        return total;
    }

    /** Vrai si au moins un stockage est de ce type. */
    public boolean holds(ResourceKind<?> kind) {
        return !of(kind).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private <T> List<ResourceStore<T>> of(ResourceKind<T> kind) {
        List<ResourceStore<T>> out = new ArrayList<>();
        for (Held held : stores) {
            if (held.kind() == kind) {
                out.add((ResourceStore<T>) held.store());
            }
        }
        return out;
    }

    /** Un appel a un stockage d'addon : son resultat, ou {@code fallback} s'il leve une exception. */
    private static <R> R safe(ResourceStore<?> store, Supplier<R> call, R fallback) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError error) {
            warn(store, error);
            return fallback;
        }
    }

    private static void warn(ResourceStore<?> store, Throwable error) {
        if (WARNED.add(store)) {
            LOGGER.warn("Stockage de ressources d'addon {} ignore : {}", store.getClass().getName(), error.toString());
        }
    }

    private static long add(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }
}
