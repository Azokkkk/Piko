package fr.piko.battery;

import fr.piko.api.energy.BatteryTier;
import java.util.function.Supplier;
import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Batterie : chaque face recoit, donne, fait les deux ou rien, selon son reglage (voir {@link BatteryBlockEntity}) ; par defaut l'avant (marque
 * d'une croix) donne et les autres faces recoivent. CHARGE allume 0 a 5 barres de jauge.
 */
public class BatteryBlock extends PikoEntityBlock {
    public static final DirectionProperty FACING = DirectionalBlock.FACING;
    public static final int GAUGE_BARS = 5;
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, GAUGE_BARS);
    private final Supplier<? extends BatteryTier> tier;

    /** {@code tier} est lu a la demande : le registre des paliers est rempli apres celui des blocs. */
    public BatteryBlock(Supplier<? extends BatteryTier> tier, Properties properties) {
        super(properties, PikoBlockEntities.BATTERY);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHARGE, 0));
    }

    /** Nombre de barres allumees : 0 si vide, 1 des le premier FE, 5 au-dela de 80 %. */
    public static int chargeLevel(int stored, int capacity) {
        if (stored <= 0 || capacity <= 0) {
            return 0;
        }
        return (int) Math.min(GAUGE_BARS, ((long) stored * GAUGE_BARS + capacity - 1) / capacity);
    }

    public BatteryTier tier() {
        return tier.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    /** La cle tourne la batterie : ses faces reglees tournent avec elle, et les caches de capacites des voisins doivent se relire. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState.is(this) && oldState.getValue(FACING) != state.getValue(FACING)) {
            level.invalidateCapabilities(pos);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
