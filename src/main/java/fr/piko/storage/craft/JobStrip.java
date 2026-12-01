package fr.piko.storage.craft;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * La ligne des taches en cours du terminal de fabrication : la decision seule, sans ecran ni reseau (le test JUnit la tient). Le serveur
 * borne ce qu'il envoie ({@link #bounded}), le client choisit ce que la ligne montre ({@link #shown}) selon le reglage du joueur
 * ({@link Mode}). Les taches arrivent deja rangees du plus ancien lancement au plus recent ; rien ici ne change cet ordre.
 */
public final class JobStrip {
    /** Ce que la ligne montre : les taches que le joueur a lancees (sans celles des automatismes), ou toutes celles du reseau. */
    public enum Mode {
        MINE, NETWORK;

        /** L'autre choix : il n'y en a que deux, l'avant et l'arriere se confondent. */
        public Mode next() {
            return this == MINE ? NETWORK : MINE;
        }
    }

    /**
     * Ce que la ligne dessine : les cases, dans l'ordre, et combien de taches n'y tiennent pas. Une case de plus, la derniere, le dit
     * (« +n ») quand {@code hidden} est positif.
     */
    public record Shown<T>(List<T> cells, int hidden) {}

    private JobStrip() {}

    /**
     * Au plus {@code max} taches, dans leur ordre. S'il y en a trop, celles du joueur passent d'abord ({@code mine}), puis les autres
     * jusqu'a {@code max} : un grand reseau ne cache jamais au joueur ses propres taches. Une liste qui tient est rendue telle quelle.
     */
    public static <T> List<T> bounded(List<T> jobs, Predicate<T> mine, int max) {
        if (jobs.size() <= max) {
            return jobs;
        }
        if (max <= 0) {
            return List.of();
        }
        boolean[] kept = new boolean[jobs.size()];
        int count = 0;
        for (int i = 0; i < jobs.size() && count < max; i++) {
            if (mine.test(jobs.get(i))) {
                kept[i] = true;
                count++;
            }
        }
        for (int i = 0; i < jobs.size() && count < max; i++) {
            if (!kept[i]) {
                kept[i] = true;
                count++;
            }
        }
        List<T> out = new ArrayList<>(max);
        for (int i = 0; i < jobs.size(); i++) {
            if (kept[i]) {
                out.add(jobs.get(i));
            }
        }
        return out;
    }

    /**
     * Les cases de la ligne, qui en a {@code cells} : les taches du mode, dans leur ordre. Si elles ne tiennent pas, la derniere case
     * devient « +n » : la ligne montre les {@code cells - 1} premieres et compte les autres. Aucune case, rien ne se montre.
     */
    public static <T> Shown<T> shown(List<T> jobs, Mode mode, Predicate<T> mine, int cells) {
        List<T> wanted = mode == Mode.NETWORK ? jobs : jobs.stream().filter(mine).toList();
        if (cells <= 0) {
            return new Shown<>(List.of(), wanted.size());
        }
        if (wanted.size() <= cells) {
            return new Shown<>(List.copyOf(wanted), 0);
        }
        return new Shown<>(List.copyOf(wanted.subList(0, cells - 1)), wanted.size() - (cells - 1));
    }

    /**
     * Ce qu'il reste a fabriquer d'une tache de {@code amount} exemplaires, quand sa memoire en a deja {@code inMemory} : la cible ne se
     * prend jamais au stock (CraftPlanner), tout ce qui en est en memoire vient donc de la tache. Entre 0 et {@code amount}.
     */
    public static long remaining(long amount, long inMemory) {
        long wanted = Math.max(0, amount);
        return wanted - Math.max(0, Math.min(inMemory, wanted));
    }

    /** La part faite d'une tache, de 0 a {@code width} pixels : ses operations lancees sur leur total (0 sans total). */
    public static int progress(long done, long total, int width) {
        if (total <= 0 || width <= 0) {
            return 0;
        }
        long clamped = Math.max(0, Math.min(done, total));
        // en double : un total sature (Long.MAX_VALUE) fois la largeur deborderait en long
        return (int) Math.min(width, Math.floor((double) clamped / total * width));
    }
}
