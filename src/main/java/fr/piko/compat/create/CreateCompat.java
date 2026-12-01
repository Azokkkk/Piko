package fr.piko.compat.create;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Point d'entree de la compatibilite Create.
 * Seul ce paquet a le droit d'importer des classes Create, et uniquement derriere {@link #isLoaded()}.
 */
public final class CreateCompat {
    public static final String MOD_ID = "create";

    private CreateCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Appele depuis le constructeur du mod : n'enregistre rien si Create est absent. */
    public static void init(IEventBus modBus) {
        if (!isLoaded()) {
            return;
        }
        PikoCreateContent.register(modBus);
        if (FMLEnvironment.dist.isClient()) {
            PikoCreateClient.register(modBus);
        }
    }
}
