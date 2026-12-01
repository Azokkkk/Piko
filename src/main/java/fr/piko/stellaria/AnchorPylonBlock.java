package fr.piko.stellaria;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Un bloc de pylone d'ancrage du Puits (un pylone en a 16, en 2 x 2 x 4) : un pilier d'obsidienne aux runes violettes. Le Devoreur
 * en allume un pour annoncer la singularite ; l'allumage n'est qu'un etat de bloc, rien ne se casse jamais.
 */
public class AnchorPylonBlock extends Block {
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public AnchorPylonBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }
}
