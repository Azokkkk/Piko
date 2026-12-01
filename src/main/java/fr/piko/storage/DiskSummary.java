package fr.piko.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.fluids.FluidStack;

/** Totaux d'un disque, portes par l'objet pour l'infobulle et la jauge : le contenu, lui, reste dans les donnees du monde. */
public record DiskSummary(long total, int types) {
    public static final DiskSummary EMPTY = new DiskSummary(0, 0);
    public static final Codec<DiskSummary> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("total").forGetter(DiskSummary::total),
            Codec.INT.fieldOf("types").forGetter(DiskSummary::types)
    ).apply(instance, DiskSummary::new));
    public static final StreamCodec<ByteBuf, DiskSummary> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, DiskSummary::total,
            ByteBufCodecs.VAR_INT, DiskSummary::types,
            DiskSummary::new);

    /** Totaux d'un disque de liquides, et les premiers liquides pour l'infobulle. */
    public record Fluids(long total, int types, List<FluidStack> preview) {
        public static final int PREVIEW = 6;
        public static final Fluids EMPTY = new Fluids(0, 0, List.of());
        public static final Codec<Fluids> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("total").forGetter(Fluids::total),
                Codec.INT.fieldOf("types").forGetter(Fluids::types),
                FluidStack.CODEC.listOf().fieldOf("preview").forGetter(Fluids::preview)
        ).apply(instance, Fluids::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fluids> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Fluids::total,
                ByteBufCodecs.VAR_INT, Fluids::types,
                FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), Fluids::preview,
                Fluids::new);

        public Fluids {
            preview = preview.stream().map(FluidStack::copy).toList();
        }

        public static Fluids of(FluidDiskContents contents) {
            return new Fluids(contents.total(), contents.fluids().size(), contents.fluids().stream().limit(PREVIEW).toList());
        }

        // FluidStack n'a pas d'egalite par valeur : sans cela, l'objet paraitrait change a chaque comparaison
        @Override
        public boolean equals(Object other) {
            return other instanceof Fluids that && total == that.total && types == that.types
                    && new FluidDiskContents(preview).equals(new FluidDiskContents(that.preview));
        }

        @Override
        public int hashCode() {
            return 31 * Long.hashCode(total) + types;
        }
    }
}
