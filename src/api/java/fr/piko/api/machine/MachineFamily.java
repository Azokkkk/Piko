package fr.piko.api.machine;

/**
 * Une famille de machines : ses trois couleurs (RGB sur 24 bits, sans alpha). L'accent colore les bandes de palier, les cadres et
 * les jauges ; le ton clair sert aux reflets, le ton sombre aux ombres. Une machine d'addon reprend une famille de Piko ou en
 * enregistre une dans {@code piko:machine_family}.
 */
public record MachineFamily(int accent, int light, int dark) {
    public MachineFamily {
        check("accent", accent);
        check("light", light);
        check("dark", dark);
    }

    private static void check(String name, int rgb) {
        if (rgb < 0 || rgb > 0xFFFFFF) {
            throw new IllegalArgumentException("Couleur " + name + " hors de 0..0xFFFFFF : 0x" + Integer.toHexString(rgb));
        }
    }
}
