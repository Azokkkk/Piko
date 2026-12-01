package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import java.util.List;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Generation des minerais Piko (Overworld, Nether, End) et de la dimension Stellaria ({@link StellariaWorldGen}). */
public final class PikoWorldGen {
    public static final ResourceKey<ConfiguredFeature<?, ?>> STELLARITE_ORE_CONFIGURED = key(Registries.CONFIGURED_FEATURE, "stellarite_ore");
    public static final ResourceKey<ConfiguredFeature<?, ?>> NEBULA_ORE_CONFIGURED = key(Registries.CONFIGURED_FEATURE, "nebula_ore");
    public static final ResourceKey<PlacedFeature> STELLARITE_ORE_PLACED = key(Registries.PLACED_FEATURE, "stellarite_ore");
    public static final ResourceKey<PlacedFeature> NEBULA_ORE_PLACED = key(Registries.PLACED_FEATURE, "nebula_ore");
    public static final ResourceKey<BiomeModifier> ADD_ORES = key(NeoForgeRegistries.Keys.BIOME_MODIFIERS, "add_ores");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ORICHALCUM_ORE_CONFIGURED = key(Registries.CONFIGURED_FEATURE, "orichalcum_ore");
    public static final ResourceKey<ConfiguredFeature<?, ?>> ASTRALITE_ORE_CONFIGURED = key(Registries.CONFIGURED_FEATURE, "astralite_ore");
    public static final ResourceKey<PlacedFeature> ORICHALCUM_ORE_PLACED = key(Registries.PLACED_FEATURE, "orichalcum_ore");
    public static final ResourceKey<PlacedFeature> ASTRALITE_ORE_PLACED = key(Registries.PLACED_FEATURE, "astralite_ore");
    public static final ResourceKey<BiomeModifier> ADD_NETHER_ORES = key(NeoForgeRegistries.Keys.BIOME_MODIFIERS, "add_nether_ores");
    public static final ResourceKey<BiomeModifier> ADD_END_ORES = key(NeoForgeRegistries.Keys.BIOME_MODIFIERS, "add_end_ores");

    public static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.DIMENSION_TYPE, StellariaWorldGen::dimensionTypes)
            .add(Registries.CONFIGURED_FEATURE, PikoWorldGen::configuredFeatures)
            .add(Registries.PLACED_FEATURE, PikoWorldGen::placedFeatures)
            .add(Registries.BIOME, StellariaWorldGen::biomes)
            .add(Registries.STRUCTURE, StellariaWorldGen::structures)
            .add(Registries.STRUCTURE_SET, StellariaWorldGen::structureSets)
            .add(Registries.NOISE_SETTINGS, StellariaWorldGen::noiseSettings)
            .add(Registries.LEVEL_STEM, StellariaWorldGen::levelStems)
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, PikoWorldGen::biomeModifiers)
            .add(Registries.DAMAGE_TYPE, fr.piko.registry.PikoDamageTypes::bootstrap);

    private PikoWorldGen() {}

    private static void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        RuleTest stone = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
        RuleTest deepslate = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);

        context.register(STELLARITE_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(List.of(
                OreConfiguration.target(stone, PikoBlocks.STELLARITE_ORE.get().defaultBlockState()),
                OreConfiguration.target(deepslate, PikoBlocks.DEEPSLATE_STELLARITE_ORE.get().defaultBlockState())), 7)));
        context.register(NEBULA_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(List.of(
                OreConfiguration.target(deepslate, PikoBlocks.NEBULA_ORE.get().defaultBlockState())), 4, 0.5f)));
        // Orichalque dans la netherrack, astralite dans la pierre de l'End
        context.register(ORICHALCUM_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(List.of(
                OreConfiguration.target(new BlockMatchTest(Blocks.NETHERRACK), PikoBlocks.ORICHALCUM_ORE.get().defaultBlockState())), 4)));
        context.register(ASTRALITE_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(List.of(
                OreConfiguration.target(new BlockMatchTest(Blocks.END_STONE), PikoBlocks.ASTRALITE_ORE.get().defaultBlockState())), 3)));
        StellariaWorldGen.configuredFeatures(context);
    }

    private static void placedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> configured = context.lookup(Registries.CONFIGURED_FEATURE);

        context.register(STELLARITE_ORE_PLACED, new PlacedFeature(configured.getOrThrow(STELLARITE_ORE_CONFIGURED), List.of(
                CountPlacement.of(8), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(-48), VerticalAnchor.absolute(32)), BiomeFilter.biome())));
        context.register(NEBULA_ORE_PLACED, new PlacedFeature(configured.getOrThrow(NEBULA_ORE_CONFIGURED), List.of(
                CountPlacement.of(2), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(-32)), BiomeFilter.biome())));
        context.register(ORICHALCUM_ORE_PLACED, new PlacedFeature(configured.getOrThrow(ORICHALCUM_ORE_CONFIGURED), List.of(
                CountPlacement.of(10), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(8), VerticalAnchor.absolute(120)), BiomeFilter.biome())));
        context.register(ASTRALITE_ORE_PLACED, new PlacedFeature(configured.getOrThrow(ASTRALITE_ORE_CONFIGURED), List.of(
                CountPlacement.of(6), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.absolute(80)), BiomeFilter.biome())));
        StellariaWorldGen.placedFeatures(context);
    }

    private static void biomeModifiers(BootstrapContext<BiomeModifier> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);

        context.register(ADD_ORES, new BiomeModifiers.AddFeaturesBiomeModifier(
                biomes.getOrThrow(BiomeTags.IS_OVERWORLD),
                HolderSet.direct(placed.getOrThrow(STELLARITE_ORE_PLACED), placed.getOrThrow(NEBULA_ORE_PLACED)),
                GenerationStep.Decoration.UNDERGROUND_ORES));
        context.register(ADD_NETHER_ORES, new BiomeModifiers.AddFeaturesBiomeModifier(
                biomes.getOrThrow(BiomeTags.IS_NETHER), HolderSet.direct(placed.getOrThrow(ORICHALCUM_ORE_PLACED)),
                GenerationStep.Decoration.UNDERGROUND_ORES));
        context.register(ADD_END_ORES, new BiomeModifiers.AddFeaturesBiomeModifier(
                biomes.getOrThrow(BiomeTags.IS_END), HolderSet.direct(placed.getOrThrow(ASTRALITE_ORE_PLACED)),
                GenerationStep.Decoration.UNDERGROUND_ORES));
    }

    private static <T> ResourceKey<T> key(ResourceKey<? extends net.minecraft.core.Registry<T>> registry, String name) {
        return ResourceKey.create(registry, Piko.id(name));
    }
}
