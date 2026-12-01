package fr.pikofarm.reactor;

/**
 * L'instabilite d'un Reacteur Stellaire au Pikoium, en calcul pur. La stabilite va d'un point par seconde vers sa cible : elle
 * baisse avec la taille du reacteur et sa puissance, et monte avec les stabilisateurs (+4) et les stabilisateurs refroidis alimentes
 * (+8). Sans stabilisateur, a pleine puissance : un 3 x 3 x 3 vise 85, un 5 x 5 x 5 55, un 7 x 7 x 7 25 (averti) et un 9 x 9 x 9 0 (arret
 * d'urgence en une minute et demie) ; le 9 x 9 x 9 tient a mi-puissance (47,5) ou avec cinq refroidis (35).
 */
public final class ReactorStability {
    public static final double MAX = 100;
    /** Ce que retire chaque bloc de chambre de plus (cote - 2), a pleine puissance. */
    public static final double PER_SIZE = 15;
    public static final double PER_STABILIZER = 4;
    public static final double PER_COOLED = 8;
    /** Sous 30, un avertissement ; sous 10, l'arret d'urgence, apres lequel la stabilite repart de 50. */
    public static final double WARNING = 30;
    public static final double EMERGENCY = 10;
    public static final double AFTER_STOP = 50;
    /** La stabilite bouge une fois par seconde. */
    public static final int STEP_TICKS = 20;

    private ReactorStability() {}

    /** La cible : 100 - (cote - 2) x 15 x puissance / 100 + 4 x stabilisateurs + 8 x refroidis alimentes, bornee entre 0 et 100. */
    public static double target(int side, int power, int stabilizers, int cooled) {
        double target = MAX - (side - 2) * PER_SIZE * power / 100.0 + PER_STABILIZER * stabilizers + PER_COOLED * cooled;
        return Math.max(0, Math.min(MAX, target));
    }

    /** La stabilite une seconde plus tard : un point vers la cible, sans la depasser. */
    public static double step(double stability, double target) {
        if (Math.abs(target - stability) <= 1) {
            return target;
        }
        return stability + Math.signum(target - stability);
    }
}
