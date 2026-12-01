package fr.piko.compat.create;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Rendu des arbres (avec et sans Flywheel). Les scenes Ponder passent par le plugin Piko (CreatePonder). */
final class PikoCreateClient {
    private PikoCreateClient() {}

    static void register(IEventBus modBus) {
        modBus.addListener(PikoCreateClient::clientSetup);
        modBus.addListener(PikoCreateClient::registerRenderers);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        SimpleBlockEntityVisualizer.builder(PikoCreateContent.KINETIC_DYNAMO_BE.get())
                .factory(OrientedRotatingVisual.of(AllPartialModels.SHAFT_HALF))
                .skipVanillaRender(be -> false)
                .apply();
        SimpleBlockEntityVisualizer.builder(PikoCreateContent.ELECTRIC_MOTOR_BE.get())
                .factory(OrientedRotatingVisual.of(AllPartialModels.SHAFT_HALF))
                .skipVanillaRender(be -> false)
                .apply();
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PikoCreateContent.KINETIC_DYNAMO_BE.get(), HalfShaftRenderer::new);
        event.registerBlockEntityRenderer(PikoCreateContent.ELECTRIC_MOTOR_BE.get(), HalfShaftRenderer::new);
    }
}
