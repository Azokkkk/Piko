package fr.piko.api.reactor;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import net.minecraft.resources.ResourceKey;

/** Les combustibles de Piko dans {@code piko:reactor_fuel}. */
public final class PikoReactorFuels {
    /** La cellule de fusion : x1 en tout. */
    public static final ResourceKey<ReactorFuel> FUSION_CELL = ResourceKey.create(PikoRegistries.REACTOR_FUEL_KEY, PikoApi.id("fusion_cell"));
    /** La cellule au deuterium : production et vapeur x1,5, duree x2. */
    public static final ResourceKey<ReactorFuel> DEUTERIUM_FUSION_CELL = ResourceKey.create(PikoRegistries.REACTOR_FUEL_KEY,
            PikoApi.id("deuterium_fusion_cell"));

    private PikoReactorFuels() {}
}
