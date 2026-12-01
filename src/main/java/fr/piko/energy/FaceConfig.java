package fr.piko.energy;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Le mode de chacune des six faces d'un stockage d'energie, rangees par {@link RelativeSide} : le reglage suit le bloc quand on le tourne,
 * et suit l'objet quand on le demonte (composant {@code piko:energy_faces}, comme le {@code side_config} de Mekanism). Immuable.
 */
public final class FaceConfig {
    /** Le reglage d'une batterie d'avant les faces reglables : l'avant sort, les autres faces recoivent. */
    public static final FaceConfig DEFAULT = new FaceConfig(new FaceMode[] {
            FaceMode.OUTPUT, FaceMode.INPUT, FaceMode.INPUT, FaceMode.INPUT, FaceMode.INPUT, FaceMode.INPUT});

    /** Une liste de six modes, dans l'ordre de {@link RelativeSide} ; une liste d'une autre taille redonne le reglage par defaut. */
    public static final Codec<FaceConfig> CODEC = FaceMode.CODEC.listOf().xmap(FaceConfig::of, FaceConfig::modes);
    /** Deux bits par face. */
    public static final StreamCodec<ByteBuf, FaceConfig> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(FaceConfig::unpack, FaceConfig::pack);

    private final FaceMode[] modes;

    private FaceConfig(FaceMode[] modes) {
        this.modes = modes;
    }

    public static FaceConfig of(List<FaceMode> modes) {
        if (modes.size() != RelativeSide.values().length) {
            return DEFAULT;
        }
        return new FaceConfig(modes.toArray(FaceMode[]::new));
    }

    public List<FaceMode> modes() {
        return List.of(modes);
    }

    public FaceMode mode(RelativeSide side) {
        return modes[side.ordinal()];
    }

    /** Le mode de la face du monde {@code side}, pour un bloc dont l'avant regarde {@code facing}. */
    public FaceMode mode(Direction facing, Direction side) {
        return mode(RelativeSide.of(facing, side));
    }

    public FaceConfig with(RelativeSide side, FaceMode mode) {
        FaceMode[] copy = modes.clone();
        copy[side.ordinal()] = mode;
        return new FaceConfig(copy);
    }

    /** Les faces du monde qui donnent de l'energie, pour un bloc dont l'avant regarde {@code facing}. */
    public List<Direction> givingSides(Direction facing) {
        List<Direction> sides = new ArrayList<>(6);
        for (RelativeSide side : RelativeSide.values()) {
            if (mode(side).gives()) {
                sides.add(side.direction(facing));
            }
        }
        return sides;
    }

    /** Deux bits par face, dans l'ordre de {@link RelativeSide} : ce que l'ecran recoit dans une seule valeur. */
    public int pack() {
        int packed = 0;
        for (int i = 0; i < modes.length; i++) {
            packed |= modes[i].ordinal() << (2 * i);
        }
        return packed;
    }

    public static FaceConfig unpack(int packed) {
        FaceMode[] modes = new FaceMode[RelativeSide.values().length];
        for (int i = 0; i < modes.length; i++) {
            modes[i] = FaceMode.values()[(packed >>> (2 * i)) & 3];
        }
        return new FaceConfig(modes);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FaceConfig config && Arrays.equals(modes, config.modes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(modes);
    }

    @Override
    public String toString() {
        return Arrays.toString(modes);
    }
}
