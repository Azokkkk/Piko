package fr.piko.api.energy;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import fr.piko.api.pipe.PipeTier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** Les paliers de Piko dans {@code piko:cable_tier}, {@code piko:battery_tier}, {@code piko:solar_tier} et {@code piko:pipe_tier}. */
public final class PikoEnergyTiers {
    /** Cable de cuivre : 1 000 FE/t. */
    public static final ResourceKey<CableTier> COPPER_CABLE = key(PikoRegistries.CABLE_TIER_KEY, "copper");
    /** Cable d'acier : 8 000 FE/t. */
    public static final ResourceKey<CableTier> STEEL_CABLE = key(PikoRegistries.CABLE_TIER_KEY, "steel");
    /** Cable cosmique : 64 000 FE/t. */
    public static final ResourceKey<CableTier> COSMIC_CABLE = key(PikoRegistries.CABLE_TIER_KEY, "cosmic");
    /** Cable stellaire : 5 000 000 FE/t. */
    public static final ResourceKey<CableTier> STELLAR_CABLE = key(PikoRegistries.CABLE_TIER_KEY, "stellar");

    /** Batterie de base : 4 M FE, 8 000 FE/t. */
    public static final ResourceKey<BatteryTier> BASIC_BATTERY = key(PikoRegistries.BATTERY_TIER_KEY, "basic");
    /** Batterie avancee : 32 M FE, 64 000 FE/t. */
    public static final ResourceKey<BatteryTier> ADVANCED_BATTERY = key(PikoRegistries.BATTERY_TIER_KEY, "advanced");
    /** Batterie cosmique : 256 M FE, 512 000 FE/t. */
    public static final ResourceKey<BatteryTier> COSMIC_BATTERY = key(PikoRegistries.BATTERY_TIER_KEY, "cosmic");

    /** Panneau solaire : reserve de 10 000 FE, production de la configuration de Piko. */
    public static final ResourceKey<SolarTier> BASIC_SOLAR = key(PikoRegistries.SOLAR_TIER_KEY, "basic");
    /** Panneau solaire avance : reserve de 50 000 FE, production de la configuration de Piko. */
    public static final ResourceKey<SolarTier> ADVANCED_SOLAR = key(PikoRegistries.SOLAR_TIER_KEY, "advanced");

    /** Tuyaux de cuivre : 1 objet, 0,1 bloc/t, 250 mB/t, 1 000 mB. */
    public static final ResourceKey<PipeTier> COPPER_PIPE = key(PikoRegistries.PIPE_TIER_KEY, "copper");
    /** Tuyaux d'acier : 8 objets, 0,2 bloc/t, 1 000 mB/t, 4 000 mB. */
    public static final ResourceKey<PipeTier> STEEL_PIPE = key(PikoRegistries.PIPE_TIER_KEY, "steel");
    /** Tuyaux cosmiques : 64 objets, 0,4 bloc/t, 8 000 mB/t, 16 000 mB. */
    public static final ResourceKey<PipeTier> COSMIC_PIPE = key(PikoRegistries.PIPE_TIER_KEY, "cosmic");

    private PikoEnergyTiers() {}

    private static <T> ResourceKey<T> key(ResourceKey<Registry<T>> registry, String path) {
        return ResourceKey.create(registry, PikoApi.id(path));
    }
}
