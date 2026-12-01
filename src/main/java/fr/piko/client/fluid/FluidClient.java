package fr.piko.client.fluid;

import fr.piko.Piko;
import fr.piko.registry.PikoFluids;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Apparence des liquides : une texture animee commune (lave pour les metaux, liquide clair sinon) teintee par liquide. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class FluidClient {
    private FluidClient() {}

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        for (PikoFluids.Entry entry : PikoFluids.entries()) {
            String base = entry.fluid().gas() ? "block/gas" : entry.fluid().molten() ? "block/molten" : "block/fluid";
            ResourceLocation still = Piko.id(base + "_still");
            ResourceLocation flow = Piko.id(base + "_flow");
            int color = entry.fluid().color();
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return still;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return flow;
                }

                @Override
                public int getTintColor() {
                    return color;
                }
            }, entry.type().get());
        }
    }
}
