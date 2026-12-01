package fr.piko.stellaria;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Un bloc de pilier de la Couronne celeste : un abri contre l'etoile. Il se fele (1) puis fond (2) sous les supernovas ; fondu,
 * il ne couvre plus ({@code BossCover}), eclaire a 12 et porte une texture rougeoyante. La fissure n'est qu'un etat de bloc : rien ne
 * se casse jamais, et le pilier revient a 0 quand l'arene se repose.
 */
public class CrownPillarBlock extends Block {
    public static final int MOLTEN = 2;
    public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, MOLTEN);

    public CrownPillarBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRACKS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACKS);
    }
}
