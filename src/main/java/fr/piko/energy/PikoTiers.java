package fr.piko.energy;

import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.api.PikoRegistries;
import fr.piko.api.energy.BatteryTier;
import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.SolarTier;
import fr.piko.api.pipe.PipeTier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Les paliers de Piko dans les registres piko:cable_tier, piko:battery_tier, piko:solar_tier et piko:pipe_tier (voir
 * fr.piko.api.energy.PikoEnergyTiers).
 */
public final class PikoTiers {
    public static final DeferredRegister<CableTier> CABLES = DeferredRegister.create(PikoRegistries.CABLE_TIER_KEY, Piko.MOD_ID);
    public static final DeferredHolder<CableTier, CableTier> COPPER_CABLE = CABLES.register("copper", () -> new CableTier(1_000));
    public static final DeferredHolder<CableTier, CableTier> STEEL_CABLE = CABLES.register("steel", () -> new CableTier(8_000));
    public static final DeferredHolder<CableTier, CableTier> COSMIC_CABLE = CABLES.register("cosmic", () -> new CableTier(64_000));
    /** De quoi sortir un grand Reacteur Stellaire. */
    public static final DeferredHolder<CableTier, CableTier> STELLAR_CABLE = CABLES.register("stellar", () -> new CableTier(5_000_000));

    /**
     * Debit = capacite / 500 par tick. Au-dessus des cubes d'energie de Mekanism (1,6 / 6,4 / 25,6 / 102,4 MFE au taux du serveur) et des
     * stockages de Flux Networks (2 / 16 / 128 MFE) : une batterie cosmique tient deux minutes d'un Reacteur Stellaire 3 x 3 x 3.
     */
    public static final DeferredRegister<BatteryTier> BATTERIES = DeferredRegister.create(PikoRegistries.BATTERY_TIER_KEY, Piko.MOD_ID);
    public static final DeferredHolder<BatteryTier, BatteryTier> BASIC_BATTERY = BATTERIES.register("basic", () -> BatteryTier.of(4_000_000));
    public static final DeferredHolder<BatteryTier, BatteryTier> ADVANCED_BATTERY = BATTERIES.register("advanced", () -> BatteryTier.of(32_000_000));
    public static final DeferredHolder<BatteryTier, BatteryTier> COSMIC_BATTERY = BATTERIES.register("cosmic", () -> BatteryTier.of(256_000_000));

    /** La production des panneaux de Piko vient de la configuration (relue a chaque tick). */
    public static final DeferredRegister<SolarTier> SOLARS = DeferredRegister.create(PikoRegistries.SOLAR_TIER_KEY, Piko.MOD_ID);
    public static final DeferredHolder<SolarTier, SolarTier> BASIC_SOLAR = SOLARS.register("basic",
            () -> new SolarTier(10_000, () -> PikoConfig.SOLAR_FE_PER_TICK.get()));
    public static final DeferredHolder<SolarTier, SolarTier> ADVANCED_SOLAR = SOLARS.register("advanced",
            () -> new SolarTier(50_000, () -> PikoConfig.ADVANCED_SOLAR_FE_PER_TICK.get()));

    /** Objets aspires (toutes les 10 ticks), vitesse en blocs/tick, debit et contenance en liquide. */
    public static final DeferredRegister<PipeTier> PIPES = DeferredRegister.create(PikoRegistries.PIPE_TIER_KEY, Piko.MOD_ID);
    public static final DeferredHolder<PipeTier, PipeTier> COPPER_PIPE = PIPES.register("copper", () -> new PipeTier(1, 2 / 20f, 250, 1_000));
    public static final DeferredHolder<PipeTier, PipeTier> STEEL_PIPE = PIPES.register("steel", () -> new PipeTier(8, 4 / 20f, 1_000, 4_000));
    public static final DeferredHolder<PipeTier, PipeTier> COSMIC_PIPE = PIPES.register("cosmic", () -> new PipeTier(64, 8 / 20f, 8_000, 16_000));

    private PikoTiers() {}

    public static void register(IEventBus modBus) {
        CABLES.register(modBus);
        BATTERIES.register(modBus);
        SOLARS.register(modBus);
        PIPES.register(modBus);
    }
}
