package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

/** La ligne des taches du terminal de fabrication, seule : ce que le serveur envoie, ce que la ligne montre, le reste et la barre. */
class JobStripTest {
    /** Une tache : un nom pour la reconnaitre, et si elle est au joueur. */
    private record Job(String name, boolean mine) {}

    private static final Job A = new Job("a", true);
    private static final Job B = new Job("b", false);
    private static final Job C = new Job("c", true);
    private static final Job D = new Job("d", false);
    private static final Job E = new Job("e", false);

    @Test
    void mineShowsOnlyThePlayersJobsInTheirOrder() {
        JobStrip.Shown<Job> shown = JobStrip.shown(List.of(A, B, C, D), JobStrip.Mode.MINE, Job::mine, 8);
        assertEquals(List.of(A, C), shown.cells());
        assertEquals(0, shown.hidden());
    }

    @Test
    void networkShowsEveryJob() {
        JobStrip.Shown<Job> shown = JobStrip.shown(List.of(A, B, C, D), JobStrip.Mode.NETWORK, Job::mine, 8);
        assertEquals(List.of(A, B, C, D), shown.cells());
        assertEquals(0, shown.hidden());
    }

    @Test
    void aFullRowKeepsEveryCell() {
        JobStrip.Shown<Job> shown = JobStrip.shown(List.of(A, B, C), JobStrip.Mode.NETWORK, Job::mine, 3);
        assertEquals(List.of(A, B, C), shown.cells());
        assertEquals(0, shown.hidden());
    }

    @Test
    void tooManyJobsGiveTheLastCellToPlusN() {
        // 5 taches, 3 cases : les 2 premieres, puis « +3 »
        JobStrip.Shown<Job> shown = JobStrip.shown(List.of(A, B, C, D, E), JobStrip.Mode.NETWORK, Job::mine, 3);
        assertEquals(List.of(A, B), shown.cells());
        assertEquals(3, shown.hidden());
    }

    @Test
    void noCellShowsNothing() {
        JobStrip.Shown<Job> shown = JobStrip.shown(List.of(A, B), JobStrip.Mode.NETWORK, Job::mine, 0);
        assertEquals(List.of(), shown.cells());
        assertEquals(2, shown.hidden());
        assertEquals(List.of(), JobStrip.shown(List.<Job>of(), JobStrip.Mode.MINE, Job::mine, 8).cells());
    }

    @Test
    void aListThatFitsIsSentAsIs() {
        List<Job> jobs = List.of(A, B, C);
        assertSame(jobs, JobStrip.bounded(jobs, Job::mine, 3));
    }

    @Test
    void aBoundedListKeepsThePlayersJobsFirstButNotTheirOrder() {
        // 2 places : les deux taches du joueur passent avant celles du reseau, l'ordre de lancement reste
        assertEquals(List.of(A, C), JobStrip.bounded(List.of(B, A, D, C), Job::mine, 2));
        // 3 places : les siennes, puis la plus ancienne des autres
        assertEquals(List.of(B, A, C), JobStrip.bounded(List.of(B, A, D, C), Job::mine, 3));
        assertEquals(List.of(), JobStrip.bounded(List.of(A, B), Job::mine, 0));
    }

    @Test
    void theModeTogglesBetweenTwoChoices() {
        assertEquals(JobStrip.Mode.NETWORK, JobStrip.Mode.MINE.next());
        assertEquals(JobStrip.Mode.MINE, JobStrip.Mode.NETWORK.next());
    }

    @Test
    void remainingStaysBetweenZeroAndTheAmount() {
        assertEquals(128, JobStrip.remaining(128, 0));
        assertEquals(86, JobStrip.remaining(128, 42));
        assertEquals(0, JobStrip.remaining(128, 128));
        // une sortie secondaire ou un surplus ne fait pas un reste negatif
        assertEquals(0, JobStrip.remaining(128, 500));
        assertEquals(128, JobStrip.remaining(128, -3));
        assertEquals(0, JobStrip.remaining(-5, 0));
    }

    @Test
    void progressFillsTheBarWithoutOverflow() {
        assertEquals(0, JobStrip.progress(0, 4, 16));
        assertEquals(8, JobStrip.progress(2, 4, 16));
        assertEquals(16, JobStrip.progress(4, 4, 16));
        assertEquals(16, JobStrip.progress(9, 4, 16));
        assertEquals(0, JobStrip.progress(3, 0, 16));
        assertEquals(5, JobStrip.progress(1, 3, 16));
        // un total sature ne deborde pas
        assertEquals(8, JobStrip.progress(Long.MAX_VALUE / 2, Long.MAX_VALUE, 16));
        assertEquals(16, JobStrip.progress(Long.MAX_VALUE, Long.MAX_VALUE, 16));
    }
}
