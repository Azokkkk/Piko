package fr.pikofarm.logic;

import fr.piko.api.machine.MachineTier;
import net.minecraft.util.RandomSource;

/** L'analyse au spectrometre (cahier des charges, 5.4 et 8.4) : quantite par rang, qualite tiree, alliages. */
public final class AnalysisMath {
    /** La plage de qualite du spectrometre au palier de base ; {@link #range} donne celle de chaque palier. */
    public static final int QUALITY_MIN = 40;
    public static final int QUALITY_MAX = 65;
    /** Ce qu'ajoute un module de precision. */
    public static final int PRECISION_BONUS = 5;
    /** Un alliage analyse (et non fusionne) ne depasse pas cette qualite, et perd cette stabilite. */
    public static final int ALLOY_QUALITY_CAP = 80;
    public static final int ALLOY_STABILITY_LOSS = 20;
    public static final int ADVANCED_QUALITY = 70;
    public static final int PERFECT_QUALITY = 95;

    private AnalysisMath() {}

    /** La plage de qualite du spectrometre a ce palier (5.4) : 40-65, 50-75, 60-85, 70-90 ; un tableau neuf {min, max}. */
    public static int[] range(MachineTier tier) {
        int min = QUALITY_MIN + 10 * tier.ordinal();
        int max = tier == MachineTier.ULTIMATE ? 90 : QUALITY_MAX + 10 * tier.ordinal();
        return new int[] {min, max};
    }

    /** La qualite d'un ADN analyse au palier de base, sans bonus. */
    public static int roll(RandomSource random, int precisionModules, boolean alloy) {
        return roll(random, MachineTier.BASE, precisionModules, alloy, 0);
    }

    /**
     * La qualite d'un ADN analyse : uniforme dans la plage du palier, plus 5 par module de precision, plus {@code bonus} (+10 pour un
     * rayon de Productive Bees, R42) ; au plus 100, au plus 80 pour un alliage.
     */
    public static int roll(RandomSource random, MachineTier tier, int precisionModules, boolean alloy, int bonus) {
        int[] range = range(tier);
        int quality = range[0] + random.nextInt(range[1] - range[0] + 1) + PRECISION_BONUS * Math.max(0, precisionModules) + Math.max(0, bonus);
        return Math.min(quality, alloy ? ALLOY_QUALITY_CAP : 100);
    }

    /** Le nombre d'objets a analyser : 8 au rang I, 4 au rang II, 1 au rang III ; le rang IV ne s'analyse pas (0). */
    public static int count(int rank) {
        return switch (rank) {
            case 1 -> 8;
            case 2 -> 4;
            case 3 -> 1;
            default -> 0;
        };
    }

    /** La stabilite d'un ADN tire d'une analyse : celle de la definition, moins 20 pour un alliage ; au moins 1. */
    public static int stability(int defined, boolean analysedAlloy) {
        return Math.max(1, analysedAlloy ? defined - ALLOY_STABILITY_LOSS : defined);
    }

    /** La classe d'une qualite : basic (moins de 70), advanced (70 a 94), perfect (95 et plus). */
    public static String qualityClass(int quality) {
        return quality >= PERFECT_QUALITY ? "perfect" : quality >= ADVANCED_QUALITY ? "advanced" : "basic";
    }
}
