package fr.pikofarm.dna;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** le drapeau « fusionne » de l'ADN, facultatif dans les sauvegardes, et sa place dans la meilleure copie. */
class DnaTest {
    private static final ResourceLocation STEEL = ResourceLocation.fromNamespaceAndPath("pikofarm", "steel");

    /** Review Focus 5 : une fiole ou une entree de disque, sans le champ, se relit non fusionnee ; un ADN non fusionne s'ecrit comme au lot 2. */
    @Test
    void lotTwoDnaReadsUnfused() throws Exception {
        CompoundTag vial = TagParser.parseTag("{resource:\"pikofarm:steel\",quality:70,stabilised:1b}");
        Dna read = Dna.CODEC.parse(NbtOps.INSTANCE, vial).getOrThrow();
        assertEquals(new Dna(STEEL, 70, true, false), read);
        assertFalse(read.fused());
        Tag disk = TagParser.parseTag("{entries:[{resource:\"pikofarm:steel\",quality:70},{resource:\"pikofarm:iron\",quality:55,optimised:1b}]}")
                .get("entries");
        DnaDiskContents contents = DnaDiskContents.CODEC.parse(NbtOps.INSTANCE, disk).getOrThrow();
        assertTrue(contents.entries().stream().noneMatch(Dna::fused), "les entrees du disque du lot 2 : " + contents.entries());
        assertEquals(vial, Dna.CODEC.encodeStart(NbtOps.INSTANCE, read).getOrThrow(), "un ADN non fusionne s'ecrit sans le champ");
    }

    /** Le drapeau se garde dans la sauvegarde et dans le paquet envoye aux clients. */
    @Test
    void fusedDnaRoundTrips() {
        Dna fused = new Dna(STEEL, 70).withFused();
        assertEquals(fused, Dna.CODEC.parse(NbtOps.INSTANCE, Dna.CODEC.encodeStart(NbtOps.INSTANCE, fused).getOrThrow()).getOrThrow());
        ByteBuf buffer = Unpooled.buffer();
        Dna.STREAM_CODEC.encode(buffer, fused);
        assertEquals(fused, Dna.STREAM_CODEC.decode(buffer));
    }

    /** Un acier fusionne et un acier analyse sont deux signatures. */
    @Test
    void fusedAndAnalysedSteelAreTwoSignatures() {
        Dna analysed = new Dna(STEEL, 70);
        Dna fused = analysed.withFused();
        assertTrue(fused.fused());
        assertNotEquals(analysed, fused);
        assertEquals(new Dna(STEEL, 70, false, false, true), fused);
        assertEquals(fused, fused.withQuality(70), "les autres copies gardent le drapeau");
        assertTrue(fused.withStabilised().fused() && fused.withOptimised().fused(), "le sequenceur garde le drapeau");
    }

    /** La meilleure copie : la qualite, puis stabilise, puis optimise, puis fusionne. */
    @Test
    void betterRanksFusedLast() {
        Dna plain = new Dna(STEEL, 80);
        Dna fused = plain.withFused();
        assertEquals(fused, Dna.better(plain, fused), "fusionne bat rien");
        assertEquals(new Dna(STEEL, 80, false, true), Dna.better(fused, new Dna(STEEL, 80, false, true)), "optimise bat fusionne");
        assertEquals(new Dna(STEEL, 81), Dna.better(fused, new Dna(STEEL, 81)), "la qualite d'abord");
    }
}
