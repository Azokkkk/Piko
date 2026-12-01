package fr.piko.storage;

/**
 * Le calcul du chargeur sans fil, sans le monde : comment partager un budget de FE entre plusieurs joueurs, et ce que coute au reseau ce
 * qu'il donne, perte comprise. Rien n'est donne qui ne soit paye : {@code cost(givable(a, p), p) <= a}.
 */
public final class ChargeShare {
    private ChargeShare() {}

    /**
     * Partage {@code budget} entre des demandes, a parts egales : une petite demande est servie en entier et ce qu'elle laisse va aux autres.
     * Chaque part est au plus sa demande, et leur somme au plus le budget (le budget entier si les demandes le depassent).
     */
    public static long[] split(long budget, long[] demands) {
        long[] shares = new long[demands.length];
        long left = Math.max(0, budget);
        int open = 0;
        for (long demand : demands) {
            if (demand > 0) {
                open++;
            }
        }
        while (left > 0 && open > 0) {
            long each = left / open;
            if (each == 0) {
                // moins de FE que de demandeurs : 1 FE a chacun, dans l'ordre
                for (int i = 0; i < demands.length && left > 0; i++) {
                    if (shares[i] < demands[i]) {
                        shares[i]++;
                        left--;
                    }
                }
                break;
            }
            open = 0;
            for (int i = 0; i < demands.length; i++) {
                long want = demands[i] - shares[i];
                if (want <= 0) {
                    continue;
                }
                long give = Math.min(each, want);
                shares[i] += give;
                left -= give;
                if (shares[i] < demands[i]) {
                    open++;
                }
            }
        }
        return shares;
    }

    /** Le plus que l'on peut donner avec {@code available} FE quand le reseau paie {@code lossPercent} % de plus. */
    public static long givable(long available, int lossPercent) {
        return Math.max(0, available) * 100 / (100 + Math.max(0, lossPercent));
    }

    /** Ce que paie le reseau pour donner {@code given} FE : la perte est arrondie au FE superieur. */
    public static long cost(long given, int lossPercent) {
        long loss = Math.max(0, lossPercent);
        return given + (given * loss + 99) / 100;
    }
}
