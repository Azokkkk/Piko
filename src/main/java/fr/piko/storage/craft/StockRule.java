package fr.piko.storage.craft;

/**
 * La regle du mainteneur de stock : quand le stock est sous la cible, combien lancer. Du calcul pur, sans monde ni reseau, pour
 * qu'on puisse le tester seul.
 */
public final class StockRule {
    /** Le plus long recul d'une ligne en echec, en ticks : une minute. */
    public static final long MAX_RETRY_DELAY = 1_200;

    private StockRule() {}

    /**
     * Le recul d'une ligne apres {@code failures} echecs couteux de suite (un plan calcule pour rien), en ticks : {@code period} au premier,
     * puis le double a chaque nouvel echec, jusqu'a {@link #MAX_RETRY_DELAY} (jamais moins que {@code period}). Avec 100 : 100, 200, 400,
     * 800, puis 1 200 pour toujours. Zero echec, ou moins, vaut un : le prochain passage.
     */
    public static long retryDelay(int failures, long period) {
        int doublings = Math.max(0, failures - 1);
        // au-dela de 20 doublements, n'importe quelle periode raisonnable depasse le plafond : on ne decale pas plus loin, sans deborder
        long delay = doublings >= 20 ? MAX_RETRY_DELAY : Math.min(period << doublings, MAX_RETRY_DELAY);
        return Math.max(period, delay);
    }

    /**
     * Ce qu'il faut lancer pour remonter {@code stock} vers {@code target} : 0 si la cible est atteinte, sinon le manque, borne par le lot,
     * et ramene dans [1, {@link CraftingService#MAX_AMOUNT}] (un lot a 0 ou negatif lance quand meme une unite, un lot immense est
     * borne comme n'importe quelle demande). Un stock negatif, qui n'existe pas, vaut 0.
     */
    public static long amountToLaunch(long stock, long target, long batch) {
        // un stock negatif vaut 0 : sans cela, la soustraction de plus bas pourrait deborder
        long held = Math.max(0, stock);
        if (held >= target) {
            return 0;
        }
        // 0 <= held < target : le manque est dans (0, Long.MAX_VALUE], il ne deborde pas
        long missing = target - held;
        return Math.max(1, Math.min(Math.min(missing, batch), CraftingService.MAX_AMOUNT));
    }
}
