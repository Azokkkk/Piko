package fr.piko.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** Le contenu d'un registre dans l'ordre de ses identifiants numeriques (l'ordre de declaration), et non celui de sa table de hachage. */
public final class RegistryOrder {
    private RegistryOrder() {}

    public static <T> List<Map.Entry<ResourceKey<T>, T>> entries(Registry<T> registry) {
        List<Map.Entry<ResourceKey<T>, T>> entries = new ArrayList<>();
        for (T value : registry) {
            entries.add(Map.entry(registry.getResourceKey(value).orElseThrow(), value));
        }
        return entries;
    }
}
