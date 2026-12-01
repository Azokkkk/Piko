package fr.piko.client.armor;

/** Le defilement des listes de modules (menu des modules et station) : une ligne par cran de molette, jamais au-dela de la fin. */
public final class ModuleScroll {
    /** Lignes visibles dans chaque liste : ce qui tient sous l'apercu, au-dessus de l'inventaire ou du bas du panneau. */
    public static final int VISIBLE = 6;

    private ModuleScroll() {}

    /** Le decalage ramene entre 0 et le dernier qui montre encore {@code visible} lignes. */
    public static int clamp(int scroll, int count, int visible) {
        return Math.max(0, Math.min(scroll, count - visible));
    }

    /** Le decalage apres un cran de molette ({@code delta} positif : vers le haut). */
    public static int scrolled(int scroll, double delta, int count, int visible) {
        return clamp(scroll + (delta < 0 ? 1 : delta > 0 ? -1 : 0), count, visible);
    }

    /** La fin (exclue) des lignes montrees. */
    public static int end(int scroll, int count, int visible) {
        return Math.min(count, scroll + visible);
    }
}
