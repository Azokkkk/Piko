package fr.pikofarm.compat.productivebees;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Test;

/** l'abeille d'un rayon designe la definition pikofarm:<chemin>, ou a defaut la premiere qui a le meme chemin. */
class CombBridgeTest {
    private static final ResourceCatalog.TagView NO_TAGS = new ResourceCatalog.TagView() {
        @Override
        public List<String> materials(String prefix) {
            return List.of();
        }

        @Override
        public List<Item> items(String path) {
            return List.of();
        }

        @Override
        public boolean excluded(Item item) {
            return false;
        }
    };

    private static ResourceDefinition file(Item product) {
        return new ResourceDefinition(List.of(Ingredient.of(product)), Ingredient.of(product), 1, 90, 2, ResourceDefinition.CARBON, false,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static ResourceLocation bee(String path) {
        return ResourceLocation.fromNamespaceAndPath("productivebees", path);
    }

    @Test
    void beeFindsItsOwnDefinitionFirst() {
        Map<ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(ResourceLocation.fromNamespaceAndPath("alpha", "iron"), file(Items.IRON_NUGGET));
        files.put(PikoFarm.id("iron"), file(Items.IRON_INGOT));
        ResourceCatalog catalog = ResourceCatalog.build(files, NO_TAGS);
        assertEquals(Optional.of(PikoFarm.id("iron")), CombBridge.match(bee("iron"), catalog));
    }

    @Test
    void beeFallsBackToTheSamePath() {
        Map<ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(ResourceLocation.fromNamespaceAndPath("zeta", "osmium"), file(Items.IRON_NUGGET));
        files.put(ResourceLocation.fromNamespaceAndPath("beta", "osmium"), file(Items.GOLD_NUGGET));
        ResourceCatalog catalog = ResourceCatalog.build(files, NO_TAGS);
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("beta", "osmium")), CombBridge.match(bee("osmium"), catalog),
                "la premiere par identifiant");
    }

    @Test
    void unknownBeeMatchesNothing() {
        ResourceCatalog catalog = ResourceCatalog.build(Map.of(PikoFarm.id("iron"), file(Items.IRON_INGOT)), NO_TAGS);
        assertEquals(Optional.empty(), CombBridge.match(bee("ghostly"), catalog));
    }

    /** une variante (une definition sans entrees) ne s'analyse jamais, meme par le rayon d'une abeille du meme nom. */
    @Test
    void variantBeeMatchesNothing() {
        ResourceDefinition variant = new ResourceDefinition(List.of(), Ingredient.of(Items.IRON_INGOT), 1, 95, 2, ResourceDefinition.CARBON,
                false, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(2));
        Map<ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("reinforced_iron"), variant);
        files.put(ResourceLocation.fromNamespaceAndPath("alpha", "synthetic_diamond"), variant);
        ResourceCatalog catalog = ResourceCatalog.build(files, NO_TAGS);
        assertEquals(Optional.empty(), CombBridge.match(bee("reinforced_iron"), catalog), "sa propre definition");
        assertEquals(Optional.empty(), CombBridge.match(bee("synthetic_diamond"), catalog), "une definition du meme chemin");
    }

    @Test
    void combUsesCentrifugeOutput() {
        // le rayon de l'abeille zombie : la centrifugeuse donne de la chair, matiere de ferme ; il s'analyse comme elle
        ResourceCatalog catalog = ResourceCatalog.build(Map.of(), NO_TAGS,
                List.of(new fr.pikofarm.resource.FarmOutput(Items.ROTTEN_FLESH, 1, fr.pikofarm.resource.FarmOutput.BEES)))
                .withCombs(Map.of(bee("zombie"), Items.ROTTEN_FLESH, bee("ghost"), Items.PHANTOM_MEMBRANE));
        assertEquals(Optional.of(PikoFarm.id("minecraft/rotten_flesh")), CombBridge.match(bee("zombie"), catalog));
        // une sortie que le catalogue ne connait pas : l'ancien pont (le chemin de l'abeille), ici rien
        assertEquals(Optional.empty(), CombBridge.match(bee("ghost"), catalog));
        // la sortie d'une definition existante : le fer brut est une forme du fer
        Map<ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("iron"), new ResourceDefinition(List.of(Ingredient.of(Items.RAW_IRON), Ingredient.of(Items.IRON_INGOT)),
                Ingredient.of(Items.IRON_INGOT), 1, 95, 2, ResourceDefinition.CARBON, false, Optional.empty(), Optional.empty(), Optional.empty()));
        ResourceCatalog iron = ResourceCatalog.build(files, NO_TAGS).withCombs(Map.of(bee("rusty"), Items.RAW_IRON));
        assertEquals(Optional.of(PikoFarm.id("iron")), CombBridge.match(bee("rusty"), iron));
    }
}
