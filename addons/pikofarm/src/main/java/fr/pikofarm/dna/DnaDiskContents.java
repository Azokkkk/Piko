package fr.pikofarm.dna;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** Le contenu d'un disque ADN : une entree par matiere, dans l'ordre ou elles sont arrivees. */
public record DnaDiskContents(List<Dna> entries) {
    public static final DnaDiskContents EMPTY = new DnaDiskContents(List.of());
    public static final Codec<DnaDiskContents> CODEC = Dna.CODEC.listOf().xmap(DnaDiskContents::new, DnaDiskContents::entries);
    public static final StreamCodec<ByteBuf, DnaDiskContents> STREAM_CODEC = Dna.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(DnaDiskContents::new, DnaDiskContents::entries);

    public DnaDiskContents {
        // deux entrees de la meme matiere (sauvegarde trafiquee) : on garde la meilleure, a la place de la premiere
        Map<ResourceLocation, Dna> best = new LinkedHashMap<>();
        for (Dna dna : entries) {
            if (dna != null) {
                best.merge(dna.resource(), dna, Dna::better);
            }
        }
        entries = List.copyOf(best.values());
    }

    public Optional<Dna> find(ResourceLocation resource) {
        return entries.stream().filter(dna -> dna.resource().equals(resource)).findFirst();
    }

    /** Le contenu avec {@code dna} a la place de l'entree de sa matiere, ou en plus a la fin. */
    public DnaDiskContents with(Dna dna) {
        List<Dna> out = new ArrayList<>(entries);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).resource().equals(dna.resource())) {
                out.set(i, dna);
                return new DnaDiskContents(out);
            }
        }
        out.add(dna);
        return new DnaDiskContents(out);
    }

    public DnaDiskContents without(Dna dna) {
        List<Dna> out = new ArrayList<>(entries);
        out.remove(dna);
        return new DnaDiskContents(out);
    }

    public int size() {
        return entries.size();
    }
}
