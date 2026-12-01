package fr.piko.api.forge;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import net.minecraft.resources.ResourceKey;

/** Les sources de chaleur de Piko dans {@code piko:forge_heat_source}. */
public final class PikoForgeHeatSources {
    /** Le chauffage a induction : un chauffage, s'il a l'energie du tick. */
    public static final ResourceKey<ForgeHeatSource> INDUCTION_HEATER = key("induction_heater");
    /** L'hydrogene : 4 mB/t, un chauffage. */
    public static final ResourceKey<ForgeHeatSource> HYDROGEN = key("hydrogen");
    /** Le plasma stellaire : 1 mB/t, +800 degres avec un chauffage. */
    public static final ResourceKey<ForgeHeatSource> STELLAR_PLASMA = key("stellar_plasma");
    /** L'oxygene : 2 mB/t, +300 degres avec un chauffage. */
    public static final ResourceKey<ForgeHeatSource> OXYGEN = key("oxygen");

    private PikoForgeHeatSources() {}

    private static ResourceKey<ForgeHeatSource> key(String path) {
        return ResourceKey.create(PikoRegistries.FORGE_HEAT_SOURCE_KEY, PikoApi.id(path));
    }
}
