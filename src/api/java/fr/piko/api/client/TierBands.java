package fr.piko.api.client;

import fr.piko.api.machine.MachineTier;
import java.util.Optional;

/**
 * Les couleurs des bandes de palier, les memes que celles des modeles (le metal du palier : acier stellaire, nebulite, astralium)
 * : un joint sombre tous les quatre pixels, un reflet clair, puis le ton principal.
 */
public final class TierBands {
    /** Trois couleurs RGB sur 24 bits. */
    public record Colors(int joint, int light, int main) {}

    private TierBands() {}

    /** Les couleurs de la bande de ce palier ; vide au palier de base, qui n'a pas de bande. */
    public static Optional<Colors> colors(MachineTier tier) {
        return switch (tier) {
            case BASE -> Optional.empty();
            case ADVANCED -> Optional.of(new Colors(0x4A4270, 0xE8E0FF, 0xB0A4E8));
            case ELITE -> Optional.of(new Colors(0x6A1F8F, 0xFFD8FF, 0xE86FFF));
            case ULTIMATE -> Optional.of(new Colors(0x7A96B0, 0xFFFFFF, 0xE8F8FF));
        };
    }
}
