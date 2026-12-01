package fr.piko.api.client;

/** Les calculs des animations d'ecran, sans dessin : pulsation, adoucissement, melange de couleurs, remplissage au bord doux. */
public final class PikoAnimations {
    private PikoAnimations() {}

    /**
     * Une pulsation de 0 a 1 puis 0, d'une periode de {@code periodTicks} ticks : 0 au debut de la periode, 1 a sa moitie. Elle suit le temps
     * du monde ({@code level.getGameTime()}) et le {@code partialTick} de l'image, si bien qu'elle reste fluide et la meme pour tous les ecrans.
     */
    public static float pulse(long gameTime, float partialTick, int periodTicks) {
        int period = Math.max(1, periodTicks);
        double phase = (Math.floorMod(gameTime, period) + partialTick) / period;
        return (float) ((1 - Math.cos(2 * Math.PI * phase)) / 2);
    }

    /** L'adoucissement « smoothstep » : lent au depart et a l'arrivee ; {@code t} ramene dans [0, 1]. */
    public static float ease(float t) {
        float x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }

    /** Le melange de deux couleurs ARGB, canal par canal (alpha compris) : {@code a} a 0, {@code b} a 1. */
    public static int lerpColor(int argbA, int argbB, float t) {
        float x = Math.max(0, Math.min(1, t));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int from = (argbA >>> shift) & 255;
            int to = (argbB >>> shift) & 255;
            result |= Math.round(from + (to - from) * x) << shift;
        }
        return result;
    }

    /** Une part remplie : {@code whole} pixels pleins, puis un pixel de bord rempli a {@code edge} (de 0 a 1 exclu). */
    public record Fill(int whole, float edge) {}

    /** La part {@code fraction} (ramenee dans [0, 1]) d'une longueur de {@code length} pixels. */
    public static Fill fill(float fraction, int length) {
        float f = Math.max(0, Math.min(1, fraction)) * length;
        int whole = (int) Math.floor(f);
        return whole >= length ? new Fill(length, 0) : new Fill(whole, f - whole);
    }
}
