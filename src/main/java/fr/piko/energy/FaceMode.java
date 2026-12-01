package fr.piko.energy;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * Ce qu'une face d'un stockage d'energie fait avec ses voisins, comme la configuration des faces de Mekanism ({@code DataType} : INPUT,
 * OUTPUT, INPUT_OUTPUT, NONE). Une face qui sort pousse l'energie a chaque tick ; une face desactivee n'expose rien (un cable ne s'y raccorde
 * pas).
 */
public enum FaceMode implements StringRepresentable {
    INPUT(true, false, 0xFF3F8CFF),
    OUTPUT(false, true, 0xFFFF9A2E),
    BOTH(true, true, 0xFFB45CFF),
    OFF(false, false, 0xFF6E6A80);

    public static final Codec<FaceMode> CODEC = StringRepresentable.fromEnum(FaceMode::values);

    private final boolean receives;
    private final boolean gives;
    private final int color;

    FaceMode(boolean receives, boolean gives, int color) {
        this.receives = receives;
        this.gives = gives;
        this.color = color;
    }

    public boolean receives() {
        return receives;
    }

    public boolean gives() {
        return gives;
    }

    /** Couleur de la face, a l'ecran et sur le bloc (ARGB). */
    public int color() {
        return color;
    }

    /** Le mode suivant (clic gauche) : entree, sortie, entree et sortie, desactivee, puis de nouveau entree. */
    public FaceMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** Le mode precedent (clic droit). */
    public FaceMode previous() {
        return values()[(ordinal() + values().length - 1) % values().length];
    }

    /** Cle du nom du mode : {@code gui.piko.face.input}... */
    public String translationKey() {
        return "gui.piko.face." + getSerializedName();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
