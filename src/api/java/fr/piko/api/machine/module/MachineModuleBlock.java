package fr.piko.api.machine.module;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Le bloc d'un module de machine (ou d'une rallonge). Il ne fait jamais de tick : quand un voisin change, il demande aux machines qui
 * l'atteignent de recalculer leurs modules. {@link #LINKED} dit s'il est relie : un modele allume, de la couleur de la famille de la
 * machine ; eteint et gris sinon.
 */
public abstract class MachineModuleBlock extends Block {
    public static final BooleanProperty LINKED = BooleanProperty.create("linked");

    protected MachineModuleBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LINKED, false));
    }

    /** Le module de ce bloc, dans le registre {@code piko:machine_module}. */
    public abstract ResourceKey<MachineModule> module();

    /**
     * La face par laquelle ce module tient a son support, du module vers le bloc qui le porte (celui contre lequel on l'a pose), ou null
     * s'il ne le sait pas. Un module fixe a une machine, ou a une rallonge qui y mene, reste a elle meme si une autre machine le touche
     * ({@link ModuleLinks#claimants}). Par defaut null : la regle des disputes s'applique.
     */
    @Nullable
    public Direction support(BlockState state) {
        return null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKED);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            for (BlockPos host : ModuleLinks.hostsReaching(ModuleView.of(level), pos)) {
                ModuleLinks.refresh(level, host);
            }
        }
    }
}
