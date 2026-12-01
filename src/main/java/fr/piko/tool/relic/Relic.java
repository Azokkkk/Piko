package fr.piko.tool.relic;

import fr.piko.Piko;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Les reliques connues : une par boss de la tranche 3 et suivantes. Posee a l'autel d'impregnation sur une epee en abyssium. */
public enum Relic {
    /** L'Etoile mourante : un coup charge fait eclater du feu stellaire autour de la cible. */
    NOVA("nova", 0xFFFFB347),
    /** Le Chronarque : chaque coup garde une part de ses degats, qui eclatent deux secondes plus tard. */
    AFTERSTRIKE("afterstrike", 0xFF8FD8FF),
    /** Le Devoreur d'etoiles : chaque coup rend un peu de vie, et le dixieme ouvre un puits qui attire les monstres proches. */
    HORIZON("horizon", 0xFFB57BFF);

    private final String name;
    private final int color;

    Relic(String name, int color) {
        this.name = name;
        this.color = color;
    }

    /** L'identifiant range dans le composant piko:relic. */
    public ResourceLocation key() {
        return Piko.id(name);
    }

    /** La couleur de son nom dans l'infobulle (ARGB). */
    public int color() {
        return color;
    }

    public static Optional<Relic> byKey(ResourceLocation key) {
        for (Relic relic : values()) {
            if (relic.key().equals(key)) {
                return Optional.of(relic);
            }
        }
        return Optional.empty();
    }
}
