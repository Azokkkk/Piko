package fr.piko.stellaria;

import com.mojang.datafixers.util.Pair;
import fr.piko.Piko;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Les biomes de Stellaria : les cles, la table de climat (temperature, humidite) et la liste partagee par les structures.
 * Les trois premiers sont les biomes d'origine, sous les memes identifiants.
 */
public final class StellariaBiomes {
    public static final ResourceKey<Biome> STELLAR_MEADOWS = key("stellar_meadows");
    public static final ResourceKey<Biome> CRYSTAL_FIELDS = key("crystal_fields");
    public static final ResourceKey<Biome> AURORA_GROVE = key("aurora_grove");
    public static final ResourceKey<Biome> LUNAR_GARDENS = key("lunar_gardens");
    public static final ResourceKey<Biome> NEBULA_WOODS = key("nebula_woods");
    public static final ResourceKey<Biome> SUNFRUIT_ORCHARDS = key("sunfruit_orchards");
    public static final ResourceKey<Biome> SKY_REEFS = key("sky_reefs");
    public static final ResourceKey<Biome> VOID_THICKET = key("void_thicket");
    public static final ResourceKey<Biome> STARFROST_WASTES = key("starfrost_wastes");
    public static final ResourceKey<Biome> ASHEN_HEATH = key("ashen_heath");

    /** Les dix biomes, les trois d'origine d'abord. */
    public static final List<ResourceKey<Biome>> ALL = List.of(STELLAR_MEADOWS, CRYSTAL_FIELDS, AURORA_GROVE, LUNAR_GARDENS, NEBULA_WOODS,
            SUNFRUIT_ORCHARDS, SKY_REEFS, VOID_THICKET, STARFROST_WASTES, ASHEN_HEATH);
    /** Les biomes de contraste, aux extremes du climat : le vide, le givre et la cendre. */
    public static final List<ResourceKey<Biome>> CONTRAST = List.of(VOID_THICKET, STARFROST_WASTES, ASHEN_HEATH);

    /**
     * L'ordre unique de toutes les decorations vegetales de Stellaria. Minecraft trie ensemble les decorations de tous les biomes
     * d'une dimension et refuse un ordre qui forme un cycle : chaque biome pose donc les siennes dans cet ordre, jamais dans un autre.
     * Les decorations d'origine d'abord, puis celles des biomes ajoutes (arbres et plantes), puis les plantes des Jardins lunaires.
     */
    public static final List<ResourceKey<PlacedFeature>> VEGETATION_ORDER = Stream.of(
            "meadow_trees", "grove_trees", "field_crystals", "meadow_flowers", "grove_flowers", "meadow_star_grass", "grove_star_grass",
            "meadow_moon_blooms", "grove_moon_blooms", "scattered_crystals", "island_undersides",
            "moonwillow_trees", "nebulwood_trees", "nebula_ferns", "sunwood_trees", "sun_petals", "shadewood_trees", "shade_shrooms",
            "frostpine_trees", "frost_ferns", "charred_trees", "cinder_twigs", "sky_corals", "sky_anemones",
            "lunar_moon_blooms", "silverleaf")
            .map(name -> ResourceKey.create(Registries.PLACED_FEATURE, Piko.id("stellaria/" + name))).toList();

    private StellariaBiomes() {}

    /** La table de climat, dans l'ordre de {@link #ALL} : (temperature, humidite) de chaque biome, les cinq autres parametres a 0. */
    public static Climate.ParameterList<Holder<Biome>> parameters(HolderGetter<Biome> biomes) {
        // Le bruit de climat de Stellaria reste entre -0,6 et 0,6 : les points des extremes sont donc ramenes vers le centre
        float[][] points = {
                {0f, 0f}, {0.25f, -0.25f}, {-0.25f, 0.25f}, {-0.25f, -0.2f}, {0f, 0.3f},
                {0.25f, 0.05f}, {0f, -0.3f}, {-0.3f, 0.3f}, {-0.35f, -0.25f}, {0.35f, 0.3f}};
        List<Pair<Climate.ParameterPoint, Holder<Biome>>> list = new ArrayList<>();
        for (int i = 0; i < ALL.size(); i++) {
            list.add(Pair.of(Climate.parameters(points[i][0], points[i][1], 0, 0, 0, 0, 0), biomes.getOrThrow(ALL.get(i))));
        }
        return new Climate.ParameterList<>(list);
    }

    /** Les dix biomes, pour toutes les structures de Stellaria. */
    public static HolderSet<Biome> holderSet(HolderGetter<Biome> biomes) {
        return HolderSet.direct(ALL.stream().map(biomes::getOrThrow).toList());
    }

    private static ResourceKey<Biome> key(String name) {
        return ResourceKey.create(Registries.BIOME, Piko.id(name));
    }
}
