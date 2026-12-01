package fr.pikofarm.logic;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Le mode du module redstone : marche avec un signal, arret avec un signal, ou un cycle par impulsion (front montant). Le mode est
 * porte par l'objet du module.
 */
public enum RedstoneMode implements StringRepresentable {
    RUN("run"),
    STOP("stop"),
    PULSE("pulse");

    public static final Codec<RedstoneMode> CODEC = StringRepresentable.fromEnum(RedstoneMode::values);
    public static final StreamCodec<ByteBuf, RedstoneMode> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
            i -> values()[Math.floorMod(i, values().length)], RedstoneMode::ordinal);

    private final String name;

    RedstoneMode(String name) {
        this.name = name;
    }

    /** Vrai si la machine peut travailler : {@code powered}, un signal lui arrive ; {@code pulseArmed}, une impulsion attend son cycle. */
    public boolean allows(boolean powered, boolean pulseArmed) {
        return switch (this) {
            case RUN -> powered;
            case STOP -> !powered;
            case PULSE -> pulseArmed;
        };
    }

    public RedstoneMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
