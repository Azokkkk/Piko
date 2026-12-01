package fr.pikofarm.dna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Une signature d'ADN : la matiere copiee, sa qualite de 0 a 100 %, et deux drapeaux du sequenceur : stabilise (+10 de stabilite a
 * la synthese) et optimise (energie de synthese x 0,8). Les drapeaux sont facultatifs dans le codec : un ADN se relit sans eux,
 * et un ADN sans drapeau s'ecrit comme au lot 1 (les disques gardent les memes cles). Deux ADN qui different par un drapeau sont deux
 * signatures. Le lot 3 ajoute fusionne : l'ADN d'alliage sorti de la chambre de fusion, synthetise a la stabilite pleine de sa
 * definition ; un ADN se relit non fusionne.
 */
public record Dna(ResourceLocation resource, int quality, boolean stabilised, boolean optimised, boolean fused) {
    public static final int MAX_QUALITY = 100;
    // une qualite hors bornes dans une sauvegarde est ramenee dans les bornes : un disque ne doit jamais devenir illisible
    private static final Codec<Integer> QUALITY = Codec.INT.xmap(q -> Mth.clamp(q, 0, MAX_QUALITY), q -> q);
    public static final Codec<Dna> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("resource").forGetter(Dna::resource),
            QUALITY.fieldOf("quality").forGetter(Dna::quality),
            Codec.BOOL.optionalFieldOf("stabilised", false).forGetter(Dna::stabilised),
            Codec.BOOL.optionalFieldOf("optimised", false).forGetter(Dna::optimised),
            Codec.BOOL.optionalFieldOf("fused", false).forGetter(Dna::fused)).apply(i, Dna::new));
    public static final StreamCodec<ByteBuf, Dna> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Dna::resource,
            ByteBufCodecs.VAR_INT.map(q -> Mth.clamp(q, 0, MAX_QUALITY), q -> q), Dna::quality,
            ByteBufCodecs.BOOL, Dna::stabilised,
            ByteBufCodecs.BOOL, Dna::optimised,
            ByteBufCodecs.BOOL, Dna::fused, Dna::new);
    /** L'ordre de la meilleure copie : la qualite, puis stabilise, puis optimise, puis fusionne. */
    private static final Comparator<Dna> RANK = Comparator.comparingInt(Dna::quality).thenComparing(Dna::stabilised)
            .thenComparing(Dna::optimised).thenComparing(Dna::fused);

    public Dna {
        if (resource == null) {
            throw new IllegalArgumentException("ADN sans matiere");
        }
        if (quality < 0 || quality > MAX_QUALITY) {
            throw new IllegalArgumentException("qualite hors de 0 a 100 : " + quality);
        }
    }

    /** Un ADN les drapeaux du sequenceur, non fusionne. */
    public Dna(ResourceLocation resource, int quality, boolean stabilised, boolean optimised) {
        this(resource, quality, stabilised, optimised, false);
    }

    /** Un ADN sans drapeau, comme au lot 1. */
    public Dna(ResourceLocation resource, int quality) {
        this(resource, quality, false, false);
    }

    /** La meilleure des deux copies : la plus haute qualite, puis stabilisee, puis optimisee, puis fusionnee ; a egalite, la premiere. */
    public static Dna better(Dna a, Dna b) {
        return RANK.compare(b, a) > 0 ? b : a;
    }

    public Dna withQuality(int quality) {
        return new Dna(resource, quality, stabilised, optimised, fused);
    }

    public Dna withStabilised() {
        return new Dna(resource, quality, true, optimised, fused);
    }

    public Dna withOptimised() {
        return new Dna(resource, quality, stabilised, true, fused);
    }

    /** La meme signature, sortie de la chambre de fusion. */
    public Dna withFused() {
        return new Dna(resource, quality, stabilised, optimised, true);
    }
}
