package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoParticles;
import fr.piko.registry.PikoSounds;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaCreatures;
import fr.piko.registry.StellariaMonsters;
import fr.piko.registry.StellariaWoods;
import fr.piko.stellaria.AbyssStructure;
import fr.piko.stellaria.AuroraVinesBlock;
import fr.piko.stellaria.CrownStructure;
import fr.piko.stellaria.DialStructure;
import fr.piko.stellaria.FruitLeavesBlock;
import fr.piko.stellaria.HangingDecorator;
import fr.piko.stellaria.MoonberryVinesBlock;
import fr.piko.stellaria.WellStructure;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.SanctuaryStructure;
import fr.piko.stellaria.StellariaBiomes;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.stellaria.StellariaStructures;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.core.HolderSet;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import java.util.List;
import java.util.stream.Stream;
import java.util.OptionalLong;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.features.FeatureUtils;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.sounds.Music;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.util.valueproviders.WeightedListInt;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.AmbientAdditionsSettings;
import net.minecraft.world.level.biome.AmbientParticleSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.featuresize.TwoLayersFeatureSize;
import net.minecraft.world.level.levelgen.feature.foliageplacers.BlobFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.CherryFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FancyFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.MegaJungleFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.WeightedStateProvider;
import net.minecraft.world.level.levelgen.feature.trunkplacers.CherryTrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.MegaJungleTrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.StraightTrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.ForkingTrunkPlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.RandomSpreadFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.SpruceFoliagePlacer;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RandomOffsetPlacement;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Stellaria : type de dimension, iles flottantes (le routeur de bruit « iles flottantes » de Minecraft), dix biomes
 * pastel et leur decoration. Appele par {@link PikoWorldGen}.
 */
final class StellariaWorldGen {
    static final ResourceKey<ConfiguredFeature<?, ?>> COMET_FLOWERS = configured("comet_flowers");
    static final ResourceKey<ConfiguredFeature<?, ?>> SKY_CRYSTALS = configured("sky_crystals");
    static final ResourceKey<ConfiguredFeature<?, ?>> CELESTIUM_ORE = configured("celestium_ore");
    static final ResourceKey<ConfiguredFeature<?, ?>> AURORITE_ORE = configured("aurorite_ore");
    static final ResourceKey<ConfiguredFeature<?, ?>> ABYSSITE_ORE = configured("abyssite_ore");
    static final ResourceKey<ConfiguredFeature<?, ?>> OBSERVATORY = configured("observatory");
    static final ResourceKey<ConfiguredFeature<?, ?>> WRECK = configured("starship_wreck");
    static final ResourceKey<ConfiguredFeature<?, ?>> OUTPOST = configured("merchant_outpost");
    static final ResourceKey<ConfiguredFeature<?, ?>> ASTEROID = configured("asteroid");
    static final ResourceKey<ConfiguredFeature<?, ?>> UNDERSIDE = configured("island_underside");
    static final ResourceKey<ConfiguredFeature<?, ?>> STAR_GRASS = configured("star_grass");
    static final ResourceKey<ConfiguredFeature<?, ?>> NEBULA_FERN_PATCH = configured("nebula_fern");
    static final ResourceKey<ConfiguredFeature<?, ?>> MOON_BLOOMS = configured("moon_blooms");
    static final ResourceKey<PlacedFeature> GROVE_TREES = placed("grove_trees");
    static final ResourceKey<PlacedFeature> MEADOW_TREES = placed("meadow_trees");
    static final ResourceKey<PlacedFeature> MEADOW_FLOWERS = placed("meadow_flowers");
    static final ResourceKey<PlacedFeature> GROVE_FLOWERS = placed("grove_flowers");
    static final ResourceKey<PlacedFeature> FIELD_CRYSTALS = placed("field_crystals");
    static final ResourceKey<PlacedFeature> SCATTERED_CRYSTALS = placed("scattered_crystals");
    static final ResourceKey<PlacedFeature> CELESTIUM_ORE_PLACED = placed("celestium_ore");
    static final ResourceKey<PlacedFeature> AURORITE_ORE_PLACED = placed("aurorite_ore");
    static final ResourceKey<PlacedFeature> ABYSSITE_ORE_PLACED = placed("abyssite_ore");
    static final ResourceKey<PlacedFeature> OBSERVATORY_PLACED = placed("observatory");
    static final ResourceKey<PlacedFeature> WRECK_PLACED = placed("starship_wreck");
    static final ResourceKey<PlacedFeature> OUTPOST_PLACED = placed("merchant_outpost");
    static final ResourceKey<PlacedFeature> ASTEROIDS = placed("asteroids");
    static final ResourceKey<PlacedFeature> UNDERSIDES = placed("island_undersides");
    static final ResourceKey<PlacedFeature> MEADOW_GRASS = placed("meadow_star_grass");
    static final ResourceKey<PlacedFeature> GROVE_GRASS = placed("grove_star_grass");
    static final ResourceKey<PlacedFeature> MEADOW_BLOOMS = placed("meadow_moon_blooms");
    static final ResourceKey<PlacedFeature> GROVE_BLOOMS = placed("grove_moon_blooms");
    static final ResourceKey<PlacedFeature> LUNAR_BLOOMS = placed("lunar_moon_blooms");
    static final ResourceKey<ConfiguredFeature<?, ?>> SILVERLEAF_PATCH = configured("silverleaf");
    static final ResourceKey<PlacedFeature> SILVERLEAF_GRASS = placed("silverleaf");
    static final ResourceKey<PlacedFeature> MOONWILLOW_TREES = placed("moonwillow_trees");
    static final ResourceKey<PlacedFeature> NEBULWOOD_TREES = placed("nebulwood_trees");
    static final ResourceKey<PlacedFeature> NEBULA_FERNS = placed("nebula_ferns");
    static final ResourceKey<ConfiguredFeature<?, ?>> SUNPETAL_PATCH = configured("sunpetals");
    static final ResourceKey<PlacedFeature> SUNWOOD_TREES = placed("sunwood_trees");
    static final ResourceKey<PlacedFeature> SUN_PETALS = placed("sun_petals");
    static final ResourceKey<ConfiguredFeature<?, ?>> SHADE_SHROOM_PATCH = configured("shade_shrooms");
    static final ResourceKey<ConfiguredFeature<?, ?>> FROST_FERN_PATCH = configured("frost_ferns");
    static final ResourceKey<ConfiguredFeature<?, ?>> CINDER_TWIG_PATCH = configured("cinder_twigs");
    static final ResourceKey<ConfiguredFeature<?, ?>> CHARRED_TREE = configured("charred_tree");
    static final ResourceKey<ConfiguredFeature<?, ?>> SKY_CORAL = configured("sky_coral");
    static final ResourceKey<ConfiguredFeature<?, ?>> SKY_ANEMONE_PATCH = configured("sky_anemones");
    static final ResourceKey<ConfiguredFeature<?, ?>> STAR_ICE_SPIKE = configured("star_ice_spike");
    static final ResourceKey<ConfiguredFeature<?, ?>> CRATER = configured("crater");
    static final ResourceKey<PlacedFeature> SHADEWOOD_TREES = placed("shadewood_trees");
    static final ResourceKey<PlacedFeature> SHADE_SHROOMS = placed("shade_shrooms");
    static final ResourceKey<PlacedFeature> FROSTPINE_TREES = placed("frostpine_trees");
    static final ResourceKey<PlacedFeature> FROST_FERNS = placed("frost_ferns");
    static final ResourceKey<PlacedFeature> CHARRED_TREES = placed("charred_trees");
    static final ResourceKey<PlacedFeature> CINDER_TWIGS = placed("cinder_twigs");
    static final ResourceKey<PlacedFeature> SKY_CORALS = placed("sky_corals");
    static final ResourceKey<PlacedFeature> SKY_ANEMONES = placed("sky_anemones");
    static final ResourceKey<PlacedFeature> STAR_ICE_SPIKES = placed("star_ice_spikes");
    static final ResourceKey<PlacedFeature> CRATERS = placed("craters");

