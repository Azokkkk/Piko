package fr.piko.datagen;

import fr.piko.api.fluid.FluidTraits;
import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoFluids;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.data.DataMapProvider;

/** La carte piko:fluid_traits des liquides de Piko : une entree par liquide de l'enumeration, sur sa source. */
public class PikoFluidTraits extends DataMapProvider {
    public PikoFluidTraits(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        Builder<FluidTraits, Fluid> traits = builder(FluidTraits.FLUID_TRAITS);
        for (PikoFluid fluid : PikoFluid.values()) {
            traits.add(PikoFluids.get(fluid).source().getId(), fluid.traits(), false);
        }
    }
}
