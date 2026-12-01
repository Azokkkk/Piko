package fr.piko.api.client;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.resources.ResourceLocation;

/**
 * Les extensions d'addon de l'ecran du reacteur. Un addon enregistre les siennes dans {@code FMLClientSetupEvent} (cote client) ; l'ecran
 * les dessine dans l'ordre de leur identifiant.
 */
public final class PikoReactorScreens {
    private static final Map<ResourceLocation, ReactorScreenExtension> EXTENSIONS = new ConcurrentSkipListMap<>();

    private PikoReactorScreens() {}

    /**
     * Ajoute une extension.
     *
     * @throws IllegalStateException si l'identifiant est deja pris
     */
    public static void register(ResourceLocation id, ReactorScreenExtension extension) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(extension, "extension");
        if (EXTENSIONS.putIfAbsent(id, extension) != null) {
            throw new IllegalStateException("extension de l'ecran du reacteur deja enregistree : " + id);
        }
    }

    /** Les extensions, dans l'ordre de leur identifiant. */
    public static List<ReactorScreenExtension> all() {
        return List.copyOf(EXTENSIONS.values());
    }
}
