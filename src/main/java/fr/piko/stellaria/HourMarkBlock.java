package fr.piko.stellaria;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Une marque d'heure du Cadran : une rune de laiton sur le bord du disque. Le Chronarque l'allume pour annoncer un secteur ;
 * l'allumage n'est qu'un etat de bloc, rien ne se casse jamais.
 */
public class HourMarkBlock extends Block {
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public HourMarkBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }
}
