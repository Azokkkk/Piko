package fr.piko.pikocat;

import fr.piko.Piko;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/** Les metiers connus, par identifiant. Un identifiant inconnu (mod retire, sauvegarde abimee) redevient compagnon. */
public final class PikoCatJobs {
    public static final ResourceLocation COMPANION = Piko.id("companion");
    private static final Map<ResourceLocation, Supplier<PikoCatJob>> FACTORIES = new ConcurrentHashMap<>();

    static {
        register(COMPANION, CompanionJob::new);
    }

    private PikoCatJobs() {}

    public static void register(ResourceLocation id, Supplier<PikoCatJob> factory) {
        FACTORIES.put(id, factory);
    }

    public static PikoCatJob create(ResourceLocation id) {
        Supplier<PikoCatJob> factory = FACTORIES.get(id);
        if (factory == null) {
            Piko.LOGGER.warn("Metier de PikoCat inconnu {} : il redevient compagnon", id);
            factory = FACTORIES.get(COMPANION);
        }
        return factory.get();
    }
}
