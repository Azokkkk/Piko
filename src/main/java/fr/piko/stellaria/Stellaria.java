package fr.piko.stellaria;

import fr.piko.Piko;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/**
 * Stellaria : la dimension de Piko. Des iles flottantes pastel sous un ciel d'etoiles et de planetes, une gravite
 * faible, et on ne meurt pas en tombant dans le vide. On y entre par le portail stellaire (fin de jeu, energie).
 */
public final class Stellaria {
    public static final ResourceLocation ID = Piko.id("stellaria");
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ID);
    public static final ResourceKey<LevelStem> STEM = ResourceKey.create(Registries.LEVEL_STEM, ID);
    public static final ResourceKey<DimensionType> TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, ID);
    public static final ResourceKey<NoiseGeneratorSettings> NOISE = ResourceKey.create(Registries.NOISE_SETTINGS, ID);
    /** Effets de ciel cote client (StellariaSkyEffects). */
    public static final ResourceLocation EFFECTS = ID;

    /** Alias des biomes d'origine (voir {@link StellariaBiomes}). */
    public static final ResourceKey<Biome> STELLAR_MEADOWS = StellariaBiomes.STELLAR_MEADOWS;
    public static final ResourceKey<Biome> CRYSTAL_FIELDS = StellariaBiomes.CRYSTAL_FIELDS;
    public static final ResourceKey<Biome> AURORA_GROVE = StellariaBiomes.AURORA_GROVE;

    /** Hauteur minimale du sol des plateformes d'arrivee du portail (elles se posent sur le dessus des iles). */
    public static final int ARRIVAL_Y = 100;
    public static final int MAX_ARRIVAL_Y = 230;

    private Stellaria() {}

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }
}