    private StellariaWorldGen() {}

    static void dimensionTypes(BootstrapContext<DimensionType> context) {
        // Midi eternel (pour la lumiere), le ciel etoile est dessine par StellariaSkyEffects ; lumiere ambiante forte :
        // meme le dessous des iles reste clair, l'ambiance est joyeuse
        context.register(Stellaria.TYPE, new DimensionType(OptionalLong.of(6000), true, false, false, false, 1, true, false,
                0, 256, 256, BlockTags.INFINIBURN_OVERWORLD, Stellaria.EFFECTS, 0.4f,
                new DimensionType.MonsterSettings(false, false, ConstantInt.of(0), 0)));
    }

    static void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        // Arbre d'astre : la silhouette du cerisier, tronc bleu nuit et feuilles d'aurore lumineuses
        context.register(StellariaFeatures.STARWOOD_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(PikoBlocks.STARWOOD_LOG.get()),
                new CherryTrunkPlacer(7, 1, 0, new WeightedListInt(SimpleWeightedRandomList.<IntProvider>builder()
                        .add(ConstantInt.of(1), 1).add(ConstantInt.of(2), 1).add(ConstantInt.of(3), 1).build()),
                        UniformInt.of(2, 4), UniformInt.of(-4, -3), UniformInt.of(-1, 0)),
                BlockStateProvider.simple(PikoBlocks.AURORA_LEAVES.get()),
                new CherryFoliagePlacer(ConstantInt.of(4), ConstantInt.of(0), ConstantInt.of(5), 0.25f, 0.5f, 0.1666f, 0.3333f),
                new TwoLayersFeatureSize(1, 0, 2)).dirt(BlockStateProvider.simple(PikoBlocks.ASTRAL_STONE.get())).ignoreVines().build()));
        // Saule lunaire : haut tronc droit argente (7 ou 8 buches, dont les 2 du haut dans la couronne), couronne ronde lilas de 4 etages
        // (5, 7, 7 puis 5 de large), rideaux de feuilles et lunebaies en frange exterieure seulement (rien a 1 bloc du tronc), 2 blocs au
        // plus : au moins 3 buches restent nues sous la couronne
        BlockStateProvider willowLeaves = BlockStateProvider.simple(StellariaWoods.MOONWILLOW.leaves().get());
        context.register(StellariaFeatures.MOONWILLOW_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(StellariaWoods.MOONWILLOW.log().get()),
                new StraightTrunkPlacer(7, 1, 0),
                willowLeaves,
                new FancyFoliagePlacer(ConstantInt.of(3), ConstantInt.of(1), 3),
                new TwoLayersFeatureSize(1, 0, 1)).decorators(List.of(
                        new HangingDecorator(willowLeaves, willowLeaves, 0.5f, 2, 1),
                        // les lianes du monde ont fini de pousser (age 25) : leurs baies ne reviennent qu'a l'engrais
                        new HangingDecorator(halfWithBerries(StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get().defaultBlockState()),
                                halfWithBerries(StellariaBiomeBlocks.MOONBERRY_VINES.get().defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 25)),
                                0.15f, 2, 1)))
                .ignoreVines().build()));
        // Nebulier : geant 2 x 2 (14 a 24 blocs de tronc), couronne rose et violette a la jungle geante ; sous la couronne, des lianes
        // nebuleuses lumineuses (1 feuille sur 4 qui donne sur l'air, jusqu'a 4 blocs), hors des feuilles voisines du tronc
        BlockStateProvider nebulaLeaves = BlockStateProvider.simple(StellariaWoods.NEBULWOOD.leaves().get());
        context.register(StellariaFeatures.NEBULWOOD_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(StellariaWoods.NEBULWOOD.log().get()),
                new MegaJungleTrunkPlacer(14, 4, 6),
                nebulaLeaves,
                new MegaJungleFoliagePlacer(ConstantInt.of(2), ConstantInt.of(0), 3),
                new TwoLayersFeatureSize(1, 1, 2)).decorators(List.of(
                        new HangingDecorator(BlockStateProvider.simple(StellariaBiomeBlocks.NEBULA_VINES.get().defaultBlockState().setValue(AuroraVinesBlock.TIP, false)),
                                BlockStateProvider.simple(StellariaBiomeBlocks.NEBULA_VINES.get().defaultBlockState().setValue(AuroraVinesBlock.TIP, true)),
                                0.25f, 4, 1)))
                // le pied du tronc reste de l'herbe de nebuleuse (et non de la terre)
                .dirt(BlockStateProvider.simple(StellariaBiomeBlocks.NEBULA_GRASS.get())).ignoreVines().build()));
        // Arbre solaire : petit et rond (tronc de 5 ou 6 buches dont 2 a 3 visibles sous la couronne, couronne de rayon 2 sur 3 etages), feuilles dorees dont 15 % portent un fruit mur (les autres n'en portent jamais) ;
        // les feuilles de la generation ne sont pas persistantes : seuls les fruits cueillis repoussent
        BlockState sunLeaves = StellariaWoods.SUNWOOD.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
        context.register(StellariaFeatures.SUNWOOD_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(StellariaWoods.SUNWOOD.log().get()),
                new StraightTrunkPlacer(5, 1, 0),
                new WeightedStateProvider(SimpleWeightedRandomList.<BlockState>builder().add(sunLeaves.setValue(FruitLeavesBlock.FRUIT, FruitLeavesBlock.Fruit.NONE), 85)
                        .add(sunLeaves.setValue(FruitLeavesBlock.FRUIT, FruitLeavesBlock.Fruit.RIPE), 15).build()),
                new BlobFoliagePlacer(ConstantInt.of(2), ConstantInt.of(0), 2),
                new TwoLayersFeatureSize(1, 0, 1)).dirt(BlockStateProvider.simple(StellariaBiomeBlocks.SUNLIT_GRASS.get())).ignoreVines().build()));
        // Bois d'ombre : tronc noir tordu qui se fourche comme celui de l'acacia (5 a 9 buches, deux branches), un nuage violet tres sombre
        // au bout de chacune : le tronc nu et ses veines restent visibles dessous ; le pied reste de la terre du neant
        context.register(StellariaFeatures.SHADEWOOD_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(StellariaWoods.SHADEWOOD.log().get()),
                new ForkingTrunkPlacer(5, 2, 2),
                BlockStateProvider.simple(StellariaWoods.SHADEWOOD.leaves().get()),
                new RandomSpreadFoliagePlacer(ConstantInt.of(3), ConstantInt.of(0), ConstantInt.of(2), 70),
                new TwoLayersFeatureSize(1, 0, 2)).dirt(BlockStateProvider.simple(StellariaBiomeBlocks.VOID_SOIL.get())).ignoreVines().build()));
        // Pin givre : silhouette de sapin (tronc droit de 6 a 9, aiguilles en cones empiles) ; le pied reste de la neige d'etoile
        context.register(StellariaFeatures.FROSTPINE_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(StellariaWoods.FROSTPINE.log().get()),
                new StraightTrunkPlacer(6, 3, 0),
                BlockStateProvider.simple(StellariaWoods.FROSTPINE.leaves().get()),
                new SpruceFoliagePlacer(UniformInt.of(2, 3), UniformInt.of(0, 2), UniformInt.of(1, 2)),
                new TwoLayersFeatureSize(2, 0, 2)).dirt(BlockStateProvider.simple(StellariaBiomeBlocks.STAR_SNOW.get())).ignoreVines().build()));
        // Arbre calcine : tout est dans le code (ne se pose que sur la cendre)
        context.register(CHARRED_TREE, new ConfiguredFeature<>(StellariaFeatures.CHARRED_TREE.get(), NoneFeatureConfiguration.INSTANCE));
        // Plantes des biomes sombres : de petites taches, plus clairsemees que les fleurs de comete (48 essais) ; chaque plante ne se pose
        // que sur son sol (la pose verifie qu'elle tient)
        context.register(SHADE_SHROOM_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(12,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.SHADE_SHROOM.get()))))));
        context.register(FROST_FERN_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(24,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.FROST_FERN.get()))))));
        context.register(CINDER_TWIG_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(16,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.CINDER_TWIG.get()))))));
        // Reliefs : coraux geants, pics de glace d'etoile, craters (elements de code) ; anemones celestes : une tache de 12 essais
        // seulement (elles luisent : moins fournies que les petales-soleil, 16 essais, et les fleurs de comete, 48)
        context.register(SKY_CORAL, new ConfiguredFeature<>(StellariaFeatures.SKY_CORAL.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(STAR_ICE_SPIKE, new ConfiguredFeature<>(StellariaFeatures.STAR_ICE_SPIKE.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(CRATER, new ConfiguredFeature<>(StellariaFeatures.CRATER.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(SKY_ANEMONE_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(12,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.SKY_ANEMONE.get()))))));
        // Petales-soleil : une petite tache de fleurs, moins fournie que les fleurs de comete (16 essais contre 48)
        context.register(SUNPETAL_PATCH, new ConfiguredFeature<>(Feature.FLOWER, FeatureUtils.simpleRandomPatchConfiguration(16,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.SUNPETAL.get()))))));
        context.register(NEBULA_FERN_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(40,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.NEBULA_FERN.get()))))));
        context.register(COMET_FLOWERS, new ConfiguredFeature<>(Feature.FLOWER, FeatureUtils.simpleRandomPatchConfiguration(48,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(PikoBlocks.COMET_FLOWER.get()))))));
        context.register(SKY_CRYSTALS, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(16,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(PikoBlocks.SKY_CRYSTAL.get()))))));
        context.register(CELESTIUM_ORE, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(new BlockMatchTest(PikoBlocks.ASTRAL_STONE.get()),
                PikoBlocks.CELESTIUM_ORE.get().defaultBlockState(), 6)));
        // Aurorite : de petits filons de 4 blocs, dans la pierre astrale comme le celestium
        context.register(AURORITE_ORE, new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(new BlockMatchTest(PikoBlocks.ASTRAL_STONE.get()),
                PikoBlocks.AURORITE_ORE.get().defaultBlockState(), 4)));
        // Abyssite : des grappes au plafond des iles qui donnent sur le vide, que l'element de code cherche lui-meme
        context.register(ABYSSITE_ORE, new ConfiguredFeature<>(StellariaFeatures.ABYSSITE.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(OBSERVATORY, new ConfiguredFeature<>(StellariaFeatures.OBSERVATORY.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(WRECK, new ConfiguredFeature<>(StellariaFeatures.WRECK.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(OUTPOST, new ConfiguredFeature<>(StellariaFeatures.OUTPOST.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(ASTEROID, new ConfiguredFeature<>(StellariaFeatures.ASTEROID.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(UNDERSIDE, new ConfiguredFeature<>(StellariaFeatures.UNDERSIDE.get(), NoneFeatureConfiguration.INSTANCE));
        context.register(STAR_GRASS, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(40,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(PikoBlocks.STAR_GRASS.get()))))));
        context.register(SILVERLEAF_PATCH, new ConfiguredFeature<>(Feature.RANDOM_PATCH, FeatureUtils.simpleRandomPatchConfiguration(40,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(StellariaBiomeBlocks.SILVERLEAF.get()))))));
        context.register(MOON_BLOOMS, new ConfiguredFeature<>(Feature.FLOWER, FeatureUtils.simpleRandomPatchConfiguration(24,
                PlacementUtils.onlyWhenEmpty(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(
                        BlockStateProvider.simple(PikoBlocks.MOON_BLOOM.get()))))));
    }

    /** La liane avec ou sans baies, une fois sur deux. */
    private static BlockStateProvider halfWithBerries(BlockState vine) {
        return new WeightedStateProvider(SimpleWeightedRandomList.<BlockState>builder().add(vine.setValue(MoonberryVinesBlock.BERRIES, false), 1)
                .add(vine.setValue(MoonberryVinesBlock.BERRIES, true), 1).build());
    }

    static void placedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> configured = context.lookup(Registries.CONFIGURED_FEATURE);
        Holder<ConfiguredFeature<?, ?>> tree = configured.getOrThrow(StellariaFeatures.STARWOOD_TREE);
        PlacementModifier onGrass = PlacementUtils.filteredByBlockSurvival(PikoBlocks.STARWOOD_SAPLING.get());
        // Sur chaque etage d'iles, pas seulement la plus haute
        context.register(GROVE_TREES, new PlacedFeature(tree, List.of(CountOnEveryLayerPlacement.of(3), onGrass, BiomeFilter.biome())));
        context.register(MEADOW_TREES, new PlacedFeature(tree, List.of(RarityFilter.onAverageOnceEvery(3), CountOnEveryLayerPlacement.of(1),
                onGrass, BiomeFilter.biome())));
        Holder<ConfiguredFeature<?, ?>> flowers = configured.getOrThrow(COMET_FLOWERS);
        context.register(MEADOW_FLOWERS, new PlacedFeature(flowers, List.of(CountOnEveryLayerPlacement.of(2), BiomeFilter.biome())));
        context.register(GROVE_FLOWERS, new PlacedFeature(flowers, List.of(RarityFilter.onAverageOnceEvery(2), CountOnEveryLayerPlacement.of(1),
                BiomeFilter.biome())));
        Holder<ConfiguredFeature<?, ?>> crystals = configured.getOrThrow(SKY_CRYSTALS);
        context.register(FIELD_CRYSTALS, new PlacedFeature(crystals, List.of(CountOnEveryLayerPlacement.of(3), BiomeFilter.biome())));
        context.register(SCATTERED_CRYSTALS, new PlacedFeature(crystals, List.of(RarityFilter.onAverageOnceEvery(4),
                CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(CELESTIUM_ORE_PLACED, new PlacedFeature(configured.getOrThrow(CELESTIUM_ORE), List.of(CountPlacement.of(14),
                InSquarePlacement.spread(), HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.absolute(255)),
                BiomeFilter.biome())));
        // Sur chaque etage d'iles, 1 a 4 blocs sous la surface : le filon se trouve en creusant juste sous l'herbe, pas dans le vide
        context.register(AURORITE_ORE_PLACED, new PlacedFeature(configured.getOrThrow(AURORITE_ORE), List.of(CountOnEveryLayerPlacement.of(3),
                RandomOffsetPlacement.vertical(UniformInt.of(-4, -1)), BiomeFilter.biome())));
        // Un seul essai par troncon, sans autre filtre que le biome : les plafonds, il les trouve dans ses colonnes
        context.register(ABYSSITE_ORE_PLACED, new PlacedFeature(configured.getOrThrow(ABYSSITE_ORE), List.of(BiomeFilter.biome())));
        // Batiments rares : on les decouvre en explorant, ils ne se suivent pas d'ile en ile
        context.register(OBSERVATORY_PLACED, new PlacedFeature(configured.getOrThrow(OBSERVATORY), List.of(RarityFilter.onAverageOnceEvery(80),
                InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome())));
        context.register(WRECK_PLACED, new PlacedFeature(configured.getOrThrow(WRECK), List.of(RarityFilter.onAverageOnceEvery(110),
                InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome())));
        context.register(OUTPOST_PLACED, new PlacedFeature(configured.getOrThrow(OUTPOST), List.of(RarityFilter.onAverageOnceEvery(100),
                InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome())));
        // Asteroides entre les iles (la plupart des essais tombent dans une ile et sont abandonnes)
        context.register(ASTEROIDS, new PlacedFeature(configured.getOrThrow(ASTEROID), List.of(CountPlacement.of(2), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(40), VerticalAnchor.absolute(235)), BiomeFilter.biome())));
        context.register(UNDERSIDES, new PlacedFeature(configured.getOrThrow(UNDERSIDE), List.of(InSquarePlacement.spread(),
                BiomeFilter.biome())));
        Holder<ConfiguredFeature<?, ?>> grass = configured.getOrThrow(STAR_GRASS);
        context.register(MEADOW_GRASS, new PlacedFeature(grass, List.of(CountOnEveryLayerPlacement.of(4), BiomeFilter.biome())));
        context.register(GROVE_GRASS, new PlacedFeature(grass, List.of(CountOnEveryLayerPlacement.of(2), BiomeFilter.biome())));
        Holder<ConfiguredFeature<?, ?>> blooms = configured.getOrThrow(MOON_BLOOMS);
        context.register(MEADOW_BLOOMS, new PlacedFeature(blooms, List.of(RarityFilter.onAverageOnceEvery(3), CountOnEveryLayerPlacement.of(1),
                BiomeFilter.biome())));
        context.register(GROVE_BLOOMS, new PlacedFeature(blooms, List.of(CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        // Jardins lunaires : beaucoup de fleurs de lune (2 par etage d'iles) et l'herbe argentee, un peu moins dense que l'herbe d'etoiles des prairies (3 par etage contre 4)
        context.register(LUNAR_BLOOMS, new PlacedFeature(blooms, List.of(CountOnEveryLayerPlacement.of(2), BiomeFilter.biome())));
        context.register(SILVERLEAF_GRASS, new PlacedFeature(configured.getOrThrow(SILVERLEAF_PATCH), List.of(CountOnEveryLayerPlacement.of(3),
                BiomeFilter.biome())));
        // Saules lunaires : 2 par etage d'iles, la ou leur pousse tiendrait (herbe lunaire, pas sur le sable ni la pierre nue)
        context.register(MOONWILLOW_TREES, new PlacedFeature(configured.getOrThrow(StellariaFeatures.MOONWILLOW_TREE), List.of(
                CountOnEveryLayerPlacement.of(2), PlacementUtils.filteredByBlockSurvival(StellariaWoods.MOONWILLOW.sapling().get()),
                BiomeFilter.biome())));
        // Nebuliers : 1 par etage d'iles, la ou leur pousse tiendrait ; fougeres : 2 grappes de 40 par etage
        context.register(NEBULWOOD_TREES, new PlacedFeature(configured.getOrThrow(StellariaFeatures.NEBULWOOD_TREE), List.of(
                CountOnEveryLayerPlacement.of(1), PlacementUtils.filteredByBlockSurvival(StellariaWoods.NEBULWOOD.sapling().get()),
                BiomeFilter.biome())));
        context.register(NEBULA_FERNS, new PlacedFeature(configured.getOrThrow(NEBULA_FERN_PATCH), List.of(
                CountOnEveryLayerPlacement.of(2), BiomeFilter.biome())));
        // Arbres solaires : 3 par etage d'iles, la ou leur pousse tiendrait ; petales : une tache sur deux par etage, pas de lumiere
        context.register(SUNWOOD_TREES, new PlacedFeature(configured.getOrThrow(StellariaFeatures.SUNWOOD_TREE), List.of(
                CountOnEveryLayerPlacement.of(3), PlacementUtils.filteredByBlockSurvival(StellariaWoods.SUNWOOD.sapling().get()),
                BiomeFilter.biome())));
        context.register(SUN_PETALS, new PlacedFeature(configured.getOrThrow(SUNPETAL_PATCH), List.of(
                RarityFilter.onAverageOnceEvery(2), CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        contrastPlacedFeatures(context, configured);
    }

    /**
     * Les biomes sombres : 2 arbres d'ombre et 2 pins givres par etage d'iles (la ou leur pousse tiendrait), 1 arbre calcine par etage
     * (l'arbre verifie lui-meme la cendre) ; champignons lumineux une tache sur deux par etage (12 essais, sous les petales et les
     * fleurs), fougeres et brindilles une tache par etage.
     */
    private static void contrastPlacedFeatures(BootstrapContext<PlacedFeature> context, HolderGetter<ConfiguredFeature<?, ?>> configured) {
        context.register(SHADEWOOD_TREES, new PlacedFeature(configured.getOrThrow(StellariaFeatures.SHADEWOOD_TREE), List.of(
                CountOnEveryLayerPlacement.of(2), PlacementUtils.filteredByBlockSurvival(StellariaWoods.SHADEWOOD.sapling().get()),
                BiomeFilter.biome())));
        context.register(SHADE_SHROOMS, new PlacedFeature(configured.getOrThrow(SHADE_SHROOM_PATCH), List.of(
                RarityFilter.onAverageOnceEvery(2), CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(FROSTPINE_TREES, new PlacedFeature(configured.getOrThrow(StellariaFeatures.FROSTPINE_TREE), List.of(
                CountOnEveryLayerPlacement.of(2), PlacementUtils.filteredByBlockSurvival(StellariaWoods.FROSTPINE.sapling().get()),
                BiomeFilter.biome())));
        context.register(FROST_FERNS, new PlacedFeature(configured.getOrThrow(FROST_FERN_PATCH), List.of(
                CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(CHARRED_TREES, new PlacedFeature(configured.getOrThrow(CHARRED_TREE), List.of(
                CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(CINDER_TWIGS, new PlacedFeature(configured.getOrThrow(CINDER_TWIG_PATCH), List.of(
                CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        // Reliefs. Coraux : 3 essais par etage d'iles (l'element verifie le sable) ; anemones : une tache sur deux par etage ;
        // pics : 1 essai par etage (l'element verifie la neige ou la glace) ; cratere : une chance sur 3 par troncon, en tout (pas par
        // etage), cherche comme les batiments rares : sur la surface du dessus (l'element verifie la cendre et l'epaisseur)
        context.register(SKY_CORALS, new PlacedFeature(configured.getOrThrow(SKY_CORAL), List.of(
                CountOnEveryLayerPlacement.of(3), BiomeFilter.biome())));
        context.register(SKY_ANEMONES, new PlacedFeature(configured.getOrThrow(SKY_ANEMONE_PATCH), List.of(
                RarityFilter.onAverageOnceEvery(2), CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(STAR_ICE_SPIKES, new PlacedFeature(configured.getOrThrow(STAR_ICE_SPIKE), List.of(
                CountOnEveryLayerPlacement.of(1), BiomeFilter.biome())));
        context.register(CRATERS, new PlacedFeature(configured.getOrThrow(CRATER), List.of(RarityFilter.onAverageOnceEvery(3),
                InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome())));
    }

    static void biomes(BootstrapContext<Biome> context) {
        // Chaque biome ne declare que l'ENSEMBLE de ses decorations vegetales : biome() les range dans l'ordre unique de
        // StellariaBiomes.VEGETATION_ORDER, donc Minecraft ne peut jamais trouver de cycle d'ordre entre les biomes.
        context.register(StellariaBiomes.STELLAR_MEADOWS, biome(context, PikoSounds.MUSIC_STELLARIA, 0x9C8CFF, 0xF2B8FF, 0.002f,
                List.of(MEADOW_TREES, MEADOW_FLOWERS, MEADOW_GRASS, MEADOW_BLOOMS, SCATTERED_CRYSTALS, UNDERSIDES), Reliefs.NONE, 10, 15, Fauna.SHEEP.and(Fauna.CHICKEN)));
        context.register(StellariaBiomes.CRYSTAL_FIELDS, biome(context, PikoSounds.MUSIC_STELLARIA, 0x7FA8FF, 0xB8E8FF, 0.003f,
                List.of(FIELD_CRYSTALS, UNDERSIDES), Reliefs.NONE, 4, 45, Fauna.NONE));
        context.register(StellariaBiomes.AURORA_GROVE, biome(context, PikoSounds.MUSIC_STELLARIA, 0x8F7FFF, 0xFFC8E8, 0.005f,
                List.of(GROVE_TREES, GROVE_FLOWERS, GROVE_GRASS, GROVE_BLOOMS, SCATTERED_CRYSTALS, UNDERSIDES), Reliefs.NONE, 14, 10, Fauna.COW));

        // Les sept nouveaux : le decor des prairies sans les arbres (les arbres viennent avec leurs taches)
        List<ResourceKey<PlacedFeature>> bare = List.of(MEADOW_FLOWERS, MEADOW_GRASS, MEADOW_BLOOMS, SCATTERED_CRYSTALS, UNDERSIDES);
        // Jardins lunaires : les fleurs de lune en abondance remplacent le semis des prairies, et l'herbe argentee s'ajoute
        List<ResourceKey<PlacedFeature>> gardens = List.of(MEADOW_FLOWERS, MEADOW_GRASS, LUNAR_BLOOMS, SCATTERED_CRYSTALS, UNDERSIDES,
                MOONWILLOW_TREES, SILVERLEAF_GRASS);
        context.register(StellariaBiomes.LUNAR_GARDENS, biome(context, PikoSounds.MUSIC_LUNAR_GARDENS, 0x3A3F8C, 0xC8B8F0, 0.003f, gardens, Reliefs.NONE, 10, 15, Fauna.SHEEP));
        context.register(StellariaBiomes.NEBULA_WOODS, biome(context, PikoSounds.MUSIC_NEBULA_WOODS, 0x8A4FC8, 0xF0A8D8, 0.004f, with(with(bare, NEBULWOOD_TREES), NEBULA_FERNS), Reliefs.NONE, 12, 10, Fauna.COW));
        context.register(StellariaBiomes.SUNFRUIT_ORCHARDS, biome(context, PikoSounds.MUSIC_SUNFRUIT_ORCHARDS, 0xF0B890, 0xF5D890, 0.002f, with(with(bare, SUNWOOD_TREES), SUN_PETALS), Reliefs.NONE, 10, 15, Fauna.CHICKEN));
        context.register(StellariaBiomes.SKY_REEFS, biome(context, PikoSounds.MUSIC_SKY_REEFS, 0x3FA8A0, 0x88E0D8, 0.003f, with(with(bare, SKY_CORALS), SKY_ANEMONES), Reliefs.NONE, 16, 10, Fauna.CLOUDFISH));
        context.register(StellariaBiomes.VOID_THICKET, biome(context, PikoSounds.MUSIC_VOID_THICKET, 0x140C24, 0x3A2050, net.minecraft.core.particles.ParticleTypes.ASH, 0.02f, with(with(bare, SHADEWOOD_TREES), SHADE_SHROOMS), Reliefs.NONE, 4, 15, Fauna.PROWLER));
        context.register(StellariaBiomes.STARFROST_WASTES, biome(context, PikoSounds.MUSIC_STARFROST_WASTES, 0xB8D4F0, 0xE0ECF8, net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, 0.01f, with(with(bare, FROSTPINE_TREES), FROST_FERNS),
                new Reliefs(List.of(), List.of(STAR_ICE_SPIKES)), 6, 15, Fauna.SPECTRE));
        context.register(StellariaBiomes.ASHEN_HEATH, biome(context, PikoSounds.MUSIC_ASHEN_HEATH, 0x8A6A58, 0x9A8A80, net.minecraft.core.particles.ParticleTypes.WHITE_ASH, 0.02f, with(with(bare, CHARRED_TREES), CINDER_TWIGS),
                new Reliefs(List.of(CRATERS), List.of()), 4, 30, Fauna.GOLEM));
    }

    private static List<ResourceKey<PlacedFeature>> with(List<ResourceKey<PlacedFeature>> decoration, ResourceKey<PlacedFeature> extra) {
        List<ResourceKey<PlacedFeature>> all = new ArrayList<>(decoration);
        all.add(extra);
        return all;
    }

    /** Reliefs d'un biome, a leur etape de generation : modifications locales (avant la vegetation) et structures de surface. */
    private record Reliefs(List<ResourceKey<PlacedFeature>> localModifications, List<ResourceKey<PlacedFeature>> surfaceStructures) {
        static final Reliefs NONE = new Reliefs(List.of(), List.of());
    }

    /**
     * La faune propre a un biome, en plus de la meduse, de la meteorite et du lapin lunaire que tous partagent : les animaux de pres
     * (CREATURE), ceux de l'air ou de l'eau (AMBIENT) et les monstres (MONSTER, en plus des meteorites).
     */
    record Fauna(List<MobSpawnSettings.SpawnerData> creatures, List<MobSpawnSettings.SpawnerData> ambient, List<MobSpawnSettings.SpawnerData> monsters) {
        Fauna(List<MobSpawnSettings.SpawnerData> creatures, List<MobSpawnSettings.SpawnerData> ambient) {
            this(creatures, ambient, List.of());
        }

        /** Les deux faunes ensemble : les apparitions de l'une puis celles de l'autre (prairie : moutons et poules). */
        Fauna and(Fauna other) {
            return new Fauna(Stream.concat(creatures.stream(), other.creatures.stream()).toList(),
                    Stream.concat(ambient.stream(), other.ambient.stream()).toList(),
                    Stream.concat(monsters.stream(), other.monsters.stream()).toList());
        }

        static final Fauna NONE = new Fauna(List.of(), List.of(), List.of());
        /** Taillis du vide : des rodeurs du neant, rares et seuls ou par deux. */
        static final Fauna PROWLER = new Fauna(List.of(), List.of(), List.of(new MobSpawnSettings.SpawnerData(StellariaMonsters.VOID_PROWLER.get(), 8, 1, 2)));
        /** Friches de givre d'etoile : des spectres de givre, rares et seuls ou par deux. */
        static final Fauna SPECTRE = new Fauna(List.of(), List.of(), List.of(new MobSpawnSettings.SpawnerData(StellariaMonsters.FROST_SPECTRE.get(), 8, 1, 2)));
        /** Lande cendree : des golems de scorie, rares et toujours seuls (les meteorites y gardent leur poids de 30). */
        static final Fauna GOLEM = new Fauna(List.of(), List.of(), List.of(new MobSpawnSettings.SpawnerData(StellariaMonsters.SCORIA_GOLEM.get(), 6, 1, 1)));
        /** Prairie stellaire et jardins lunaires : des troupeaux de moutons nebuleux. */
        static final Fauna SHEEP = new Fauna(List.of(new MobSpawnSettings.SpawnerData(StellariaCreatures.NEBULA_SHEEP.get(), 12, 2, 4)), List.of());
        /** Vergers solaires et prairie stellaire : des poules astrales, par groupes de deux a quatre. */
        static final Fauna CHICKEN = new Fauna(List.of(new MobSpawnSettings.SpawnerData(StellariaCreatures.ASTRAL_CHICKEN.get(), 10, 2, 4)), List.of());
        /** Recifs du ciel : des bancs de poissons des nues, par groupes de trois a six. */
        static final Fauna CLOUDFISH = new Fauna(List.of(), List.of(new MobSpawnSettings.SpawnerData(StellariaCreatures.CLOUDFISH_ENTITY.get(), 10, 3, 6)));
        /** Bosquet d'aurore et bois de la nebuleuse : des vaches-cometes, par groupes de deux a quatre. */
        static final Fauna COW = new Fauna(List.of(new MobSpawnSettings.SpawnerData(StellariaCreatures.COMET_COW.get(), 8, 2, 4)), List.of());
    }

    private static Biome biome(BootstrapContext<Biome> context, Holder<net.minecraft.sounds.SoundEvent> music, int sky, int fog, float sparkles,
                               List<ResourceKey<PlacedFeature>> decoration, Reliefs reliefs, int jellyfish, int meteorites, Fauna fauna) {
        return biome(context, music, sky, fog, PikoParticles.STARDUST.get(), sparkles, decoration, reliefs, jellyfish, meteorites, fauna);
    }

    /** Avec la particule ambiante du biome (la poussiere d'etoile pour la plupart ; cendre, flocons... pour les biomes sombres). */
    private static Biome biome(BootstrapContext<Biome> context, Holder<net.minecraft.sounds.SoundEvent> music, int sky, int fog, net.minecraft.core.particles.ParticleOptions particle, float sparkles,
                               List<ResourceKey<PlacedFeature>> decoration, Reliefs reliefs, int jellyfish, int meteorites, Fauna fauna) {
        HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);
        BiomeGenerationSettings.Builder generation = new BiomeGenerationSettings.Builder(placed, context.lookup(Registries.CONFIGURED_CARVER));
        generation.addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, CELESTIUM_ORE_PLACED);
        // Meme ordre dans les trois biomes (ce constructeur est commun) : sinon Minecraft refuse le cycle d'ordre des decorations
        generation.addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, AURORITE_ORE_PLACED);
        generation.addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, ABYSSITE_ORE_PLACED);
        generation.addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, OBSERVATORY_PLACED);
        generation.addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, WRECK_PLACED);
        generation.addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, OUTPOST_PLACED);
        // Reliefs : a la fin de la liste de leur etape (chaque relief n'est que dans un biome : pas de cycle possible)
        reliefs.localModifications().forEach(feature -> generation.addFeature(GenerationStep.Decoration.LOCAL_MODIFICATIONS, feature));
        reliefs.surfaceStructures().forEach(feature -> generation.addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, feature));
        generation.addFeature(GenerationStep.Decoration.RAW_GENERATION, ASTEROIDS);
        // L'ensemble des decorations vegetales du biome, pose dans l'ordre unique de tous les biomes
        for (ResourceKey<PlacedFeature> feature : StellariaBiomes.VEGETATION_ORDER) {
            if (decoration.contains(feature)) {
                generation.addFeature(GenerationStep.Decoration.VEGETAL_DECORATION, feature);
            }
        }
        for (ResourceKey<PlacedFeature> feature : decoration) {
            if (!StellariaBiomes.VEGETATION_ORDER.contains(feature)) {
                throw new IllegalStateException("decoration absente de StellariaBiomes.VEGETATION_ORDER : " + feature.location());
            }
        }
        MobSpawnSettings.Builder spawns = new MobSpawnSettings.Builder()
                .addSpawn(MobCategory.AMBIENT, new MobSpawnSettings.SpawnerData(PikoEntities.STAR_JELLYFISH.get(), jellyfish, 1, 3))
                .addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(PikoEntities.METEORITE.get(), meteorites, 1, 2))
                .addSpawn(MobCategory.CREATURE, new MobSpawnSettings.SpawnerData(PikoEntities.MOON_RABBIT.get(), 10, 2, 3));
        fauna.creatures().forEach(data -> spawns.addSpawn(MobCategory.CREATURE, data));
        fauna.ambient().forEach(data -> spawns.addSpawn(MobCategory.AMBIENT, data));
        fauna.monsters().forEach(data -> spawns.addSpawn(MobCategory.MONSTER, data));
        BiomeSpecialEffects effects = new BiomeSpecialEffects.Builder()
                .skyColor(sky).fogColor(fog).waterColor(0x7FE8FF).waterFogColor(0x4B2A8A)
                .ambientParticle(new AmbientParticleSettings(particle, sparkles))
                .ambientLoopSound(PikoSounds.STELLARIA_AMBIENT)
                .ambientAdditionsSound(new AmbientAdditionsSettings(PikoSounds.STELLARIA_TWINKLE, 0.004))
                .backgroundMusic(new Music(music, 2400, 7200, false))
                .build();
        return new Biome.BiomeBuilder().hasPrecipitation(false).temperature(0.8f).downfall(0).specialEffects(effects)
                .mobSpawnSettings(spawns.build()).generationSettings(generation.build()).build();
    }

    /**
     * Le sanctuaire : forteresse de salles qui flotte haut dans le ciel ; les sentinelles y reapparaissent. Et l'Abime, l'arene du
     * Leviathan, dans le vide plus bas : dans les memes biomes, sans surcharge d'apparition.
     */
    static void structures(BootstrapContext<Structure> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        HolderSet<Biome> stellaria = StellariaBiomes.holderSet(biomes);
        context.register(StellariaStructures.SANCTUARY, new SanctuaryStructure(new Structure.StructureSettings(stellaria,
                Map.of(MobCategory.MONSTER, new StructureSpawnOverride(StructureSpawnOverride.BoundingBoxType.PIECE,
                        WeightedRandomList.create(new MobSpawnSettings.SpawnerData(PikoEntities.SENTINEL.get(), 1, 1, 2)))),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE)));
        context.register(StellariaStructures.ABYSS, new AbyssStructure(new Structure.StructureSettings(stellaria, Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE)));
        context.register(StellariaStructures.CELESTIAL_CROWN, new CrownStructure(new Structure.StructureSettings(stellaria, Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE)));
        context.register(StellariaStructures.STAR_DIAL, new DialStructure(new Structure.StructureSettings(stellaria, Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE)));
        // Le Puits, arene du Devoreur : a l'etape de l'Abime, dans les memes biomes
        context.register(StellariaStructures.GRAVITY_WELL, new WellStructure(new Structure.StructureSettings(stellaria, Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE)));
    }

    static void structureSets(BootstrapContext<StructureSet> context) {
        HolderGetter<Structure> structures = context.lookup(Registries.STRUCTURE);
        context.register(StellariaStructures.SANCTUARY_SET, new StructureSet(structures.getOrThrow(StellariaStructures.SANCTUARY),
                new RandomSpreadStructurePlacement(48, 20, RandomSpreadType.LINEAR, 20261103)));
        context.register(StellariaStructures.ABYSS_SET, new StructureSet(structures.getOrThrow(StellariaStructures.ABYSS),
                new RandomSpreadStructurePlacement(64, 24, RandomSpreadType.LINEAR, 20261120)));
        // La Couronne celeste : une case de 96 troncons, a 4 troncons au moins de tout Abime (zone d'exclusion : l'Abime ne bouge pas)
        context.register(StellariaStructures.CELESTIAL_CROWN_SET, new StructureSet(structures.getOrThrow(StellariaStructures.CELESTIAL_CROWN),
                new RandomSpreadStructurePlacement(Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0f, 20261126,
                        Optional.of(new StructurePlacement.ExclusionZone(context.lookup(Registries.STRUCTURE_SET).getOrThrow(StellariaStructures.ABYSS_SET), 4)),
                        96, 32, RandomSpreadType.LINEAR)));
        // Le Cadran : une case de 96 troncons, a 4 troncons au moins de toute Couronne celeste
        context.register(StellariaStructures.STAR_DIAL_SET, new StructureSet(structures.getOrThrow(StellariaStructures.STAR_DIAL),
                new RandomSpreadStructurePlacement(Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0f, 20261127,
                        Optional.of(new StructurePlacement.ExclusionZone(context.lookup(Registries.STRUCTURE_SET).getOrThrow(StellariaStructures.CELESTIAL_CROWN_SET), 4)),
                        96, 32, RandomSpreadType.LINEAR)));
        // Le Puits : une case de 128 troncons, a 10 troncons au moins de tout Abime
        context.register(StellariaStructures.GRAVITY_WELL_SET, new StructureSet(structures.getOrThrow(StellariaStructures.GRAVITY_WELL),
                new RandomSpreadStructurePlacement(Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0f, 20261128,
                        Optional.of(new StructurePlacement.ExclusionZone(context.lookup(Registries.STRUCTURE_SET).getOrThrow(StellariaStructures.ABYSS_SET), 10)),
                        128, 48, RandomSpreadType.LINEAR)));
    }

    static void noiseSettings(BootstrapContext<NoiseGeneratorSettings> context) {
        NoiseRouter router = IslandsRouter.islands(context.lookup(Registries.DENSITY_FUNCTION), context.lookup(Registries.NOISE));
        // Un sol par biome (voir le tableau) : dessus sur le plancher, dessous sur les 2 blocs en dessous.
        // Les champs de cristal gardent la pierre nue ; la pierre astrale par defaut reste sous tout le reste.
        SurfaceRules.RuleSource stellar = state(PikoBlocks.STELLAR_GRASS.get());
        SurfaceRules.RuleSource iceBand = SurfaceRules.ifTrue(SurfaceRules.noiseCondition(Noises.SURFACE, 0.3),
                state(fr.piko.registry.StellariaBiomeBlocks.STAR_ICE.get()));
        SurfaceRules.RuleSource surface = SurfaceRules.sequence(
                biomeGround(StellariaBiomes.STELLAR_MEADOWS, stellar, null),
                biomeGround(StellariaBiomes.AURORA_GROVE, stellar, null),
                biomeGround(StellariaBiomes.LUNAR_GARDENS, state(fr.piko.registry.StellariaBiomeBlocks.MOONLIT_GRASS.get()), null),
                biomeGround(StellariaBiomes.NEBULA_WOODS, state(fr.piko.registry.StellariaBiomeBlocks.NEBULA_GRASS.get()), null),
                biomeGround(StellariaBiomes.SUNFRUIT_ORCHARDS, state(fr.piko.registry.StellariaBiomeBlocks.SUNLIT_GRASS.get()), null),
                biomeGround(StellariaBiomes.SKY_REEFS, state(fr.piko.registry.StellariaBiomeBlocks.STAR_SAND.get()),
                        state(fr.piko.registry.StellariaBiomeBlocks.STAR_SAND.get())),
                biomeGround(StellariaBiomes.VOID_THICKET, state(fr.piko.registry.StellariaBiomeBlocks.VOID_GRASS.get()),
                        state(fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL.get())),
                biomeGround(StellariaBiomes.STARFROST_WASTES, SurfaceRules.sequence(iceBand, state(fr.piko.registry.StellariaBiomeBlocks.STAR_SNOW.get())),
                        state(fr.piko.registry.StellariaBiomeBlocks.STAR_SNOW.get())),
                biomeGround(StellariaBiomes.ASHEN_HEATH, state(fr.piko.registry.StellariaBiomeBlocks.STAR_ASH.get()),
                        state(fr.piko.registry.StellariaBiomeBlocks.STAR_ASH.get())));
        context.register(Stellaria.NOISE, new NoiseGeneratorSettings(NoiseSettings.create(0, 256, 2, 1),
                PikoBlocks.ASTRAL_STONE.get().defaultBlockState(), Blocks.AIR.defaultBlockState(), router, surface, List.of(),
                -64, false, false, false, false));
    }

    private static SurfaceRules.RuleSource state(net.minecraft.world.level.block.Block block) {
        return SurfaceRules.state(block.defaultBlockState());
    }

    /** Les regles d'un biome : `top` sur le plancher, `under` (s'il existe) sur les 2 blocs du dessous. */
    private static SurfaceRules.RuleSource biomeGround(ResourceKey<Biome> biome, SurfaceRules.RuleSource top, SurfaceRules.RuleSource under) {
        SurfaceRules.RuleSource rules = under == null
                ? SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, top)
                : SurfaceRules.sequence(SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, top), SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, under));
        return SurfaceRules.ifTrue(SurfaceRules.isBiome(biome), rules);
    }

    static void levelStems(BootstrapContext<LevelStem> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        MultiNoiseBiomeSource source = MultiNoiseBiomeSource.createFromList(StellariaBiomes.parameters(biomes));
        context.register(Stellaria.STEM, new LevelStem(context.lookup(Registries.DIMENSION_TYPE).getOrThrow(Stellaria.TYPE),
                new NoiseBasedChunkGenerator(source, context.lookup(Registries.NOISE_SETTINGS).getOrThrow(Stellaria.NOISE))));
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> configured(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, Piko.id(name));
    }

    private static ResourceKey<PlacedFeature> placed(String name) {
        return ResourceKey.create(Registries.PLACED_FEATURE, Piko.id("stellaria/" + name));
    }

    /** Le routeur « iles flottantes » de Minecraft est protege : une sous-classe peut l'appeler. */
    private static final class IslandsRouter extends NoiseRouterData {
        static NoiseRouter islands(HolderGetter<DensityFunction> functions, HolderGetter<NormalNoise.NoiseParameters> noises) {
            return floatingIslands(functions, noises);
        }
    }
}
