package fr.piko.api.machine;

import fr.piko.api.machine.module.ModuleHost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base des blocs a entite de Piko : tick cote serveur et contenu a lacher quand on casse le bloc. */
public abstract class PikoBlockEntity extends BlockEntity {
    protected PikoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void serverTick() {}

    /**
     * Une machine a modules ({@link ModuleHost}) programme une mise a jour de son bloc au chargement : la liaison de ses modules, qui
     * n'est pas sauvegardee, se recalcule une fois (voir {@link PikoEntityBlock}).
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (this instanceof ModuleHost && level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    /** Appele quand le bloc est retire : lacher l'inventaire (l'energie, elle, suit l'objet). */
    public void dropContents(Level level, BlockPos pos) {}
}
