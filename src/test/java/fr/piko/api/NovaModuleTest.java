package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.nova.NovaModule;
import fr.piko.api.nova.NovaModuleEffect;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;

/** Les entrees du registre piko:nova_module : ce que le constructeur refuse, le cout et la piece. */
class NovaModuleTest {
    private static final NovaModuleEffect ON = new NovaModuleEffect() {
        @Override
        public boolean drawing(Player player) {
            return true;
        }
    };
    private static final NovaModuleEffect OFF = new NovaModuleEffect() {
        @Override
        public boolean drawing(Player player) {
            return false;
        }
    };

    @Test
    void refusesBadLevels() {
        assertThrows(IllegalArgumentException.class, () -> new NovaModule(null, 0, 1, false, 0xFFFFFFFF, () -> null, NovaModuleEffect.NONE));
        assertThrows(IllegalArgumentException.class, () -> new NovaModule(null, 1, -1, false, 0xFFFFFFFF, () -> null, NovaModuleEffect.NONE));
    }

    @Test
    void costFollowsTheEntry() {
        assertEquals(12, new NovaModule(null, 3, 4, true, 0, () -> null, ON).costPerTick(null, 3));
        assertEquals(4, new NovaModule(null, 3, 4, false, 0, () -> null, ON).costPerTick(null, 3));
        assertEquals(0, new NovaModule(null, 3, 4, true, 0, () -> null, OFF).costPerTick(null, 3));
        assertEquals(12, new NovaModule(null, 3, 4, true, 0, () -> null, OFF).displayCost(3));
        assertTrue(NovaModuleEffect.NONE.drawing(null), "sans condition, le module tire toujours");
    }

    @Test
    void fitsItsSlot() {
        NovaModule any = new NovaModule(null, 1, 0, false, 0, () -> null, NovaModuleEffect.NONE);
        NovaModule chest = new NovaModule(EquipmentSlot.CHEST, 1, 0, false, 0, () -> null, NovaModuleEffect.NONE);
        assertTrue(any.fits(EquipmentSlot.FEET));
        assertTrue(chest.fits(EquipmentSlot.CHEST));
        assertFalse(chest.fits(EquipmentSlot.HEAD));
    }

    @Test
    void translationKeys() {
        assertEquals("module.piko.flight", NovaModule.translationKey(PikoApi.id("flight")));
    }
}
