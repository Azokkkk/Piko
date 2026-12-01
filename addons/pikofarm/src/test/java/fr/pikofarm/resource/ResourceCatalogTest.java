package fr.pikofarm.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.pikofarm.PikoFarm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Test;

/** Le catalogue des matieres : fichiers, definitions automatiques tirees des etiquettes communes, exclusions. */
class ResourceCatalogTest {
    /** Des etiquettes c:<chemin> ecrites a la main. */
    private static final class FakeTags implements ResourceCatalog.TagView {
        final Map<String, List<Item>> tags = new LinkedHashMap<>();
        final Set<Item> excluded = new HashSet<>();
        final Set<Item> disintegrable = new HashSet<>();

        @Override
        public boolean disintegrable(Item item) {
            return disintegrable.contains(item);
        }

        FakeTags tag(String path, Item... items) {
            tags.put(path, List.of(items));
            return this;
        }

        @Override
        public List<String> materials(String prefix) {
            List<String> out = new ArrayList<>();
            for (String path : tags.keySet()) {
                if (path.startsWith(prefix + "/")) {
                    out.add(path.substring(prefix.length() + 1));
                }
            }
            return out;
        }

        @Override
        public List<Item> items(String path) {
            return tags.getOrDefault(path, List.of());
        }

        @Override
        public boolean excluded(Item item) {
            return excluded.contains(item);
        }

        /** Les objets du jeu de test : tous, sauf ceux qu'on retire. */
        final Set<net.minecraft.resources.ResourceLocation> missing = new HashSet<>();

        @Override
        public boolean known(net.minecraft.resources.ResourceLocation item) {
            return !missing.contains(item);
        }
    }

    private static ResourceDefinition file(Item product, int rank, int stability, Item... inputs) {
        List<Ingredient> in = new ArrayList<>();
        for (Item item : inputs) {
            in.add(Ingredient.of(item));
        }
        return new ResourceDefinition(in, Ingredient.of(product), rank, stability, 2, ResourceDefinition.CARBON, false,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void autoDefinitionNeedsAnOreOrRaw() {
        // « osmium » : un minerai et un lingot (ici des objets vanilla qui jouent leur role) ; « supremium » : un lingot seul
        FakeTags tags = new FakeTags().tag("ores/osmium", Items.IRON_ORE).tag("ingots/osmium", Items.IRON_INGOT)
                .tag("ingots/supremium", Items.GOLD_INGOT);
        ResourceCatalog catalog = ResourceCatalog.build(Map.of(), tags);
        ResourceDefinition osmium = catalog.definition(PikoFarm.id("osmium")).orElseThrow();
        assertEquals(1, osmium.rank());
        assertEquals(85, osmium.stability());
        assertEquals(2, osmium.matter());
        assertEquals(ResourceDefinition.CARBON, osmium.catalyst());
        assertEquals(Optional.of(PikoFarm.id("osmium")), catalog.forItem(new ItemStack(Items.IRON_ORE)));
        assertEquals(Items.IRON_INGOT, catalog.product(PikoFarm.id("osmium")).getItem());
        assertTrue(catalog.definition(PikoFarm.id("supremium")).isEmpty(), "une matiere sans minerai ni brut ne se trouve pas");
    }

    @Test
    void productPrefersIngotThenGemThenDust() {
        FakeTags tags = new FakeTags().tag("raw_materials/zinc", Items.RAW_COPPER).tag("dusts/zinc", Items.REDSTONE)
                .tag("gems/zinc", Items.EMERALD).tag("ingots/zinc", Items.COPPER_INGOT)
                .tag("ores/ruby", Items.DIAMOND_ORE).tag("dusts/ruby", Items.GLOWSTONE_DUST).tag("gems/ruby", Items.DIAMOND)
                .tag("ores/salt", Items.COAL_ORE).tag("dusts/salt", Items.SUGAR);
        ResourceCatalog catalog = ResourceCatalog.build(Map.of(), tags);
        assertEquals(Items.COPPER_INGOT, catalog.product(PikoFarm.id("zinc")).getItem());
        assertEquals(Items.DIAMOND, catalog.product(PikoFarm.id("ruby")).getItem());
        assertEquals(Items.SUGAR, catalog.product(PikoFarm.id("salt")).getItem());
    }

    @Test
    void productPrefersMinecraftNamespace() {
        // le premier par identifiant de l'espace minecraft : ici les deux sont de minecraft, le plus petit identifiant gagne
        FakeTags tags = new FakeTags().tag("ores/tin", Items.COAL_ORE).tag("ingots/tin", Items.NETHERITE_INGOT, Items.GOLD_INGOT);
        ResourceCatalog catalog = ResourceCatalog.build(Map.of(), tags);
        assertEquals(Items.GOLD_INGOT, catalog.product(PikoFarm.id("tin")).getItem());
        assertEquals("minecraft", ResourceCatalog.preferred(List.of(Items.NETHERITE_INGOT, Items.GOLD_INGOT)).builtInRegistryHolder()
                .key().location().getNamespace());
    }

    @Test
    void fileOverridesAuto() {
        FakeTags tags = new FakeTags().tag("ores/iron", Items.IRON_ORE).tag("ingots/iron", Items.IRON_INGOT);
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("iron"), file(Items.IRON_INGOT, 1, 95, Items.IRON_ORE, Items.IRON_INGOT));
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertEquals(95, catalog.definition(PikoFarm.id("iron")).orElseThrow().stability());
    }

    @Test
    void autoIsSkippedWhenAFileMakesTheSameProduct() {
        FakeTags tags = new FakeTags().tag("ores/osmium", Items.IRON_ORE).tag("ingots/osmium", Items.IRON_INGOT);
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monpack", "osmium"),
                file(Items.IRON_INGOT, 1, 90, Items.IRON_ORE));
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertTrue(catalog.definition(PikoFarm.id("osmium")).isEmpty());
        assertEquals(Optional.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monpack", "osmium")),
                catalog.forItem(new ItemStack(Items.IRON_ORE)));
    }

