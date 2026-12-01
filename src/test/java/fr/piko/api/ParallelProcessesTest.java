package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.energy.EnergyBuffer;
import fr.piko.api.machine.ParallelProcesses;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** La boucle a traitements paralleles : chaque traitement avance seul, sur la meme reserve, dans l'ordre. */
class ParallelProcessesTest {
    /** Un traitement de test : l'operation "x", de duree {@code ticks}, qui coute 10 FE par tick. */
    private static final class TestHandler implements ParallelProcesses.Handler<String> {
        final List<Integer> completed = new ArrayList<>();
        int ticks = 2;
        boolean canRun = true;
        boolean keeps = true;

        @Override
        public String find(int index) {
            return "x";
        }

        @Override
        public boolean keepsProgress(String previous, String current) {
            return keeps;
        }

        @Override
        public boolean canRun(int index, String operation) {
            return canRun;
        }

        @Override
        public int ticks(int index, String operation) {
            return ticks;
        }

        @Override
        public int cost(int index, String operation) {
            return 10;
        }

        @Override
        public void complete(int index, String operation) {
            completed.add(index);
        }
    }

    private static EnergyBuffer energy(int stored) {
        EnergyBuffer buffer = new EnergyBuffer(1000, 1000, 0, () -> {});
        buffer.setStored(stored);
        return buffer;
    }

    @Test
    void twoProcessesCompleteTogether() {
        ParallelProcesses<String> processes = new ParallelProcesses<>(7, 2);
        TestHandler handler = new TestHandler();
        EnergyBuffer energy = energy(100);
        processes.tick(2, energy, handler);
        processes.tick(2, energy, handler);
        assertEquals(List.of(0, 1), handler.completed);
        assertEquals(60, energy.getEnergyStored());
    }

    @Test
    void secondProcessWaitsForEnergy() {
        ParallelProcesses<String> processes = new ParallelProcesses<>(7, 2);
        EnergyBuffer energy = energy(15);
        processes.tick(2, energy, new TestHandler());
        assertEquals(1, processes.progress(0));
        assertEquals(0, processes.progress(1));
        assertEquals(5, energy.getEnergyStored());
    }

    @Test
    void sameWorkKeepsProgress() {
        TestHandler handler = new TestHandler();
        handler.ticks = 5;
        ParallelProcesses<String> processes = new ParallelProcesses<>(7, 5);
        EnergyBuffer energy = energy(100);
        processes.tick(1, energy, handler);
        processes.markChanged(0);
        processes.tick(1, energy, handler);
        assertEquals(2, processes.progress(0), "meme travail : la progression continue");

        handler.keeps = false;
        processes.markChanged(0);
        processes.tick(1, energy, handler);
        assertEquals(1, processes.progress(0), "autre travail : la progression repart de zero");
    }

    @Test
    void cannotRunResetsProgress() {
        TestHandler handler = new TestHandler();
        handler.ticks = 5;
        ParallelProcesses<String> processes = new ParallelProcesses<>(7, 5);
        EnergyBuffer energy = energy(100);
        processes.tick(1, energy, handler);
        handler.canRun = false;
        processes.tick(1, energy, handler);
        assertEquals(0, processes.progress(0));
        assertEquals(90, energy.getEnergyStored());
    }
}
