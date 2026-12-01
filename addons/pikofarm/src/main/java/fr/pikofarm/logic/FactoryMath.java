package fr.pikofarm.logic;

/**
 * Les nombres de l'usine universelle : son debit par consigne, son energie, ses consignes. Classe pure, sans Minecraft.
 * <p>
 * Le debit : un objet par consigne active toutes les {@link #BASE_INTERVAL} ticks (20 secondes), quatre fois plus vite avec la
 * Technologie Piko et des coeurs stellaires, que l'usine exige toujours : un objet toutes les 5 secondes, 12 par minute et par consigne,
 * 192 par minute pour les 16 (spec 6.2 : 200 a 400, -4 %).
 */
public final class FactoryMath {
    public static final int ORDERS = 16;
    public static final int MAX_TARGET = 1_000_000;
    public static final int BASE_ENERGY = 100_000;
    public static final int ENERGY_PER_ORDER = 5_000;
    public static final int CAPACITY = 2_000_000;
    public static final int BASE_INTERVAL = 400;
    public static final int BOOST = 4;
    private static final int TICKS_PER_MINUTE = 1200;

    private FactoryMath() {}

    /** Les ticks d'energie payee pour un objet d'une consigne. */
    public static int intervalTicks(boolean boosted) {
        return boosted ? BASE_INTERVAL / BOOST : BASE_INTERVAL;
    }

    /** Les objets par minute de {@code active} consignes qui produisent sans manquer de rien. */
    public static int itemsPerMinute(int active, boolean boosted) {
        return Math.max(0, active) * (TICKS_PER_MINUTE / intervalTicks(boosted));
    }

    /** L'energie d'un tick : 100 000 FE de base et 5 000 par consigne qui produit ; rien quand aucune ne produit. */
    public static int energyPerTick(int active) {
        return active <= 0 ? 0 : BASE_ENERGY + ENERGY_PER_ORDER * Math.min(active, ORDERS);
    }

    /** La consigne {@code target} changee de {@code delta}, bornee de 0 a 1 000 000. */
    public static int adjust(int target, int delta) {
        return (int) Math.max(0, Math.min(MAX_TARGET, (long) target + delta));
    }

    /** Le pas d'un clic : 1, 64 avec maj, 1 000 avec ctrl (ctrl l'emporte). */
    public static int step(boolean shift, boolean ctrl) {
        return ctrl ? 1000 : shift ? 64 : 1;
    }
}