    /** Revue finale : une definition dont le catalyseur n'existe pas encore (l'orichalque, catalyseur du Nether au lot 3) reste inactive. */
    @Test
    void definitionWithoutItsCatalystIsInactive() {
        FakeTags tags = new FakeTags().tag("ores/orichalcum", Items.COPPER_ORE).tag("ingots/orichalcum", Items.COPPER_INGOT);
        net.minecraft.resources.ResourceLocation nether = PikoFarm.id("nether_catalyst");
        tags.missing.add(nether);
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("orichalcum"), new ResourceDefinition(List.of(Ingredient.of(Items.COPPER_ORE)), Ingredient.of(Items.COPPER_INGOT),
                2, 70, 4, nether, false, Optional.empty(), Optional.empty(), Optional.empty()));
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertTrue(catalog.definition(PikoFarm.id("orichalcum")).isEmpty(), "pas de catalyseur, pas de copie");
        assertFalse(catalog.forItem(new ItemStack(Items.COPPER_ORE)).isPresent(), "ni de definition automatique a sa place");
    }

    /**
     * Les debris antiques : leur fichier (rang III) attend le catalyseur du Nether, et l'etiquette c:ores/netherite_scrap ouvrait une
     * definition automatique « netherite_scrap » de rang I (produit : la poudre de debris d'Occultism). Une matiere qu'un fichier
     * reclame, meme inactif, ne prend pas de definition automatique sous un autre nom.
     */
    @Test
    void inactiveFileStillClaimsItsInputsFromAuto() {
        FakeTags tags = new FakeTags().tag("ores/netherite_scrap", Items.ANCIENT_DEBRIS).tag("dusts/netherite_scrap", Items.GUNPOWDER);
        net.minecraft.resources.ResourceLocation nether = PikoFarm.id("nether_catalyst");
        tags.missing.add(nether);
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("ancient_debris"), new ResourceDefinition(List.of(Ingredient.of(Items.NETHERITE_SCRAP),
                Ingredient.of(Items.ANCIENT_DEBRIS)), Ingredient.of(Items.NETHERITE_SCRAP), 3, 40, 8, nether, false, Optional.empty(),
                Optional.empty(), Optional.empty()));
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertTrue(catalog.definition(PikoFarm.id("netherite_scrap")).isEmpty(), "pas de copie des debris au rang I");
        assertFalse(catalog.forItem(new ItemStack(Items.ANCIENT_DEBRIS)).isPresent());
        assertFalse(catalog.forItem(new ItemStack(Items.GUNPOWDER)).isPresent());
    }

    @Test
    void excludedMaterialHasNoDefinition() {
        FakeTags tags = new FakeTags().tag("ores/abyssite", Items.ANCIENT_DEBRIS).tag("ingots/abyssite", Items.NETHERITE_INGOT);
        tags.excluded.add(Items.NETHERITE_INGOT);
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("netherite"), file(Items.NETHERITE_INGOT, 3, 35, Items.NETHERITE_INGOT));
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertTrue(catalog.definition(PikoFarm.id("abyssite")).isEmpty());
        assertTrue(catalog.definition(PikoFarm.id("netherite")).isEmpty());
        assertFalse(catalog.forItem(new ItemStack(Items.NETHERITE_INGOT)).isPresent());
    }

    @Test
    void emptyProductMakesFileInactive() {
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("bronze"), new ResourceDefinition(List.of(Ingredient.EMPTY), Ingredient.EMPTY, 1, 90, 2,
                ResourceDefinition.CARBON, true, Optional.empty(), Optional.empty(), Optional.empty()));
        ResourceCatalog catalog = ResourceCatalog.build(files, new FakeTags());
        assertTrue(catalog.definition(PikoFarm.id("bronze")).isEmpty());
        assertTrue(catalog.ids().isEmpty());
    }

    @Test
    void excludedInputIsNotAnalysable() {
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("gold"), file(Items.GOLD_INGOT, 1, 90, Items.GOLD_INGOT, Items.NETHER_STAR));
        FakeTags tags = new FakeTags();
        tags.excluded.add(Items.NETHER_STAR);
        ResourceCatalog catalog = ResourceCatalog.build(files, tags);
        assertTrue(catalog.forItem(new ItemStack(Items.NETHER_STAR)).isEmpty());
        assertTrue(catalog.forItem(new ItemStack(Items.GOLD_INGOT)).isPresent());
    }

    @Test
    void productCarriesCount() {
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("oak"), file(Items.OAK_LOG, 1, 95, Items.OAK_LOG).withCount(5));
        files.put(PikoFarm.id("cat"), file(Items.MUSIC_DISC_CAT, 1, 95, Items.MUSIC_DISC_CAT).withCount(3));
        ResourceCatalog catalog = ResourceCatalog.build(files, new FakeTags());
        assertEquals(5, catalog.definition(PikoFarm.id("oak")).orElseThrow().count());
        assertEquals(5, catalog.product(PikoFarm.id("oak")).getCount());
        // un disque ne s'empile pas : un seul par cycle
        assertEquals(1, catalog.product(PikoFarm.id("cat")).getCount());
        assertEquals(1, file(Items.IRON_INGOT, 1, 95, Items.IRON_INGOT).count());
    }

    private static ResourceCatalog farms(FakeTags tags, FarmOutput... outputs) {
        return ResourceCatalog.build(Map.of(), tags, List.of(outputs));
    }

    private static net.minecraft.resources.ResourceLocation farmId(String path) {
        return PikoFarm.id("minecraft/" + path);
    }

    @Test
    void farmOutputsBecomeMatters() {
        ResourceCatalog catalog = farms(new FakeTags(), new FarmOutput(Items.OAK_LOG, 5, 1));
        ResourceDefinition oak = catalog.definition(farmId("oak_log")).orElseThrow();
        assertEquals(1, oak.rank());
        assertEquals(95, oak.stability());
        assertEquals(1, oak.matter());
        assertEquals(ResourceDefinition.CARBON, oak.catalyst());
        assertEquals(5, oak.count());
        assertEquals(farmId("oak_log"), catalog.forItem(new ItemStack(Items.OAK_LOG)).orElseThrow());
        assertEquals(Items.OAK_LOG, catalog.product(farmId("oak_log")).getItem());
    }

    @Test
    void farmTierFiveIsRankThree() {
        ResourceDefinition skull = farms(new FakeTags(), new FarmOutput(Items.WITHER_SKELETON_SKULL, 1, 5))
                .definition(farmId("wither_skeleton_skull")).orElseThrow();
        assertEquals(3, skull.rank());
        assertEquals(50, skull.stability());
        assertEquals(8, skull.matter());
        assertEquals(PikoFarm.id("nether_catalyst"), skull.catalyst());
        ResourceDefinition prudentium = farms(new FakeTags(), new FarmOutput(Items.LEATHER, 2, 2)).definition(farmId("leather")).orElseThrow();
        assertEquals(1, prudentium.rank());
        assertEquals(90, prudentium.stability());
        assertEquals(2, prudentium.matter());
        ResourceDefinition tertium = farms(new FakeTags(), new FarmOutput(Items.BLAZE_ROD, 1, 3)).definition(farmId("blaze_rod")).orElseThrow();
        assertEquals(2, tertium.rank());
        assertEquals(80, tertium.stability());
        assertEquals(4, tertium.matter());
        ResourceDefinition imperium = farms(new FakeTags(), new FarmOutput(Items.GHAST_TEAR, 1, 4)).definition(farmId("ghast_tear")).orElseThrow();
        assertEquals(2, imperium.rank());
        assertEquals(70, imperium.stability());
    }

    @Test
    void beeOnlyIsRankTwo() {
        ResourceDefinition wax = farms(new FakeTags(), new FarmOutput(Items.HONEYCOMB, 3, FarmOutput.BEES))
                .definition(farmId("honeycomb")).orElseThrow();
        assertEquals(2, wax.rank());
        assertEquals(75, wax.stability());
        assertEquals(4, wax.matter());
        assertEquals(1, wax.count());
    }

    @Test
    void existingDefinitionsWin() {
        Map<net.minecraft.resources.ResourceLocation, ResourceDefinition> files = new HashMap<>();
        files.put(PikoFarm.id("iron"), file(Items.IRON_INGOT, 1, 95, Items.IRON_INGOT, Items.RAW_IRON));
        ResourceCatalog catalog = ResourceCatalog.build(files, new FakeTags(),
                List.of(new FarmOutput(Items.IRON_INGOT, 1, 3), new FarmOutput(Items.RAW_IRON, 1, FarmOutput.BEES)));
        assertEquals(List.of(PikoFarm.id("iron")), catalog.ids());
        assertEquals(PikoFarm.id("iron"), catalog.forItem(new ItemStack(Items.RAW_IRON)).orElseThrow());
    }

    @Test
    void lowestTierWins() {
        ResourceDefinition string = farms(new FakeTags(), new FarmOutput(Items.STRING, 2, 3), new FarmOutput(Items.STRING, 4, 1),
                new FarmOutput(Items.STRING, 1, 1)).definition(farmId("string")).orElseThrow();
        assertEquals(1, string.rank());
        assertEquals(95, string.stability());
        assertEquals(4, string.count());
        // une culture de Mystical passe avant les abeilles seules
        ResourceDefinition bone = farms(new FakeTags(), new FarmOutput(Items.BONE, 1, FarmOutput.BEES), new FarmOutput(Items.BONE, 2, 2))
                .definition(farmId("bone")).orElseThrow();
        assertEquals(90, bone.stability());
        assertEquals(2, bone.count());
    }

    @Test
    void excludedAndSpawnEggsSkipped() {
        FakeTags tags = new FakeTags();
        tags.excluded.add(Items.NETHER_STAR);
        ResourceCatalog catalog = farms(tags, new FarmOutput(Items.NETHER_STAR, 1, 5), new FarmOutput(Items.ZOMBIE_SPAWN_EGG, 1, 1));
        assertTrue(catalog.ids().isEmpty());
        assertTrue(catalog.forItem(new ItemStack(Items.NETHER_STAR)).isEmpty());
    }

    @Test
    void countIsBounded() {
        FakeTags tags = new FakeTags();
        tags.disintegrable.add(Items.COBBLESTONE);
        ResourceCatalog catalog = farms(tags, new FarmOutput(Items.SAND, 40, 1), new FarmOutput(Items.DIRT, 0, 1),
                new FarmOutput(Items.COBBLESTONE, 16, 1), new FarmOutput(Items.MUSIC_DISC_CAT, 3, 1));
        assertEquals(16, catalog.definition(farmId("sand")).orElseThrow().count());
        assertEquals(1, catalog.definition(farmId("dirt")).orElseThrow().count());
        // le desintegrateur rend 1 matiere pour 8 blocs : au plus 4 par cycle, la boucle perd toujours
        assertEquals(4, catalog.definition(farmId("cobblestone")).orElseThrow().count());
        assertEquals(1, catalog.definition(farmId("music_disc_cat")).orElseThrow().count());
    }

    @Test
    void unstackableFarmOutputAnalysesOneAtATime() {
        // un disque ne s'empile pas : l'analyse en prend un, sinon le spectrometre attendrait 8 disques dans une case qui en tient 1
        assertEquals(Optional.of(1), new FarmOutput(Items.MUSIC_DISC_CAT, 1, 1).definition(1).analysisCount());
        assertEquals(Optional.empty(), new FarmOutput(Items.OAK_LOG, 5, 1).definition(5).analysisCount());
    }
}
