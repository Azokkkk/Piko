package fr.pikofarm.resource;

import fr.pikofarm.PikoFarm;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/** Le registre de datapack des matieres copiables : {@code data/<espace>/pikofarm/resource/<nom>.json}, synchronise avec les clients. */
@EventBusSubscriber(modid = PikoFarm.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FarmRegistries {
    public static final ResourceKey<Registry<ResourceDefinition>> RESOURCE = ResourceKey.createRegistryKey(PikoFarm.id("resource"));

    private FarmRegistries() {}

    @SubscribeEvent
    static void newRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(RESOURCE, ResourceDefinition.CODEC, ResourceDefinition.CODEC);
    }
}
