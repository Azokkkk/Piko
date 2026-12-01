package fr.piko.stellaria;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/**
 * L'atmosphere d'un biome de Stellaria : la teinte (RGB) qui colore le ciel peint et l'echelle appliquee aux distances de brume
 * (1 = brume d'origine, moins = brume plus proche). Pure donnee, sans rien de graphique : le client la lit et la fond d'un biome a l'autre.
 */
public record StellariaAtmosphere(int skyTint, float fogScale) {
    public static final StellariaAtmosphere NEUTRAL = new StellariaAtmosphere(0xFFFFFF, 1f);
    /** Demi-vie de la transition d'un biome a l'autre, en secondes. */
    public static final float HALF_LIFE_SECONDS = 1.5f;

    public static final Map<ResourceKey<Biome>, StellariaAtmosphere> TABLE = table();

    private static Map<ResourceKey<Biome>, StellariaAtmosphere> table() {
        Map<ResourceKey<Biome>, StellariaAtmosphere> map = new HashMap<>();
        map.put(StellariaBiomes.STELLAR_MEADOWS, NEUTRAL);
        map.put(StellariaBiomes.CRYSTAL_FIELDS, NEUTRAL);
        map.put(StellariaBiomes.AURORA_GROVE, NEUTRAL);
        map.put(StellariaBiomes.LUNAR_GARDENS, new StellariaAtmosphere(0xDCD8FF, 1f));
        map.put(StellariaBiomes.NEBULA_WOODS, new StellariaAtmosphere(0xF0C8FF, 0.9f));
        map.put(StellariaBiomes.SUNFRUIT_ORCHARDS, new StellariaAtmosphere(0xFFE2C4, 1f));
        map.put(StellariaBiomes.SKY_REEFS, new StellariaAtmosphere(0xC8F4F0, 1f));
        map.put(StellariaBiomes.VOID_THICKET, new StellariaAtmosphere(0x4A3A6A, 0.35f));
        map.put(StellariaBiomes.STARFROST_WASTES, new StellariaAtmosphere(0xE6F2FF, 0.7f));
        map.put(StellariaBiomes.ASHEN_HEATH, new StellariaAtmosphere(0xB8A090, 0.6f));
        return Map.copyOf(map);
    }

    /** L'atmosphere du biome ; {@link #NEUTRAL} pour un biome inconnu. */
    public static StellariaAtmosphere of(ResourceKey<Biome> biome) {
        return biome == null ? NEUTRAL : TABLE.getOrDefault(biome, NEUTRAL);
    }

    /**
     * Rapproche {@code current} de {@code target} : chaque composante (R, G, B, echelle de brume) comble la moitie de son ecart tous les
     * {@link #HALF_LIFE_SECONDS}. La teinte est entiere : tant qu'un ecart subsiste, elle avance d'au moins un cran pour ne pas se figer.
     */
    public static StellariaAtmosphere approach(StellariaAtmosphere current, StellariaAtmosphere target, float seconds) {
        float k = 1f - (float) Math.pow(0.5, seconds / HALF_LIFE_SECONDS);
        int tint = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = (current.skyTint >> shift) & 0xFF, to = (target.skyTint >> shift) & 0xFF;
            int step = Math.round((to - from) * k);
            if (step == 0 && from != to && k > 0) {
                step = Integer.signum(to - from);
            }
            tint |= (from + step) << shift;
        }
        return new StellariaAtmosphere(tint, current.fogScale + (target.fogScale - current.fogScale) * k);
    }
}
