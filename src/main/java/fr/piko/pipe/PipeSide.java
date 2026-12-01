package fr.piko.pipe;

import net.minecraft.util.StringRepresentable;

/** Ce que montre le modele d'un cote : rien, un bras, ou un bras avec la bride d'extraction. */
public enum PipeSide implements StringRepresentable {
    NONE("none"), CONNECTED("connected"), EXTRACT("extract");

    private final String name;

    PipeSide(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
