package fr.pikofarm.machine.factory;

import fr.piko.api.machine.PikoBlockEntity;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Le controleur de l'usine universelle : au centre d'une face du cube de 5 x 5 x 5. Il herite du controleur de la chambre (sa
 * facade, sa forme, le clic droit qui relit le cube) ; les controleurs de multibloc se reconnaissent entre eux, un seul par cube.
 */
public class UniversalFactoryBlock extends FusionChamberBlock {
    public UniversalFactoryBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }
}
