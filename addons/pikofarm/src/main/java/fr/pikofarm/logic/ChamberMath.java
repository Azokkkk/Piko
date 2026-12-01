package fr.pikofarm.logic;

import fr.piko.api.machine.MachineTier;
import java.util.List;

/**
 * Les nombres de la chambre de fusion : la puissance et la reserve par palier, le risque de rater une mutation et la
 * qualite de l'ADN produit.
 */
public final class ChamberMath {
    /** La puissance la plus haute d'une chambre de cuivre, en FE/t (cahier des charges, 8.4). */
    public static final int BASE_POWER = 2_000;
    public static final int BASE_CAPACITY = 200_000;
    /** Chaque module de stabilite retire 40 % des rates. */
    public static final double STABILITY_FACTOR = 0.6;

    private ChamberMath() {}

    /** La puissance que la chambre peut tirer : 2 000 FE/t, doublee a chaque palier (2 000, 4 000, 8 000, 16 000). */
    public static int maxPower(MachineTier tier) {
        return BASE_POWER << tier.ordinal();
    }

    /** La reserve d'energie : 200 000 FE, doublee a chaque palier. */
    public static int capacity(MachineTier tier) {
        return BASE_CAPACITY << tier.ordinal();
    }

    /** Le risque de rater une mutation de chance {@code chance} (ramenee entre 0 et 1) : (1 - chance) x 0,6 par module de stabilite. */
    public static double mutationFailure(double chance, int stabilityModules) {
        double c = Math.clamp(chance, 0.0, 1.0);
        return (1 - c) * Math.pow(STABILITY_FACTOR, Math.max(0, stabilityModules));
    }

    /** La qualite de l'ADN d'une fusion ou d'une mutation : la plus basse des fioles modeles (0 sans fiole). */
    public static int resultQuality(List<Integer> qualities) {
        return qualities.stream().mapToInt(Integer::intValue).min().orElse(0);
    }
}
