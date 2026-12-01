package fr.pikofarm.machine.chamber;

import fr.piko.api.machine.PikoBlockEntity;
import fr.pikofarm.machine.FarmModularMachineBlock;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Le controleur de la chambre de fusion, et celui du fabricateur Piko qui en herite : au centre d'une face du cube, sa facade vers l'exterieur ({@link #FACING}). Il dit si
 * la chambre est formee ({@link #FORMED}) et montre sur sa bande le palier de ses coeurs ; le kit de palier ne le monte pas, ce sont
 * les coeurs qui decident. Un clic droit relit la forme tout de suite.
 */
public class FusionChamberBlock extends FarmModularMachineBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public FusionChamberBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
        registerDefaultState(defaultBlockState().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORMED);
    }

    /** Le palier vient des coeurs (le plus faible) : le kit de palier de Piko ne s'y applique pas. */
    @Override
    public boolean tiered(BlockState state) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ShellMachineBlockEntity machine) {
            machine.validate();
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
