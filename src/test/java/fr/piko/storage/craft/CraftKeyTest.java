package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class CraftKeyTest {
    @Test
    void itemKeysIgnoreCount() {
        assertEquals(CraftKey.of(new ItemStack(Items.DIAMOND, 5)), CraftKey.of(new ItemStack(Items.DIAMOND)));
    }

    @Test
    void fluidKeysIgnoreAmount() {
        CraftKey a = CraftKey.of(new FluidStack(Fluids.WATER, 250));
        CraftKey b = CraftKey.of(new FluidStack(Fluids.WATER, 1000));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, CraftKey.of(new FluidStack(Fluids.LAVA, 250)));
    }

    @Test
    void unitsRoundUpForFluids() {
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 250));
        assertEquals(1, water.units(1));
        assertEquals(1, water.units(1000));
        assertEquals(2, water.units(1001));
        assertEquals(7, CraftKey.of(new ItemStack(Items.STICK)).units(7));
    }

    @Test
    void iconIsTheItemOrTheFilledBucket() {
        assertTrue(ItemStack.isSameItem(new ItemStack(Items.STICK), CraftKey.of(new ItemStack(Items.STICK)).icon()));
        assertTrue(ItemStack.isSameItem(new ItemStack(Items.WATER_BUCKET), CraftKey.of(new FluidStack(Fluids.WATER, 1)).icon()));
    }

    @Test
    void unknownTypeIsAnErrorNotAnException() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "gas");
        assertTrue(CraftKey.CODEC.parse(NbtOps.INSTANCE, tag).error().isPresent());
    }

    @Test
    void streamCodecRoundTrip() {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), ConnectionType.NEOFORGE);
        List<CraftKey> keys = List.of(CraftKey.of(new ItemStack(Items.STICK)), CraftKey.of(new FluidStack(Fluids.LAVA, 1)),
                CraftKey.chemical(ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen")));
        keys.forEach(k -> CraftKey.STREAM_CODEC.encode(buf, k));
        keys.forEach(k -> assertEquals(k, CraftKey.STREAM_CODEC.decode(buf)));
    }

    @Test
    void codecRoundTrip() {
        for (CraftKey k : List.of(CraftKey.of(new ItemStack(Items.STICK)), CraftKey.of(new FluidStack(Fluids.LAVA, 1)),
                CraftKey.chemical(ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen")))) {
            Tag tag = CraftKey.CODEC.encodeStart(NbtOps.INSTANCE, k).getOrThrow();
            assertEquals(k, CraftKey.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        }
    }
}
