package fr.piko.client.pikocat;

import fr.piko.Piko;
import fr.piko.registry.PikoEntities;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Rendu du PikoCat : couche du modele, renderer, et le chat sur l'epaule des joueurs (peaux large et fine). */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class PikoCatClient {
    private PikoCatClient() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PikoCatModel.LAYER, PikoCatGeometry::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PikoEntities.PIKOCAT.get(), PikoCatRenderer::new);
    }

    @SubscribeEvent
    public static void playerLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new PikoCatShoulderLayer(renderer, event.getEntityModels()));
            }
        }
    }
}
