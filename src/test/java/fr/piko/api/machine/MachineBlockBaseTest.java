package fr.piko.api.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.PikoTagKeys;
import fr.piko.block.MachineBlock;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

/** Les blocs de base de l'API : les machines de Piko passent par eux. */
class MachineBlockBaseTest {
    @Test
    void machineBlockIsOriented() {
        assertTrue(OrientedMachineBlock.class.isAssignableFrom(MachineBlock.class));
    }

    @Test
    void crusherHasApiProperties() {
        BlockState state = PikoBlocks.CRUSHER.get().defaultBlockState();
        assertTrue(state.hasProperty(OrientedMachineBlock.FACING));
        assertTrue(state.hasProperty(OrientedMachineBlock.LIT));
        assertTrue(state.hasProperty(OrientedMachineBlock.POWERED));
    }

    @Test
    void wrenchTagMatchesPiko() {
        assertEquals(PikoTags.Items.WRENCHES, PikoTagKeys.WRENCHES);
    }

    @Test
    void defaultMenuProviderIsTheEntity() {
        BlockState state = PikoBlocks.CRUSHER.get().defaultBlockState();
        // la machine de Piko n'est pas un MenuProvider : le crochet par defaut de l'API ne lui donne pas de menu
        assertNull(PikoEntityBlock.entityMenu(new ProcessingMachineBlockEntity(BlockPos.ZERO, state)));
        // un coffre en est un : c'est son propre menu qui s'ouvre
        ChestBlockEntity chest = new ChestBlockEntity(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        assertSame(chest, PikoEntityBlock.entityMenu(chest));
    }
}
