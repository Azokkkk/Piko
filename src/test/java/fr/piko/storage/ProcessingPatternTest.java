package fr.piko.storage;

import static fr.piko.storage.craft.CraftFixtures.STICKS;
import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.key;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class ProcessingPatternTest {
    @Test
    void inputsMergeByKeyInSlotOrder() {
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 1), e(Fluids.WATER, 250), e(Items.IRON_ORE, 2)), List.of(e(Items.RAW_IRON, 2)));
        assertEquals(List.of(key(Items.IRON_ORE), CraftKey.of(new FluidStack(Fluids.WATER, 1))), List.copyOf(p.inputs().keySet()));
        assertEquals(3L, p.inputs().get(key(Items.IRON_ORE)));
    }

    @Test
    void firstOutputIsPrimary() {
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 2), e(Items.GRAVEL, 1)));
        assertEquals(key(Items.RAW_IRON), p.primaryOutput());
        assertEquals(2, p.primaryCount());
        assertEquals(0, p.energyPerOperation());
    }

    @Test
    void constructorClampsDropsAndTruncates() {
        List<CraftingMemory.Contents.Entry> ten = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ten.add(e(Items.STONE, 1));
        }
        assertEquals(9, proc(ten, List.of(e(Items.STONE, 1))).inputEntries().size());
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 0), e(Items.IRON_ORE, 10_000), e(Items.ENDER_PEARL, 5_000), e(Fluids.WATER, 100_000)), List.of());
        assertEquals(List.of(e(Items.IRON_ORE, 4_096), e(Items.ENDER_PEARL, 1_024), e(Fluids.WATER, 64_000)), p.inputEntries());
        assertFalse(p.isValid()); // aucune sortie
    }

    @Test
    void chemicalEntriesRoundTripAndAreBounded() {
        CraftKey gas = CraftKey.chemical(ResourceLocation.fromNamespaceAndPath("mekanism", "sulfur_dioxide"));
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 1)), List.of(new CraftingMemory.Contents.Entry(gas, 1_000_000)));
        assertEquals(ProcessingPattern.MAX_FLUID, p.outputEntries().getFirst().amount());
        assertEquals(p, Pattern.CODEC.parse(NbtOps.INSTANCE, Pattern.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow()).getOrThrow());
    }

    @Test
    void patternCodecReadsBothKinds() {
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 1), e(Fluids.WATER, 100)), List.of(e(Items.RAW_IRON, 2)));
        CompoundTag tag = (CompoundTag) Pattern.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow();
        assertEquals("processing", tag.getString("kind"));
        assertEquals(p, Pattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        assertEquals(STICKS, Pattern.CODEC.parse(NbtOps.INSTANCE, Pattern.CODEC.encodeStart(NbtOps.INSTANCE, STICKS).getOrThrow()).getOrThrow());
    }

    // le format stocke d'un motif de traitement (le composant de l'objet) : fige, comme celui du motif d'etabli. Les motifs deja graves
    // doivent toujours se lire, et un changement de format doit etre voulu : ce test casse alors.
    @Test
    void storedFormatUnchanged() {
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 2), e(Fluids.WATER, 250)), List.of(e(Items.RAW_IRON, 4), e(Items.GRAVEL, 1)));
        CompoundTag tag = (CompoundTag) ProcessingPattern.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow();
        assertEquals(Set.of("inputs", "outputs"), tag.getAllKeys());
        CompoundTag first = tag.getList("inputs", 10).getCompound(0);
        assertEquals(Set.of("key", "amount"), first.getAllKeys(), "les champs d'une entree");
        assertEquals(p, ProcessingPattern.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void storedFormatMatchesEngravedPatterns() throws Exception {
        // etat exact d'un motif deja grave : entrees puis sorties, chacune {key, amount} ; la cle porte son type (objet ou liquide)
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 2), e(Fluids.WATER, 250)), List.of(e(Items.RAW_IRON, 4), e(Items.GRAVEL, 1)));
        Tag tag = ProcessingPattern.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow();
        String stored = "{inputs:[{amount:2L,key:{stack:{count:1,id:\"minecraft:iron_ore\"},type:\"item\"}},"
                + "{amount:250L,key:{fluid:{amount:1,id:\"minecraft:water\"},type:\"fluid\"}}],"
                + "outputs:[{amount:4L,key:{stack:{count:1,id:\"minecraft:raw_iron\"},type:\"item\"}},"
                + "{amount:1L,key:{stack:{count:1,id:\"minecraft:gravel\"},type:\"item\"}}]}";
        assertEquals(stored, tag.toString());
        // et la lecture : ce texte, tel qu'un monde existant le garde, redonne le meme motif
        assertEquals(p, ProcessingPattern.CODEC.parse(NbtOps.INSTANCE, TagParser.parseTag(stored)).getOrThrow());
    }

    @Test
    void validNeedsAnInputAndAnOutput() {
        assertTrue(proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 1))).isValid());
        assertFalse(proc(List.of(), List.of(e(Items.RAW_IRON, 1))).isValid());
        // une cle vide (air) est retiree : il ne reste aucune entree
        assertFalse(proc(List.of(new CraftingMemory.Contents.Entry(CraftKey.of(ItemStack.EMPTY), 5)), List.of(e(Items.RAW_IRON, 1))).isValid());
    }

    @Test
    void maxAmountDependsOnTheKey() {
        assertEquals(64L * 64, ProcessingPattern.maxAmount(key(Items.STONE)));
        assertEquals(64L * 16, ProcessingPattern.maxAmount(key(Items.ENDER_PEARL)));
        assertEquals(64L, ProcessingPattern.maxAmount(key(Items.DIAMOND_PICKAXE)));
        assertEquals(64_000L, ProcessingPattern.maxAmount(CraftKey.of(new FluidStack(Fluids.WATER, 1))));
    }

    @Test
    void decodingNeverRejectsOutOfRangeValues() {
        // un motif forge ou ancien : quantites negatives, enormes, trop d'entrees. Il doit se lire, normalise, jamais disparaitre.
        CompoundTag tag = (CompoundTag) Pattern.CODEC.encodeStart(NbtOps.INSTANCE,
                proc(List.of(e(Items.IRON_ORE, 1)), List.of(e(Items.RAW_IRON, 1)))).getOrThrow();
        ProcessingPattern parsed = (ProcessingPattern) Pattern.CODEC.parse(NbtOps.INSTANCE, forged(tag)).getOrThrow();
        assertEquals(List.of(e(Items.IRON_ORE, 4_096)), parsed.inputEntries());
        assertEquals(List.of(e(Items.RAW_IRON, 1)), parsed.outputEntries());
    }

    private static CompoundTag forged(CompoundTag valid) {
        CompoundTag copy = valid.copy();
        ListTag inputs = new ListTag();
        CompoundTag huge = (CompoundTag) valid.getList("inputs", 10).get(0).copy();
        huge.putLong("amount", Long.MAX_VALUE);
        CompoundTag negative = huge.copy();
        negative.putLong("amount", -5);
        inputs.add(negative);
        inputs.add(huge);
        copy.put("inputs", inputs);
        return copy;
    }

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), ConnectionType.NEOFORGE);
    }

    // ecrit a la main le format reseau d'un motif : deux listes d'entrees VALIDES, de tailles choisies. Une liste non bornee
    // les lirait sans erreur : seule la borne de ByteBufCodecs.list(n) peut refuser ce paquet.
    private static RegistryFriendlyByteBuf wire(int inputCount, int outputCount) {
        RegistryFriendlyByteBuf buf = buffer();
        for (int count : new int[] {inputCount, outputCount}) {
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                CraftingMemory.Contents.Entry.STREAM_CODEC.encode(buf, e(Items.STONE, 1));
            }
        }
        return buf;
    }

    @Test
    void streamCodecRoundTrips() {
        ProcessingPattern p = proc(List.of(e(Items.IRON_ORE, 3), e(Fluids.WATER, 250)), List.of(e(Items.RAW_IRON, 2), e(Items.GRAVEL, 1)));
        RegistryFriendlyByteBuf buf = buffer();
        ProcessingPattern.STREAM_CODEC.encode(buf, p);
        assertEquals(p, ProcessingPattern.STREAM_CODEC.decode(buf));
        // les tailles maximales passent : le paquet forge ci-dessous ne differe que d'une entree
        assertEquals(ProcessingPattern.MAX_INPUTS, ProcessingPattern.STREAM_CODEC.decode(wire(ProcessingPattern.MAX_INPUTS, ProcessingPattern.MAX_OUTPUTS)).inputEntries().size());
    }

    @Test
    void streamCodecRefusesTooManyInputs() {
        assertThrows(DecoderException.class, () -> ProcessingPattern.STREAM_CODEC.decode(wire(ProcessingPattern.MAX_INPUTS + 1, 1)));
    }

    @Test
    void streamCodecRefusesTooManyOutputs() {
        assertThrows(DecoderException.class, () -> ProcessingPattern.STREAM_CODEC.decode(wire(1, ProcessingPattern.MAX_OUTPUTS + 1)));
    }

    @Test
    void amountTextFollowsTheKeyKind() {
        assertEquals("5", key(Items.STONE).amountText(5).getString());
        TranslatableContents fluid = (TranslatableContents) CraftKey.of(new FluidStack(Fluids.WATER, 1)).amountText(250).getContents();
        assertEquals("gui.piko.craft.mb", fluid.getKey());
        assertEquals(List.of(250L), List.of(fluid.getArgs()));
    }
}
