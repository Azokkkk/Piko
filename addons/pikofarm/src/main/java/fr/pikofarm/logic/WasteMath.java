package fr.pikofarm.logic;

/**
 * Le risque de dechet d'une operation de synthese (cahier des charges 5.4 et 6.5, R35) : {@code (1 - Q)(1 - S/100) x 2}, plafonne a
 * 50 %, puis x0,6 par module de stabilite (au plus 2). Une ressource de stabilite inferieure a 40 rate en matiere instable.
 */
public final class WasteMath {
    public static final double CAP = 0.5;
    /** Ce qui reste du risque par module de stabilite (-40 %). */
    public static final double STABILITY_FACTOR = 0.6;
    public static final int UNSTABLE_BELOW = 40;

    private WasteMath() {}

    /** Le risque, de 0 a 0,5, qu'une operation donne un dechet au lieu de la ressource. */
    public static double risk(int quality, int stability, int stabilityModules) {
        double q = Math.clamp(quality, 0, 100) / 100.0;
        double s = Math.clamp(stability, 0, 100) / 100.0;
        double risk = Math.min(CAP, (1 - q) * (1 - s) * 2);
        return risk * Math.pow(STABILITY_FACTOR, Math.clamp(stabilityModules, 0, ModuleEffects.MAX_STABILITY));
    }

    /** Vrai si un rate de cette stabilite donne de la matiere instable (et non un dechet de matiere). */
    public static boolean unstable(int stability) {
        return stability < UNSTABLE_BELOW;
    }
}
