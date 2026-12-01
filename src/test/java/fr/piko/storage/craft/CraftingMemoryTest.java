package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class CraftingMemoryTest {
    static CraftKey key(Item item) {
        return CraftKey.of(new ItemStack(item));
    }

    @Test
    void takeAllIsAllOrNothing() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 3);
        assertFalse(m.takeAll(Map.of(key(Items.OAK_LOG), 2L, key(Items.OAK_PLANKS), 1L)));
        assertEquals(3, m.get(key(Items.OAK_LOG)));
        assertTrue(m.takeAll(Map.of(key(Items.OAK_LOG), 2L)));
        assertEquals(1, m.get(key(Items.OAK_LOG)));
    }

    @Test
    void unitsArePerKeyRoundedUp() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 5);
        m.add(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 1500);
        assertEquals(7, m.units());
    }

    @Test
    void unitsSaturateInsteadOfWrappingAround() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), Long.MAX_VALUE);
        m.add(key(Items.COAL), Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, m.units());
    }

    @Test
    void emptyAfterTakingEverything() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        assertEquals(4, m.take(key(Items.STICK), 10));
        assertTrue(m.isEmpty());
        assertTrue(m.contents().entries().isEmpty());
    }

    @Test
    void contentsRoundTrip() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        m.add(key(Items.OAK_LOG), 1);
        Tag tag = CraftingMemory.Contents.CODEC.encodeStart(NbtOps.INSTANCE, m.contents()).getOrThrow();
        assertEquals(m.view(), CraftingMemory.of(CraftingMemory.Contents.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow()).view());
    }

    @Test
    void contentsCopiesItsList() {
        List<CraftingMemory.Contents.Entry> entries = new ArrayList<>(List.of(new CraftingMemory.Contents.Entry(key(Items.STICK), 4)));
        CraftingMemory.Contents contents = new CraftingMemory.Contents(entries);
        entries.clear();
        assertEquals(1, contents.entries().size());
        assertThrows(UnsupportedOperationException.class, () -> contents.entries().clear());
    }

    @Test
    void contentsStreamCodecRoundTrip() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        m.add(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 1500);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), ConnectionType.NEOFORGE);
        CraftingMemory.Contents.STREAM_CODEC.encode(buf, m.contents());
        assertEquals(m.view(), CraftingMemory.of(CraftingMemory.Contents.STREAM_CODEC.decode(buf)).view());
    }
}
