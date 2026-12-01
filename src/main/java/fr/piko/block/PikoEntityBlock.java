package fr.piko.block;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineMenu;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloc Piko avec entite : le bloc de l'API ({@link fr.piko.api.machine.PikoEntityBlock}), dont l'ecran est le {@link MachineMenu} commun
 * des machines de Piko (un bloc-entite {@link MachineGuiHost}). Un autre bloc-entite n'ouvre rien par ce chemin.
 */
public class PikoEntityBlock extends fr.piko.api.machine.PikoEntityBlock {
    public PikoEntityBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Nullable
    @Override
    protected MenuProvider menuProvider(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity) {
        return machineMenu(blockEntity, getName());
    }

    /** Le {@link MachineMenu} d'un bloc-entite {@link MachineGuiHost}, ou null pour un autre : le chemin commun a ce bloc et a MachineBlock. */
    @Nullable
    public static MenuProvider machineMenu(BlockEntity blockEntity, Component title) {
        return blockEntity instanceof MachineGuiHost host
                ? new SimpleMenuProvider((id, inventory, p) -> new MachineMenu(id, inventory, host), title) : null;
    }
}
