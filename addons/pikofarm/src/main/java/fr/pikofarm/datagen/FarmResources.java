package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.FarmRegistries;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Les matieres copiables livrees par PikoFarm : la table du 5.3 de la spec et les alliages. */
public final class FarmResources {
    public static final ResourceLocation CRYSTAL = PikoFarm.id("crystal_catalyst");
    public static final ResourceLocation NETHER = PikoFarm.id("nether_catalyst");
    public static final ResourceLocation STELLAR = PikoFarm.id("stellar_catalyst");
    public static final ResourceLocation PRESSURE = PikoFarm.id("pressure");
    private static final ResourceLocation CARBON = ResourceDefinition.CARBON;
    /** Les variantes sans entrees, leur ADN sort d'une mutation. */
    public static final ResourceLocation REINFORCED_IRON = PikoFarm.id("reinforced_iron");
    public static final ResourceLocation SYNTHETIC_DIAMOND = PikoFarm.id("synthetic_diamond");
    public static final ResourceLocation QUANTUM = PikoFarm.id("quantum_catalyst");

    public static final RegistrySetBuilder BUILDER = new RegistrySetBuilder().add(FarmRegistries.RESOURCE, FarmResources::bootstrap);

    private FarmResources() {}

    static void bootstrap(BootstrapContext<ResourceDefinition> ctx) {
        // rang I
        metal(ctx, "coal", 1, 100, 1, CARBON, Ingredient.of(Items.COAL), "ores/coal");
        metal(ctx, "copper", 1, 98, 1, CARBON, tag("ingots/copper"), "ores/copper", "raw_materials/copper", "dusts/copper");
        for (String m : List.of("iron", "tin", "lead", "zinc", "aluminum", "osmium")) {
            metal(ctx, m, 1, 95, 2, CARBON, tag("ingots/" + m), "ores/" + m, "raw_materials/" + m, "dusts/" + m);
        }
        metal(ctx, "redstone", 1, 92, 2, CARBON, tag("dusts/redstone"), "ores/redstone");
        metal(ctx, "gold", 1, 90, 2, CARBON, tag("ingots/gold"), "ores/gold", "raw_materials/gold", "dusts/gold");
        metal(ctx, "lapis", 1, 90, 2, CARBON, tag("gems/lapis"), "ores/lapis");
        // rang II
        metal(ctx, "quartz", 2, 82, 4, CRYSTAL, tag("gems/quartz"), "ores/quartz");
        metal(ctx, "amethyst", 2, 82, 4, CRYSTAL, tag("gems/amethyst"));
        metal(ctx, "obsidian", 2, 75, 4, CARBON, tag("obsidians"));
        metal(ctx, "stellarite", 2, 78, 4, CARBON, tag("ingots/stellarite"), "ores/stellarite", "raw_materials/stellarite",
                "dusts/stellarite");
        metal(ctx, "orichalcum", 2, 70, 4, NETHER, tag("ingots/orichalcum"), "ores/orichalcum", "raw_materials/orichalcum",
                "dusts/orichalcum");
        register(ctx, "diamond", new ResourceDefinition(inputs(tag("gems/diamond"), "ores/diamond"), tag("gems/diamond"), 2, 70, 4,
                CRYSTAL, false, Optional.of(PRESSURE), Optional.empty(), Optional.empty()));
        register(ctx, "emerald", new ResourceDefinition(inputs(tag("gems/emerald"), "ores/emerald"), tag("gems/emerald"), 2, 68, 4,
                CRYSTAL, false, Optional.of(PRESSURE), Optional.empty(), Optional.empty()));
        metal(ctx, "nebula", 2, 65, 4, CRYSTAL, tag("gems/nebula"), "ores/nebula", "dusts/nebula");
        // rang III
        metal(ctx, "ender_pearl", 3, 55, 8, NETHER, tag("ender_pearls"));
        metal(ctx, "astralite", 3, 50, 8, STELLAR, tag("gems/astralite"), "ores/astralite");
        metal(ctx, "celestial_shard", 3, 45, 8, STELLAR, tag("gems/celestial_shard"));
        // le celestium, que font la graine et l'abeille du serveur
        metal(ctx, "celestium", 3, 40, 8, STELLAR, tag("ingots/celestium"), "ores/celestium", "raw_materials/celestium");
        metal(ctx, "ancient_debris", 3, 40, 8, NETHER, Ingredient.of(Items.NETHERITE_SCRAP), "ores/netherite_scrap");
        metal(ctx, "netherite", 3, 35, 8, NETHER, tag("ingots/netherite"));
        // le crane de wither squelette et l'etoile du Nether, pour automatiser la chaine de l'etoile. Le crane garde les
        // valeurs du palier supremium de Mystical (sa graine le donne) ; l'etoile coute la matiere de ses trois cranes (la recette de
        // l'infuseur) et rate plus souvent : aucun des deux chemins n'est un raccourci
        metal(ctx, "wither_skeleton_skull", 3, 50, 8, NETHER, Ingredient.of(Items.WITHER_SKELETON_SKULL));
        metal(ctx, "nether_star", 3, 25, 24, NETHER, Ingredient.of(Items.NETHER_STAR));
        // alliages : on les analyse sous leur forme de lingot
        for (String m : List.of("steel", "brass", "bronze", "electrum")) {
            alloy(ctx, m, 1, 90, 2, CARBON);
        }
        alloy(ctx, "stellar_steel", 2, 72, 4, CARBON);
        alloy(ctx, "nebulite", 2, 62, 4, CRYSTAL);
        alloy(ctx, "astralium", 3, 35, 8, STELLAR);
        // variantes : le fer renforce rend un lingot de plus tous les 2 cycles ; le diamant synthetique est plus stable
        register(ctx, REINFORCED_IRON.getPath(), new ResourceDefinition(List.of(), tag("ingots/iron"), 1, 95, 2, CARBON, false,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(2)));
        register(ctx, SYNTHETIC_DIAMOND.getPath(), new ResourceDefinition(List.of(), tag("gems/diamond"), 2, 85, 4, CRYSTAL, false,
                Optional.of(PRESSURE), Optional.empty(), Optional.empty(), Optional.empty()));
        // rang IV : sans entrees, ils sortent du fabricateur Piko ; l'alliage quantique prend le catalyseur stellaire (l'amorce :
        // le catalyseur quantique se fait avec un lingot d'alliage quantique)
        synthetic(ctx, "synthetic_crystal", 60, 6, QUANTUM, FarmItems.SYNTHETIC_CRYSTAL.get());
        synthetic(ctx, "nanocarbon", 55, 6, QUANTUM, FarmItems.NANOCARBON.get());
        synthetic(ctx, "superconductor", 45, 8, QUANTUM, FarmItems.SUPERCONDUCTOR_INGOT.get());
        synthetic(ctx, "quantum_alloy", 35, 10, STELLAR, FarmItems.QUANTUM_ALLOY_INGOT.get());
        synthetic(ctx, "pikoium", 25, 16, QUANTUM, FarmItems.PIKOIUM_INGOT.get());
    }

