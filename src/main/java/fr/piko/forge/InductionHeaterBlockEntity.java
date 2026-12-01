package fr.piko.forge;

import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Chauffage a induction (sol de la forge) : sa reserve de FE, que le controleur preleve pour chauffer. */
public class InductionHeaterBlockEntity extends PoweredBlockEntity {
    public static final int CONSUMPTION = 100;

    public InductionHeaterBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.INDUCTION_HEATER.get(), pos, state, 20_000, 1_000, 0);
    }

    /** Preleve la consommation d'un tick ; faux s'il n'y a plus assez d'energie. */
    public boolean draw() {
        if (energy.getEnergyStored() < CONSUMPTION) {
            return false;
        }
        energy.forceExtract(CONSUMPTION);
        return true;
    }
}
