package fr.piko.reactor;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.reactor.ReactorFuel;
import fr.piko.registry.PikoItems;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les combustibles de Piko dans le registre piko:reactor_fuel (voir fr.piko.api.reactor.PikoReactorFuels). */
public final class ReactorFuels {
    public static final DeferredRegister<ReactorFuel> FUELS = DeferredRegister.create(PikoRegistries.REACTOR_FUEL_KEY, Piko.MOD_ID);
    public static final DeferredHolder<ReactorFuel, ReactorFuel> FUSION_CELL = FUELS.register("fusion_cell",
            () -> new ReactorFuel(PikoItems.FUSION_CELL, 1, 1, 1));
    public static final DeferredHolder<ReactorFuel, ReactorFuel> DEUTERIUM_FUSION_CELL = FUELS.register("deuterium_fusion_cell",
            () -> new ReactorFuel(PikoItems.DEUTERIUM_FUSION_CELL, 1.5, 1.5, 2));

    private ReactorFuels() {}
}
