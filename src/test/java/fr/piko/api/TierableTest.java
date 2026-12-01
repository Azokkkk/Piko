package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.Tierable;
import fr.piko.item.MachineTierKitItem;
import fr.piko.machine.MachineKind;
import fr.piko.registry.PikoBlocks;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

/** Les paliers dans l'API : la qualite, Tierable, et le kit de palier qui passe par lui. */
class TierableTest {
    @Test
    void qualityFollowsTier() {
        assertEquals(1, MachineTier.BASE.quality());
        assertEquals(2, MachineTier.ADVANCED.quality());
        assertEquals(3, MachineTier.ELITE.quality());
        assertEquals(4, MachineTier.ULTIMATE.quality());
    }

    @Test
    void tierOfBlockWithoutPropertyIsEmpty() {
        assertEquals(Optional.empty(), Tierable.tierOf(Blocks.STONE.defaultBlockState()));
        assertFalse(Tierable.canUpgrade(Blocks.STONE.defaultBlockState(), MachineTier.ADVANCED));
    }

    @Test
    void crusherIsTierable() {
        BlockState crusher = PikoBlocks.CRUSHER.get().defaultBlockState();
        assertEquals(Optional.of(MachineTier.BASE), Tierable.tierOf(crusher));
        assertTrue(Tierable.canUpgrade(crusher, MachineTier.ADVANCED));
    }

    @Test
    void kitSkipsTiersInOrder() {
        assertFalse(Tierable.canUpgrade(PikoBlocks.CRUSHER.get().defaultBlockState(), MachineTier.ELITE));
    }

    @Test
    void tieredMachinesListsSevenNames() {
        Component expected = ComponentUtils.formatList(MachineKind.all().stream().filter(MachineKind::tiered)
                .map(kind -> (Component) Component.translatable(kind.translationKey())).toList(), Component.literal(", "));
        assertEquals(7, MachineKind.all().stream().filter(MachineKind::tiered).count());
        assertEquals(expected.getString(), MachineTierKitItem.tieredMachines().getString());
    }
}
