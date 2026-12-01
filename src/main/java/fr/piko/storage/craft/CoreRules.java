package fr.piko.storage.craft;

/**
 * Les formules du coeur de fabrication : sa batterie, son parallelisme et ce qu'il depense. Pur (ni monde ni bloc) : le coeur les
 * applique, les tests les verifient seuls.
 * <ul>
 * <li>P = 1 + coprocesseurs operations au plus a chaque passage ;</li>
 * <li>10 FE/t tant qu'une tache tourne, plus 2 FE/t par coprocesseur, et 20 FE par operation lancee.</li>
 * </ul>
 */
public final class CoreRules {
    /** Contenance de la batterie. */
    public static final int ENERGY_CAPACITY = 100_000;
    /** FE par tick que la batterie accepte de l'exterieur. */
    public static final int MAX_INPUT = 1_000;
    /** FE par tick tant qu'une tache tourne. */
    public static final int BASE_DRAIN = 10;
    /** FE par tick de plus pour chaque coprocesseur. */
    public static final int DRAIN_PER_COPROCESSOR = 2;
    /** FE par operation lancee. */
    public static final int ENERGY_PER_OPERATION = 20;
    /** Ticks entre deux passages : la valeur de {@code CpuLogic.DISPATCH_TICKS}, recopiee pour que cette classe reste pure (un test les compare). */
    public static final int PASS_TICKS = 5;

    private CoreRules() {}

    /** Operations qu'un passage peut lancer : 1 + le nombre de coprocesseurs. */
    public static int parallelism(int coprocessors) {
        return 1 + Math.max(0, coprocessors);
    }

    /** FE pris a chaque tick tant qu'une tache tourne. */
    public static int drainPerTick(int coprocessors) {
        return BASE_DRAIN + DRAIN_PER_COPROCESSOR * Math.max(0, coprocessors);
    }

    /** Operations qu'un passage peut lancer avec {@code stored} FE en batterie : le parallelisme, borne par ce que l'energie paie. Jamais negatif. */
    public static int operations(int coprocessors, long stored) {
        return (int) Math.max(0, Math.min(parallelism(coprocessors), stored / ENERGY_PER_OPERATION));
    }

    /** L'energie d'un coeur « alimente » : de quoi tenir un passage de {@value #PASS_TICKS} ticks et lancer une operation. */
    public static long minimumEnergy(int coprocessors) {
        return (long) drainPerTick(coprocessors) * PASS_TICKS + ENERGY_PER_OPERATION;
    }
}
