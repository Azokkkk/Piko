package fr.piko.stellaria;

import fr.piko.Piko;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Elements de generation de Stellaria qui ont besoin de code (batiments, asteroides, dessous des iles, abyssite) et cles partagees avec la datagen. */
public final class StellariaFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Piko.MOD_ID);
    public static final DeferredHolder<Feature<?>, ObservatoryFeature> OBSERVATORY = FEATURES.register("observatory",
            () -> new ObservatoryFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, WreckFeature> WRECK = FEATURES.register("starship_wreck",
            () -> new WreckFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, OutpostFeature> OUTPOST = FEATURES.register("merchant_outpost",
            () -> new OutpostFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, AsteroidFeature> ASTEROID = FEATURES.register("asteroid",
            () -> new AsteroidFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, UndersideFeature> UNDERSIDE = FEATURES.register("island_underside",
            () -> new UndersideFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, AbyssiteFeature> ABYSSITE = FEATURES.register("abyssite",
            () -> new AbyssiteFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, CharredTreeFeature> CHARRED_TREE = FEATURES.register("charred_tree",
            () -> new CharredTreeFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, SkyCoralFeature> SKY_CORAL = FEATURES.register("sky_coral",
            () -> new SkyCoralFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, StarIceSpikeFeature> STAR_ICE_SPIKE = FEATURES.register("star_ice_spike",
            () -> new StarIceSpikeFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, CraterFeature> CRATER = FEATURES.register("crater",
            () -> new CraterFeature(NoneFeatureConfiguration.CODEC));

    /** Decorateurs d'arbre de Stellaria (rideaux de feuilles et lianes qui pendent). */
    public static final DeferredRegister<TreeDecoratorType<?>> TREE_DECORATORS = DeferredRegister.create(Registries.TREE_DECORATOR_TYPE,
            Piko.MOD_ID);
    public static final DeferredHolder<TreeDecoratorType<?>, TreeDecoratorType<HangingDecorator>> HANGING = TREE_DECORATORS.register("hanging",
            () -> new TreeDecoratorType<>(HangingDecorator.CODEC));

    public static final ResourceKey<ConfiguredFeature<?, ?>> STARWOOD_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("starwood_tree"));
    /** La pousse d'arbre d'astre donne le meme arbre que la generation. */
    public static final TreeGrower STARWOOD_GROWER = new TreeGrower("piko_starwood", Optional.empty(), Optional.of(STARWOOD_TREE),
            Optional.empty());
    public static final ResourceKey<ConfiguredFeature<?, ?>> MOONWILLOW_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("moonwillow_tree"));
    /** Le saule lunaire des Jardins lunaires, aussi celui de sa pousse. */
    public static final TreeGrower MOONWILLOW_GROWER = new TreeGrower("piko_moonwillow", Optional.empty(), Optional.of(MOONWILLOW_TREE),
            Optional.empty());

    public static final ResourceKey<ConfiguredFeature<?, ?>> NEBULWOOD_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("nebulwood_tree"));
    /** Le nebulier : un arbre geant seulement (2 x 2 pousses), une pousse seule ne donne jamais d'arbre. */
    public static final TreeGrower NEBULWOOD_GROWER = new TreeGrower("piko_nebulwood", Optional.of(NEBULWOOD_TREE), Optional.empty(),
            Optional.empty());

    public static final ResourceKey<ConfiguredFeature<?, ?>> SUNWOOD_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("sunwood_tree"));
    /** L'arbre solaire des Vergers solaires, aussi celui de sa pousse. */
    public static final TreeGrower SUNWOOD_GROWER = new TreeGrower("piko_sunwood", Optional.empty(), Optional.of(SUNWOOD_TREE),
            Optional.empty());

    public static final ResourceKey<ConfiguredFeature<?, ?>> SHADEWOOD_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("shadewood_tree"));
    /** Le bois d'ombre du Taillis du neant, aussi celui de sa pousse. */
    public static final TreeGrower SHADEWOOD_GROWER = new TreeGrower("piko_shadewood", Optional.empty(), Optional.of(SHADEWOOD_TREE),
            Optional.empty());

    public static final ResourceKey<ConfiguredFeature<?, ?>> FROSTPINE_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            Piko.id("frostpine_tree"));
    /** Le pin givre des Glaces d'etoile, aussi celui de sa pousse. */
    public static final TreeGrower FROSTPINE_GROWER = new TreeGrower("piko_frostpine", Optional.empty(), Optional.of(FROSTPINE_TREE),
            Optional.empty());

    private StellariaFeatures() {}
}
