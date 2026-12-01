package fr.pikofarm.machine;

import fr.piko.api.machine.OrientedMachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Le bloc d'une machine de PikoFarm : une facade, un voyant, l'ecran, le butin et la liaison des modules viennent de l'API. */
public class FarmMachineBlock extends OrientedMachineBlock {
    public FarmMachineBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }
}
