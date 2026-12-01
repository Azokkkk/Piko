package fr.pikofarm.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** les mutations reussies, champ facultatif du disque de recherche. */
class ResearchStateTest {
    private static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("pikofarm", "iron");
    private static final ResourceLocation REINFORCED = ResourceLocation.fromNamespaceAndPath("pikofarm", "dna_mutation/reinforced_iron");

    /** Un disque, sans le champ, se relit sans mutation ; un etat sans mutation s'ecrit comme au lot 2. */
    @Test
    void lotTwoResearchStateReads() throws Exception {
        CompoundTag disk = TagParser.parseTag("{nodes:[\"analysis\",\"dna_extraction\"],discovered:[\"pikofarm:iron\"]}");
        ResearchState read = ResearchState.CODEC.parse(NbtOps.INSTANCE, disk).getOrThrow();
        assertTrue(read.mutations().isEmpty());
        assertEquals(Set.of(IRON), read.discovered());
        assertTrue(read.has(ResearchTree.DNA_EXTRACTION));
        assertEquals(disk, ResearchState.CODEC.encodeStart(NbtOps.INSTANCE, read).getOrThrow(), "sans mutation, le disque s'ecrit sans le champ");
    }

    /** Une mutation notee se garde dans la sauvegarde et le paquet, et l'union des disques la garde. */
    @Test
    void mutationsRoundTripAndMerge() {
        ResearchState state = ResearchState.NONE.withNode(ResearchTree.MOLECULAR_RESEARCH).withMutation(REINFORCED);
        assertEquals(Set.of(REINFORCED), state.mutations());
        assertEquals(state, ResearchState.CODEC.parse(NbtOps.INSTANCE, ResearchState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow())
                .getOrThrow());
        ByteBuf buffer = Unpooled.buffer();
        ResearchState.STREAM_CODEC.encode(buffer, state);
        assertEquals(state, ResearchState.STREAM_CODEC.decode(buffer));
        ResearchState other = ResearchState.NONE.withDiscovered(IRON);
        ResearchState union = other.union(state);
        assertEquals(Set.of(REINFORCED), union.mutations());
        assertTrue(union.withNode(ResearchTree.ENERGY_RESEARCH).mutations().contains(REINFORCED), "un noeud ajoute garde les mutations");
        assertTrue(union.withDiscovered(IRON).mutations().contains(REINFORCED), "une decouverte garde les mutations");
        assertFalse(ResearchState.NONE.withNode(ResearchTree.ENERGY_RESEARCH).mutations().contains(REINFORCED));
    }
}
