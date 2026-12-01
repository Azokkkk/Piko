package fr.pikofarm.machine.fabricator;

import fr.piko.api.machine.PikoBlockEntity;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Le controleur du fabricateur Piko : au centre d'une face du cube de la chambre, mais de vingt coeurs stellaires. Il herite du
 * controleur de la chambre (sa facade, sa forme, le clic droit qui relit le cube) : les deux se reconnaissent l'un l'autre comme
 * controleurs, un seul par cube.
 */
public class PikoFabricatorBlock extends FusionChamberBlock {
    public PikoFabricatorBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }
}
