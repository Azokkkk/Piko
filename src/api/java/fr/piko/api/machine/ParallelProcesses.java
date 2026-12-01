package fr.piko.api.machine;

import fr.piko.api.energy.EnergyBuffer;
import javax.annotation.Nullable;

/**
 * La boucle d'une machine a traitements paralleles, comme les usines de Mekanism : chaque traitement a sa progression et son
 * operation, et tous puisent dans la meme reserve, dans l'ordre (le premier servi d'abord). C'est la boucle des machines de traitement
 * de Piko ; un addon s'en sert pour la sienne en donnant un {@link Handler}.
 *
 * @param <O> l'operation d'un traitement (ce qu'il fabrique, en combien de temps, avec quoi)
 */
public final class ParallelProcesses<O> {
    /** Ce que la machine dit a la boucle, traitement par traitement. */
    public interface Handler<O> {
        /** L'operation que le traitement {@code index} peut faire avec ses entrees, ou null. Appele seulement quand elles ont change. */
        @Nullable
        O find(int index);

        /** Vrai si passer de {@code previous} a {@code current} garde la progression (le meme travail continue). */
        boolean keepsProgress(O previous, O current);

        /** Vrai si l'operation peut avancer (sa sortie a de la place, par exemple). */
        boolean canRun(int index, O operation);

        /** La duree de l'operation, en ticks (operation null : la duree de base). */
        int ticks(int index, @Nullable O operation);

        /** Le cout en FE d'un tick de l'operation (operation null : le cout de base). */
        int cost(int index, @Nullable O operation);

        /** L'operation est finie : consommer les entrees et poser la sortie. */
        void complete(int index, O operation);

        /** Le traitement a depense de l'energie ce tick (pour allumer la machine, par exemple). */
        default void worked(int index) {}
    }

    private final ProcessingLogic[] logic;
    private final Object[] operations;
    private final boolean[] changed;
    /** La progression vient d'une sauvegarde : la premiere operation trouvee la reprend au lieu de repartir de zero. */
    private final boolean[] restored;
    private final int[] ticksRequired;

    /** {@code max} traitements au plus, chacun a {@code baseTicks} ticks tant qu'il n'a pas d'operation. */
    public ParallelProcesses(int max, int baseTicks) {
        logic = new ProcessingLogic[max];
        operations = new Object[max];
        changed = new boolean[max];
        restored = new boolean[max];
        ticksRequired = new int[max];
        for (int i = 0; i < max; i++) {
            logic[i] = new ProcessingLogic();
            changed[i] = true;
            ticksRequired[i] = baseTicks;
        }
    }

    /** Le nombre de traitements que la boucle peut tenir. */
    public int max() {
        return logic.length;
    }

    /** Les entrees du traitement {@code index} ont change : son operation sera recherchee au prochain tick. */
    public void markChanged(int index) {
        changed[index] = true;
    }

    /** Les entrees de tous les traitements ont change. */
    public void markAllChanged() {
        java.util.Arrays.fill(changed, true);
    }

    public int progress(int index) {
        return logic[index].getProgress();
    }

    /**
     * Pose la progression d'un traitement, relue d'une sauvegarde : l'operation n'est pas sauvegardee, et la premiere que trouve
     * {@link Handler#find} reprend cette progression (si elle n'est pas nulle).
     */
    public void setProgress(int index, int value) {
        logic[index].setProgress(value);
        restored[index] = true;
    }

    /** La duree de l'operation en cours du traitement {@code index}, telle que le dernier tick l'a calculee. */
    public int ticksRequired(int index) {
        return ticksRequired[index];
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public O operation(int index) {
        return (O) operations[index];
    }

    /**
     * Fait avancer les {@code active} premiers traitements d'un tick, en prenant leur energie dans {@code energy}. Renvoie vrai si une
     * progression a change (le bloc-entite doit etre sauvegarde).
     */
    public boolean tick(int active, EnergyBuffer energy, Handler<O> handler) {
        boolean progressed = false;
        for (int index = 0; index < active; index++) {
            if (changed[index]) {
                O previous = operation(index);
                O current = handler.find(index);
                operations[index] = current;
                changed[index] = false;
                boolean resumed = previous == null && current != null && restored[index];
                restored[index] = false;
                if (!resumed && (previous == null || current == null || !handler.keepsProgress(previous, current))) {
                    logic[index].setProgress(0); // une autre operation repart de zero
                }
            }
            O operation = operation(index);
            boolean canRun = operation != null && handler.canRun(index, operation);
            ticksRequired[index] = handler.ticks(index, operation);
            int before = logic[index].getProgress();
            ProcessingLogic.TickResult result = logic[index].tick(energy.getEnergyStored(), handler.cost(index, operation),
                    ticksRequired[index], canRun);
            if (result.energyUsed() > 0) {
                energy.forceExtract(result.energyUsed());
                handler.worked(index);
            }
            if (result.completed()) {
                handler.complete(index, operation);
            }
            progressed |= logic[index].getProgress() != before;
        }
        return progressed;
    }
}
