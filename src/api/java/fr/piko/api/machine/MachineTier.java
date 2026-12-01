package fr.piko.api.machine;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Palier d'une machine de traitement, comme les usines de Mekanism ({@code FactoryTier}, MIT) : chaque palier ajoute des traitements qui
 * travaillent en meme temps, sur la meme reserve. Le palier est une propriete de l'etat du bloc : la machine reste le meme bloc, son modele
 * montre une bande de couleur, et une machine d'avant les paliers (sans la propriete) se lit au palier de base.
 */
public enum MachineTier implements StringRepresentable {
    BASE("base", 1),
    ADVANCED("advanced", 3),
    ELITE("elite", 5),
    ULTIMATE("ultimate", 7);

    /** Le plus de traitements qu'une machine puisse avoir (ses cases sont reservees des la pose). */
    public static final int MAX_PROCESSES = 7;
    public static final EnumProperty<MachineTier> PROPERTY = EnumProperty.create("tier", MachineTier.class);

    private final String name;
    private final int processes;

    MachineTier(String name, int processes) {
        this.name = name;
        this.processes = processes;
    }

    public int processes() {
        return processes;
    }

    /** La qualite de ce palier, de 1 (base) a 4 (ultime) : le nombre de modules qu'une machine d'un seul bloc accepte. */
    public int quality() {
        return ordinal() + 1;
    }

    /** Le palier qu'un kit donne a une machine de ce palier, ou null au dernier. */
    @Nullable
    public MachineTier next() {
        return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
    }

    /** Reserve et entree d'energie : celles d'un traitement, fois le nombre de traitements. */
    public int scale(int perProcess) {
        return perProcess * processes;
    }

    /** Le nom de ce palier pour un texte (« Elite »), cle {@code tier.piko.machine.<nom>}. */
    public Component displayName() {
        return Component.translatable("tier.piko.machine." + name);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
