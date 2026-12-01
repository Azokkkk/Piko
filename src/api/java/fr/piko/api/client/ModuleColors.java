package fr.piko.api.client;

import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.module.MachineModuleBlock;
import fr.piko.api.machine.module.ModuleHost;
import fr.piko.api.machine.module.ModuleLinks;
import fr.piko.api.machine.module.ModuleTint;
import fr.piko.api.machine.module.ModuleView;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Le rendu commun des modules relies : la teinte 0 du modele d'un module prend la couleur de {@link ModuleTint}. Quand la liaison change, le
 * bloc change d'etat ({@link MachineModuleBlock#LINKED}) : son troncon se redessine et la couleur se recalcule.
 * <p>
 * L'addon appelle {@link #register(RegisterColorHandlersEvent.Block, Block...)} pour ses blocs de modules, et donne {@code "tintindex": 0}
 * aux faces de leur modele qui s'allument.
 */
public final class ModuleColors implements BlockColor {
    public static final ModuleColors INSTANCE = new ModuleColors();

    private ModuleColors() {}

    @Override
    public int getColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (tintIndex != 0) {
            return -1;
        }
        if (level == null || pos == null || !state.hasProperty(MachineModuleBlock.LINKED)) {
            return ModuleTint.UNLINKED;
        }
        boolean linked = state.getValue(MachineModuleBlock.LINKED);
        if (!linked) {
            return ModuleTint.UNLINKED;
        }
        return ModuleTint.color(true, ModuleLinks.claimants(ModuleView.of((BlockGetter) level), pos), host -> family(level, host));
    }

    private static Optional<MachineFamily> family(BlockGetter level, BlockPos host) {
        return level.getBlockEntity(host) instanceof ModuleHost machine
                ? machine.moduleFamily().flatMap(PikoRegistries.MACHINE_FAMILIES::getOptional)
                : Optional.empty();
    }

    /** Teinte ces blocs de modules (a appeler depuis l'evenement des couleurs de blocs, cote client). */
    public static void register(RegisterColorHandlersEvent.Block event, Block... modules) {
        event.register(INSTANCE, modules);
    }

    /** Leurs objets restent gris : un module dans l'inventaire n'est relie a rien. */
    public static void register(RegisterColorHandlersEvent.Item event, ItemLike... modules) {
        event.register((stack, tintIndex) -> tintIndex == 0 ? 0xFF000000 | ModuleTint.UNLINKED : -1, modules);
    }
}
