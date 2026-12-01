package fr.piko.storage;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Les reglages des porteurs de motifs (processeur, fournisseur) : identifiants des boutons de leur ecran et bornes de la priorite. La
 * place que leur ecran prend est celle de {@link fr.piko.menu.GuiPanel#HOLDER} et {@link fr.piko.menu.GuiPanel#PROVIDER}.
 */
public final class HolderSettings {
    public static final int PRIORITY_DOWN = 0;
    public static final int PRIORITY_UP = 1;
    public static final int PRIORITY_DOWN_10 = 2;
    public static final int PRIORITY_UP_10 = 3;
    /** Le mode bloquant : seulement pour le fournisseur. */
    public static final int TOGGLE_BLOCKING = 4;
    /** Montrer ou cacher le porteur dans le terminal d'acces aux motifs : le processeur et le fournisseur. */
    public static final int TOGGLE_ACCESS_VISIBLE = 5;
    /** La face par laquelle pousse le fournisseur : toutes, bas, haut, nord, sud, ouest, est, toutes (voir {@code PushSides.next}). */
    public static final int CYCLE_PUSH_SIDE = 6;
    public static final int MIN_PRIORITY = -99;
    public static final int MAX_PRIORITY = 99;
    /** Le grand pas des boutons de priorite (avec Maj). */
    public static final int BIG_STEP = 10;

    private HolderSettings() {}

    /** Ramene la priorite dans [{@value #MIN_PRIORITY}, {@value #MAX_PRIORITY}]. */
    public static int clamp(int priority) {
        return Math.max(MIN_PRIORITY, Math.min(MAX_PRIORITY, priority));
    }

    /** Le pas d'un bouton de priorite : -1, +1, -10 ou +10 ; 0 si {@code id} n'en est pas un. */
    public static int priorityStep(int id) {
        return switch (id) {
            case PRIORITY_DOWN -> -1;
            case PRIORITY_UP -> 1;
            case PRIORITY_DOWN_10 -> -BIG_STEP;
            case PRIORITY_UP_10 -> BIG_STEP;
            default -> 0;
        };
    }

    /**
     * Applique un bouton de priorite : la priorite courante bouge du pas du bouton, bornee. Rend faux, sans rien toucher, si {@code id}
     * n'est pas un bouton de priorite.
     */
    public static boolean pressPriority(int id, IntSupplier current, IntConsumer set) {
        int step = priorityStep(id);
        if (step == 0) {
            return false;
        }
        set.accept(clamp(current.getAsInt() + step));
        return true;
    }
}
