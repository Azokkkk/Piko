package fr.piko.client.tool;

import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Les outils Piko et l'armure stellaire changent d'apparence avec leur niveau (propriete piko:tier = niveau / 10). */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class ToolClient {
    private ToolClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PikoItems.tools().forEach(tool -> ItemProperties.register(tool.get(), Piko.id("tier"),
                    (stack, level, entity, seed) -> fr.piko.tool.ToolStats.renderTier(stack)));
            PikoItems.stellarArmor().forEach(piece -> ItemProperties.register(piece.get(), Piko.id("tier"),
                    (stack, level, entity, seed) -> fr.piko.tool.ToolStats.renderTier(stack)));
        });
    }
}
