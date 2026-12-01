package fr.piko.pikocat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.pikocat.PikoCatUpgrades.Slot;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Ameliorations du PikoCat : un entier compact pour le reseau, un tag pour la sauvegarde. */
class PikoCatUpgradesTest {
    @Test
    void packRoundTripsEveryCombination() {
        for (int claws = 0; claws <= 5; claws++) {
            for (int flags = 0; flags < 16; flags++) {
                PikoCatUpgrades upgrades = new PikoCatUpgrades(claws, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
                assertEquals(upgrades, PikoCatUpgrades.unpack(upgrades.pack()));
            }
        }
    }

    @Test
    void clawDamageMatchesDesign() {
        float[] expected = {0f, 4f, 5f, 6f, 7f, 9f};
        for (int level = 0; level <= 5; level++) {
            assertEquals(expected[level], PikoCatUpgrades.EMPTY.with(Slot.CLAWS, level).clawDamage());
        }
    }

    @Test
    void emptyTagLoadsEmpty() {
        assertEquals(PikoCatUpgrades.EMPTY, PikoCatUpgrades.load(new CompoundTag()));
    }

    @Test
    void saveLoadRoundTrip() {
        PikoCatUpgrades upgrades = new PikoCatUpgrades(3, true, false, true, true);
        assertEquals(upgrades, PikoCatUpgrades.load(upgrades.save()));
    }

    @Test
    void unpackIgnoresBadClaws() {
        assertEquals(0, PikoCatUpgrades.unpack(7).claws());
    }
}
