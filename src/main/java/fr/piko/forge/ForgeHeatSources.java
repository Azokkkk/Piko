package fr.piko.forge;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.forge.ForgeHeatSource;
import fr.piko.fluid.PikoFluid;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les sources de chaleur de Piko dans le registre piko:forge_heat_source (voir fr.piko.api.forge.PikoForgeHeatSources). */
public final class ForgeHeatSources {
    public static final DeferredRegister<ForgeHeatSource> SOURCES = DeferredRegister.create(PikoRegistries.FORGE_HEAT_SOURCE_KEY, Piko.MOD_ID);
    public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> INDUCTION_HEATER = SOURCES.register("induction_heater",
            () -> new ForgeHeatSource.Block(PikoBlocks.INDUCTION_HEATER, ForgeHeatSources::induction));
    public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> HYDROGEN = SOURCES.register("hydrogen",
            () -> new ForgeHeatSource.Fluid(() -> PikoFluids.get(PikoFluid.HYDROGEN).source().get(), 4, 1, 0));
    public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> STELLAR_PLASMA = SOURCES.register("stellar_plasma",
            () -> new ForgeHeatSource.Fluid(() -> PikoFluids.get(PikoFluid.STELLAR_PLASMA).source().get(), 1, 0, 800));
    public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> OXYGEN = SOURCES.register("oxygen",
            () -> new ForgeHeatSource.Fluid(() -> PikoFluids.get(PikoFluid.OXYGEN).source().get(), 2, 0, 300));

    private ForgeHeatSources() {}

    /** Le chauffage a induction : il paie son tick d'energie, s'allume ou s'eteint, et vaut un chauffage s'il a pu payer. */
    private static int induction(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof InductionHeaterBlockEntity heater)) {
            return 0;
        }
        boolean on = heater.draw();
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(ForgeBlocks.Heater.LIT) && state.getValue(ForgeBlocks.Heater.LIT) != on) {
            level.setBlock(pos, state.setValue(ForgeBlocks.Heater.LIT, on), Block.UPDATE_CLIENTS);
        }
        return on ? 1 : 0;
    }
}
