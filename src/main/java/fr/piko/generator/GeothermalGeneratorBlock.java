package fr.piko.generator;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;

/** Generateur geothermique : le seau de lave se verse par le clic droit commun aux machines (MachineBlock). */
public class GeothermalGeneratorBlock extends MachineBlock {
    public GeothermalGeneratorBlock(Properties properties) {
        super(properties, PikoBlockEntities.GEOTHERMAL_GENERATOR);
    }
}
