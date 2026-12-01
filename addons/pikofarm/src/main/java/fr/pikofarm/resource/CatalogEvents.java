package fr.pikofarm.resource;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmTags;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Reconstruit le catalogue des matieres quand les etiquettes ou les recettes changent. Ce que font les fermes se lit dans les
 * recettes : sur le serveur, au demarrage puis a chaque {@code /reload} (les etiquettes arrivent alors avec les nouvelles recettes) ; sur
 * un client de multijoueur, {@code ClientCatalogEvents} le refait a la reception des etiquettes puis des recettes. En solo, le serveur
 * integre tient le catalogue : le client ne l'ecrase pas.
 */
@EventBusSubscriber(modid = PikoFarm.MOD_ID)
public final class CatalogEvents {
    private CatalogEvents() {}

    @SubscribeEvent
    static void tagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
            return;
        }
        // au premier chargement, le serveur n'existe pas encore : les etiquettes seules, puis tout au demarrage
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        rebuild(event.getRegistryAccess(), server == null ? Optional.empty() : Optional.of(server.getRecipeManager()));
    }

    @SubscribeEvent
    static void serverStarting(ServerStartingEvent event) {
        rebuild(event.getServer().registryAccess(), Optional.of(event.getServer().getRecipeManager()));
    }

    /** Reconstruit et pose le catalogue ; un datapack fautif garde le precedent, sans empecher le monde de charger. */
    public static void rebuild(RegistryAccess access, Optional<RecipeManager> recipes) {
        try {
            ResourceCatalog.set(build(access, recipes));
            PikoFarm.LOGGER.info("PikoFarm : {} matieres copiables{}", ResourceCatalog.get().ids().size(),
                    recipes.isPresent() ? "" : " (sans les recettes des fermes)");
            PikoFarm.LOGGER.info("PikoFarm : matieres des fermes {}", ResourceCatalog.get().ids().stream()
                    .filter(id -> id.getPath().contains("/")).map(ResourceLocation::getPath).toList());
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.error("PikoFarm : catalogue des matieres non reconstruit", e);
        }
    }

    public static ResourceCatalog build(RegistryAccess access) {
        return build(access, Optional.empty());
    }

    /** Les fichiers, les etiquettes communes et, si les recettes sont la, ce que font les fermes. */
    public static ResourceCatalog build(RegistryAccess access, Optional<RecipeManager> recipes) {
        Map<ResourceLocation, ResourceDefinition> files = new HashMap<>();
        access.registry(FarmRegistries.RESOURCE).ifPresent(registry ->
                registry.entrySet().forEach(entry -> files.put(entry.getKey().location(), entry.getValue())));
        FarmSources.Read farms = recipes.map(r -> FarmSources.read(r, access)).orElse(FarmSources.Read.EMPTY);
        return ResourceCatalog.build(files, new GameTags(), farms.outputs()).withCombs(farms.combs());
    }

    /** Les etiquettes c:… du jeu, telles qu'elles sont liees en ce moment. */
    static final class GameTags implements ResourceCatalog.TagView {
        @Override
        public List<String> materials(String prefix) {
            List<String> out = new ArrayList<>();
            BuiltInRegistries.ITEM.getTagNames().forEach(tag -> {
                ResourceLocation id = tag.location();
                String path = id.getPath();
                if (id.getNamespace().equals("c") && path.startsWith(prefix + "/") && path.indexOf('/', prefix.length() + 1) < 0) {
                    out.add(path.substring(prefix.length() + 1));
                }
            });
            return out;
        }

        @Override
        public List<Item> items(String path) {
            List<Item> out = new ArrayList<>();
            BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path)))
                    .ifPresent(set -> set.forEach(holder -> out.add(holder.value())));
            return out;
        }

        @Override
        public boolean excluded(Item item) {
            return item.builtInRegistryHolder().is(FarmTags.Items.NOT_REPLICABLE);
        }

        @Override
        public boolean disintegrable(Item item) {
            return item.builtInRegistryHolder().is(FarmTags.Items.DISINTEGRABLE);
        }
    }
}
