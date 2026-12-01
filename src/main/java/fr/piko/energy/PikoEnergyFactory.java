package fr.piko.energy;

import fr.piko.api.energy.BatteryTier;
import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.PikoEnergyBlocks;
import fr.piko.api.energy.SolarTier;
import fr.piko.api.pipe.PipeTier;
import fr.piko.battery.BatteryBlock;
import fr.piko.cable.CableBlock;
import fr.piko.generator.SolarPanelBlock;
import fr.piko.pipe.FluidPipeBlock;
import fr.piko.pipe.ItemPipeBlock;
import fr.piko.registry.PikoBlocks;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** La fabrique de blocs d'energie et de tuyaux que Piko installe dans l'API ; les blocs de Piko passent aussi par elle. */
public final class PikoEnergyFactory implements PikoEnergyBlocks.Factory {
    @Override
    public Block cable(Supplier<? extends CableTier> tier, @Nullable BlockBehaviour.Properties properties) {
        return new CableBlock(tier, properties != null ? properties : PikoBlocks.cableProperties());
    }

    @Override
    public Block battery(Supplier<? extends BatteryTier> tier, @Nullable BlockBehaviour.Properties properties) {
        return new BatteryBlock(tier, properties != null ? properties : PikoBlocks.machineProperties());
    }

    @Override
    public Block solarPanel(Supplier<? extends SolarTier> tier, @Nullable BlockBehaviour.Properties properties) {
        return new SolarPanelBlock(tier, properties != null ? properties : PikoBlocks.machineProperties().noOcclusion());
    }

    @Override
    public Block itemPipe(Supplier<? extends PipeTier> tier, @Nullable BlockBehaviour.Properties properties) {
        return new ItemPipeBlock(tier, properties != null ? properties : PikoBlocks.pipeProperties());
    }

    @Override
    public Block fluidPipe(Supplier<? extends PipeTier> tier, @Nullable BlockBehaviour.Properties properties, boolean gas) {
        return new FluidPipeBlock(tier, gas, properties != null ? properties : PikoBlocks.pipeProperties());
    }
}
