package fr.pikofarm.client;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.resource.CatalogEvents;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * Le catalogue d'un client de multijoueur : les etiquettes arrivent avant les recettes, le catalogue se refait donc aux deux,
 * avant JEI (priorite la plus haute). En solo, le serveur integre tient deja le catalogue complet : rien a refaire.
 */
@EventBusSubscriber(modid = PikoFarm.MOD_ID, value = Dist.CLIENT)
public final class ClientCatalogEvents {
    private ClientCatalogEvents() {}

    @SubscribeEvent
    static void tagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED || Minecraft.getInstance().hasSingleplayerServer()) {
            return;
        }
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        CatalogEvents.rebuild(event.getRegistryAccess(), connection == null ? Optional.empty() : Optional.of(connection.getRecipeManager()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void recipesUpdated(RecipesUpdatedEvent event) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null || Minecraft.getInstance().hasSingleplayerServer()) {
            return;
        }
        CatalogEvents.rebuild(connection.registryAccess(), Optional.of(event.getRecipeManager()));
    }
}
