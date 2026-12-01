package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.storage.NetworkBlock;
import fr.piko.api.storage.StackKey;
import fr.piko.api.storage.StoredItem;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/** Les types du stockage que l'API ouvre aux addons : la cle d'objet, l'objet stocke et le marqueur des blocs du reseau. */
class StorageTypesTest {
    @Test
    void stackKeyIgnoresCountAndKeepsComponents() {
        StackKey five = new StackKey(new ItemStack(Items.DIAMOND, 5));
        StackKey one = new StackKey(new ItemStack(Items.DIAMOND));
        assertEquals(one, five);
        assertEquals(one.hashCode(), five.hashCode());
        assertEquals(1, five.stack().getCount());
        ItemStack named = new ItemStack(Items.DIAMOND);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Brillant"));
        assertNotEquals(one, new StackKey(named));
    }

    @Test
    void storedItemNormalizesTemplate() {
        StoredItem stored = new StoredItem(new ItemStack(Items.IRON_INGOT, 64), 300);
        assertEquals(1, stored.template().getCount());
        assertTrue(stored.matches(new ItemStack(Items.IRON_INGOT, 3)));
        assertNotEquals(stored, new StoredItem(new ItemStack(Items.IRON_INGOT), 299));
    }

    @Test
    void networkBlockIsTheApiMarker() {
        assertTrue(PikoBlocks.DATA_CABLE.get() instanceof NetworkBlock);
    }
}
