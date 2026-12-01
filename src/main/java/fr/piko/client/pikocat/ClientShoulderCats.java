package fr.piko.client.pikocat;

import fr.piko.Piko;
import fr.piko.network.PikoCatShoulderPayload;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Client : les PikoCats sur l'epaule des joueurs visibles, par identifiant d'entite ; vide a la deconnexion. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class ClientShoulderCats {
    private static final Map<Integer, PikoCatShoulderPayload> CATS = new HashMap<>();

    private ClientShoulderCats() {}

    public static void put(PikoCatShoulderPayload payload) {
        if (payload.present()) {
            CATS.put(payload.playerId(), payload);
        } else {
            CATS.remove(payload.playerId());
        }
    }

    @Nullable
    public static PikoCatShoulderPayload get(int playerId) {
        return CATS.get(playerId);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CATS.clear();
    }
}
