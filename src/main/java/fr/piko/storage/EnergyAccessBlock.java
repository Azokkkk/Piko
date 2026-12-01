package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Acces d'energie : un bloc du reseau, colle par sa face FACING (la sortie) a la machine qu'il nourrit, comme un exportateur. Ses autres faces
 * recoivent l'energie des cables et des batteries, et la rangent dans les disques d'energie du reseau ({@link EnergyAccessBlockEntity}). Sa
 * tete est la buse de l'exportateur : il pousse l'energie dans la machine.
 */
public class EnergyAccessBlock extends TransferBlock {
    public EnergyAccessBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type, Head.NOZZLE);
    }
}
