package fr.pikofarm.logic;

/**
 * Les formules d'un cycle de synthese (cahier des charges, 6.1) : 600 ticks et 40 FE/t pour une ressource de stabilite 100 et un ADN de
 * qualite 100 %. La duree suit 100 / S, l'energie (100 / S)^2 et (2 - Q).
 */
public final class SynthesisMath {
    public static final int BASE_TICKS = 600;
    public static final int BASE_ENERGY = 40;
    /** Un ADN parfait (qualite 95 et plus) donne une ressource de plus tous les 4 cycles. */
    public static final int PERFECT_QUALITY = 95;
    public static final int PERFECT_BONUS_EVERY = 4;
    /** Le module de rendement : une ressource de plus tous les 8 cycles, pour deux fois l'energie. */
    public static final int YIELD_BONUS_EVERY = 8;
    public static final int YIELD_ENERGY_FACTOR = 2;

    /** Un ADN stabilise au sequenceur synthetise avec 10 de stabilite de plus, au plus 100 ; un ADN optimise, a 0,8 fois l'energie. */
    public static final int STABILISED_BONUS = 10;
    public static final double OPTIMISED_ENERGY = 0.8;

    private SynthesisMath() {}

    /** La stabilite de la synthese : celle de la ressource, +10 pour un ADN stabilise, au plus 100. */
    public static int stability(int resource, boolean stabilised) {
        return stabilised ? Math.min(100, resource + STABILISED_BONUS) : resource;
    }

    /** Le facteur d'energie d'un ADN : 0,8 optimise, 1 sinon. */
    public static double energyFactor(boolean optimised) {
        return optimised ? OPTIMISED_ENERGY : 1;
    }

    /** La duree d'un cycle, divisee par le facteur de vitesse des modules ; au moins 1 tick. */
    public static int ticks(int stability, double speed) {
        double ticks = BASE_TICKS * 100.0 / clampStability(stability) / Math.max(speed, 1e-9);
        return (int) Math.max(1, Math.round(ticks));
    }

    /** Les FE par tick d'un cycle, multiplies par le facteur d'energie des modules ; au moins 1. */
    public static int energyPerTick(int stability, int quality, double energyFactor) {
        double ratio = 100.0 / clampStability(stability);
        double q = Math.clamp(quality, 0, 100) / 100.0;
        return (int) Math.max(1, Math.round(BASE_ENERGY * ratio * ratio * (2 - q) * energyFactor));
    }

    /** Tous les combien de cycles un ADN donne une ressource de plus : 4 pour un ADN parfait, 0 (jamais) sinon. */
    public static int bonusEvery(int quality) {
        return quality >= PERFECT_QUALITY ? PERFECT_BONUS_EVERY : 0;
    }

    private static int clampStability(int stability) {
        return Math.clamp(stability, 1, 100);
    }

    /**
     * Les ressources de plus que donnent les cycles {@code cyclesBefore + 1} a {@code cyclesBefore + n}, pour chaque periode non nulle
     * (un ADN parfait, le module de rendement, une variante) : les bonus s'ajoutent.
     */
    public static int bonus(int cyclesBefore, int n, int... everies) {
        int total = 0;
        for (int every : everies) {
            if (every > 0) {
                total += (cyclesBefore + n) / every - cyclesBefore / every;
            }
        }
        return total;
    }
}
