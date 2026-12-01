package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import fr.piko.api.storage.DiskType;
import fr.piko.api.storage.ResourceKind;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

class AddonDiskContentsTest {
    private static final ResourceKind<String> WORD = new ResourceKind<>(Codec.STRING, ByteBufCodecs.STRING_UTF8) {
        @Override
        public Component name(String value) {
            return Component.literal(value);
        }

        @Override
        public ItemStack icon(String value) {
            return ItemStack.EMPTY;
        }
    };
    private static final DiskType<String> WORD_DISK = new DiskType<>(() -> WORD);
    private static final ResourceLocation ID = ResourceLocation.parse("t:word_disk");

    private static AddonDiskContents load(CompoundTag tag) {
        return AddonDiskContents.load(tag, NbtOps.INSTANCE, id -> id.equals(ID) ? WORD_DISK : null);
    }

    private static CompoundTag entry(net.minecraft.nbt.Tag value, long count) {
        CompoundTag entry = new CompoundTag();
        entry.put("value", value);
        entry.putLong("count", count);
        return entry;
    }

    @Test
    void knownSectionRoundTrips() {
        AddonDiskContents contents = new AddonDiskContents();
        contents.set(ID, Codec.STRING, "a", 30);
        contents.set(ID, Codec.STRING, "b", 5);
        AddonDiskContents read = load(contents.save(NbtOps.INSTANCE));
        assertEquals(Map.of("a", 30L, "b", 5L), read.values(ID));
        assertEquals(35, read.total(ID));
        assertEquals(2, read.types(ID));
    }

    @Test
    void unknownSectionIsKeptRaw() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        list.add(entry(StringTag.valueOf("x"), 7));
        tag.put("gone:disk", list);
        tag.put("pas un identifiant!", IntTag.valueOf(3));
        AddonDiskContents read = load(tag);
        assertEquals(tag, read.save(NbtOps.INSTANCE));
        assertTrue(!read.isEmpty());
    }

    @Test
    void unreadableEntryKeepsWholeSectionRaw() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        list.add(entry(StringTag.valueOf("a"), 3));
        list.add(entry(IntTag.valueOf(42), 2)); // pas une chaine : illisible pour Codec.STRING
        tag.put(ID.toString(), list);
        AddonDiskContents read = load(tag);
        assertTrue(read.isRaw(ID));
        assertEquals(Map.of(), read.values(ID));
        assertEquals(tag, read.save(NbtOps.INSTANCE));
        read.set(ID, Codec.STRING, "z", 1);
        assertEquals(tag, read.save(NbtOps.INSTANCE), "une section brute ne prend rien");
    }

    @Test
    void nonPositiveCountsAreDropped() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        list.add(entry(StringTag.valueOf("a"), 0));
        list.add(entry(StringTag.valueOf("b"), -4));
        list.add(entry(StringTag.valueOf("c"), 9));
        tag.put(ID.toString(), list);
        assertEquals(Map.of("c", 9L), load(tag).values(ID));
    }

    @Test
    void emptyContentsSaveNothing() {
        AddonDiskContents contents = new AddonDiskContents();
        assertTrue(contents.isEmpty());
        contents.set(ID, Codec.STRING, "a", 3);
        contents.set(ID, Codec.STRING, "a", 0);
        assertTrue(contents.isEmpty());
        assertTrue(contents.save(NbtOps.INSTANCE).isEmpty());
    }

    private static ResourceKind<String> kindWith(Codec<String> codec) {
        return new ResourceKind<>(codec, ByteBufCodecs.STRING_UTF8) {
            @Override
            public Component name(String value) {
                return Component.literal(value);
            }

            @Override
            public ItemStack icon(String value) {
                return ItemStack.EMPTY;
            }
        };
    }

    private static CompoundTag oneWordSection(String id) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        list.add(entry(StringTag.valueOf("a"), 3));
        tag.put(id, list);
        return tag;
    }

    @Test
    void throwingCodecAtLoadKeepsSectionRaw() {
        ResourceKind<String> broken = kindWith(Codec.STRING.xmap(s -> {
            throw new IllegalStateException("codec fautif");
        }, s -> s));
        DiskType<String> type = new DiskType<>(() -> broken);
        CompoundTag tag = oneWordSection(ID.toString());
        AddonDiskContents read = AddonDiskContents.load(tag, NbtOps.INSTANCE, id -> type);
        assertTrue(read.isRaw(ID));
        assertEquals(tag, read.save(NbtOps.INSTANCE));
    }

    @Test
    void throwingKindAtLoadKeepsSectionRaw() {
        DiskType<String> type = new DiskType<>(() -> {
            throw new IllegalStateException("type fautif");
        });
        CompoundTag tag = oneWordSection(ID.toString());
        AddonDiskContents read = AddonDiskContents.load(tag, NbtOps.INSTANCE, id -> type);
        assertTrue(read.isRaw(ID));
        assertEquals(tag, read.save(NbtOps.INSTANCE));
    }

    @Test
    void throwingEncodeAtSaveDoesNotEscape() {
        Codec<String> broken = Codec.STRING.xmap(s -> s, s -> {
            throw new IllegalStateException("codec fautif");
        });
        AddonDiskContents contents = new AddonDiskContents();
        contents.set(ID, broken, "a", 3);
        contents.set(ID, Codec.STRING, "b", 2);
        CompoundTag saved = contents.save(NbtOps.INSTANCE);
        assertTrue(saved.contains(ID.toString()));
    }

    @Test
    void encodableTellsWhatCanBeSaved() {
        Codec<String> refusing = Codec.STRING.validate(s -> s.startsWith("!")
                ? com.mojang.serialization.DataResult.error(() -> "refuse") : com.mojang.serialization.DataResult.success(s));
        Codec<String> throwing = Codec.STRING.xmap(s -> s, s -> {
            throw new IllegalStateException("codec fautif");
        });
        assertTrue(AddonDiskContents.encodable(Codec.STRING, NbtOps.INSTANCE, "a"));
        assertTrue(!AddonDiskContents.encodable(refusing, NbtOps.INSTANCE, "!a"));
        assertTrue(!AddonDiskContents.encodable(throwing, NbtOps.INSTANCE, "a"));
    }

    @Test
    void totalIsCapped() {
        AddonDiskContents contents = new AddonDiskContents();
        contents.set(ID, Codec.STRING, "a", Long.MAX_VALUE);
        contents.set(ID, Codec.STRING, "b", 5);
        assertEquals(Long.MAX_VALUE, contents.total(ID));
    }
}
