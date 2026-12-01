package fr.piko.client.ponder;

import fr.piko.Piko;
import net.createmod.ponder.foundation.PonderIndex;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Branche les tutos 3D de Piko sur Ponder (embarque dans le jar, donc toujours present). */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class PikoPonder {
    private PikoPonder() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        PonderIndex.addPlugin(new PikoPonderPlugin());
    }
}
