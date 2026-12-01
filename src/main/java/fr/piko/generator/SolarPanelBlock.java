package fr.piko.generator;

import fr.piko.api.energy.SolarTier;
import fr.piko.block.PikoEntityBlock;
import java.util.function.Supplier;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SolarPanelBlock extends PikoEntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);
    private final Supplier<? extends SolarTier> tier;

    /** {@code tier} est lu a la demande : le registre des paliers est rempli apres celui des blocs. */
    public SolarPanelBlock(Supplier<? extends SolarTier> tier, Properties properties) {
        super(properties, PikoBlockEntities.SOLAR_PANEL);
        this.tier = tier;
    }

    public SolarTier tier() {
        return tier.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
