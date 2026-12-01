package fr.piko.stellaria;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * La pierre d'horizon du Puits : intacte (0), qui craque (1) quand le Devoreur va ronger son anneau, rongee (2) : noire et eteinte.
 * L'etat n'est qu'un etat de bloc : rien ne se casse jamais, et tout revient intact quand l'arene se repose (sauf l'horizon).
 */
public class HorizonStoneBlock extends Block {
    public static final int INTACT = 0;
    public static final int CRACKING = 1;
    public static final int ERODED = 2;
    public static final IntegerProperty ERODE = IntegerProperty.create("erode", INTACT, ERODED);

    public HorizonStoneBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ERODE, INTACT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ERODE);
    }
}
