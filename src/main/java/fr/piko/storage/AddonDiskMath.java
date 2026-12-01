package fr.piko.storage;

/** Les comptes d'un disque d'addon : ce qui entre et ce qui sort, sans jamais deborder. */
public final class AddonDiskMath {
    private AddonDiskMath() {}

    /** Ce qui entre d'une demande de {@code amount} dans un disque qui tient {@code used} sur {@code capacity}. */
    public static long accepted(long used, long capacity, long amount) {
        if (amount <= 0 || capacity <= 0 || used >= capacity) {
            return 0;
        }
        return Math.min(amount, capacity - Math.max(0, used));
    }

    /** Ce qui sort d'une demande de {@code amount} quand le disque en tient {@code stored}. */
    public static long taken(long stored, long amount) {
        return amount <= 0 || stored <= 0 ? 0 : Math.min(stored, amount);
    }
}
