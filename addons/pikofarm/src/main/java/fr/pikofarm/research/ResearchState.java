package fr.pikofarm.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Ce qu'un reseau sait : les noeuds de recherche faits, les matieres deja decouvertes et les mutations deja reussies (R57, champ
 * facultatif : un disque se relit sans). C'est aussi le contenu d'un disque de recherche.
 */
public record ResearchState(Set<String> nodes, Set<ResourceLocation> discovered, Set<ResourceLocation> mutations) {
    public static final ResearchState NONE = new ResearchState(Set.of(), Set.of(), Set.of());
    private static final Codec<Set<ResourceLocation>> IDS = ResourceLocation.CODEC.listOf()
            .xmap(l -> (Set<ResourceLocation>) new TreeSet<>(l), s -> s.stream().sorted().toList());
    public static final Codec<ResearchState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().xmap(l -> (Set<String>) new TreeSet<>(l), s -> s.stream().sorted().toList())
                    .optionalFieldOf("nodes", Set.of()).forGetter(ResearchState::nodes),
            IDS.optionalFieldOf("discovered", Set.of()).forGetter(ResearchState::discovered),
            IDS.optionalFieldOf("mutations", Set.of()).forGetter(ResearchState::mutations)).apply(i, ResearchState::new));
    public static final StreamCodec<ByteBuf, ResearchState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.collection(HashSet::new)), s -> new HashSet<>(s.nodes()),
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.collection(HashSet::new)), s -> new HashSet<>(s.discovered()),
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.collection(HashSet::new)), s -> new HashSet<>(s.mutations()),
            ResearchState::new);

    public ResearchState {
        nodes = Set.copyOf(nodes);
        discovered = Set.copyOf(discovered);
        mutations = Set.copyOf(mutations);
    }

    /** Un etat sans mutation (les disques prepares, les etats). */
    public ResearchState(Set<String> nodes, Set<ResourceLocation> discovered) {
        this(nodes, discovered, Set.of());
    }

    /** Le noeud est-il fait ? L'analyse est toujours acquise. */
    public boolean has(String node) {
        return ResearchTree.ANALYSIS.equals(node) || nodes.contains(node);
    }

    public ResearchState withNode(String node) {
        Set<String> n = new HashSet<>(nodes);
        n.add(node);
        return new ResearchState(n, discovered, mutations);
    }

    public ResearchState withDiscovered(ResourceLocation resource) {
        Set<ResourceLocation> d = new HashSet<>(discovered);
        d.add(resource);
        return new ResearchState(nodes, d, mutations);
    }

    /** Note une mutation reussie (l'identifiant de sa recette, R57). */
    public ResearchState withMutation(ResourceLocation recipe) {
        Set<ResourceLocation> m = new HashSet<>(mutations);
        m.add(recipe);
        return new ResearchState(nodes, discovered, m);
    }

    /** L'union de deux etats : plusieurs ordinateurs sur un reseau mettent leurs disques en commun. */
    public ResearchState union(ResearchState other) {
        Set<String> n = new HashSet<>(nodes);
        n.addAll(other.nodes);
        Set<ResourceLocation> d = new HashSet<>(discovered);
        d.addAll(other.discovered);
        Set<ResourceLocation> m = new HashSet<>(mutations);
        m.addAll(other.mutations);
        return new ResearchState(n, d, m);
    }
}