    private static void synthetic(BootstrapContext<ResourceDefinition> ctx, String name, int stability, int matter,
                                  ResourceLocation catalyst, Item product) {
        register(ctx, name, new ResourceDefinition(List.of(), Ingredient.of(product), 4, stability, matter, catalyst, false,
                Optional.empty(), Optional.empty(), Optional.empty()));
    }

    private static void metal(BootstrapContext<ResourceDefinition> ctx, String name, int rank, int stability, int matter,
                              ResourceLocation catalyst, Ingredient product, String... inputTags) {
        register(ctx, name, new ResourceDefinition(inputs(product, inputTags), product, rank, stability, matter, catalyst, false,
                Optional.empty(), Optional.empty(), Optional.empty()));
    }

    private static void alloy(BootstrapContext<ResourceDefinition> ctx, String name, int rank, int stability, int matter,
                              ResourceLocation catalyst) {
        Ingredient ingot = tag("ingots/" + name);
        register(ctx, name, new ResourceDefinition(List.of(ingot), ingot, rank, stability, matter, catalyst, true, Optional.empty(),
                Optional.empty(), Optional.empty()));
    }

    /** La forme produite s'analyse toujours, puis les etiquettes donnees. */
    private static List<Ingredient> inputs(Ingredient product, String... inputTags) {
        List<Ingredient> out = new ArrayList<>();
        out.add(product);
        for (String path : inputTags) {
            out.add(tag(path));
        }
        return out;
    }

    private static Ingredient tag(String path) {
        return Ingredient.of(TagKey.<Item>create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path)));
    }

    private static void register(BootstrapContext<ResourceDefinition> ctx, String name, ResourceDefinition definition) {
        ctx.register(ResourceKey.create(FarmRegistries.RESOURCE, PikoFarm.id(name)), definition);
    }
}
