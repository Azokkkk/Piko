package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CraftRateLimiterTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    @AfterEach
    void forgetPlayers() {
        CraftRateLimiter.forget(alice);
        CraftRateLimiter.forget(bob);
    }

    // la premiere demande est toujours acceptee, meme au tick 0 d'un monde neuf
    @Test
    void theFirstRequestIsAlwaysAccepted() {
        assertTrue(CraftRateLimiter.tryPlan(alice, 0));
        assertTrue(CraftRateLimiter.tryLaunch(bob, 3));
    }

    @Test
    void aSecondRequestInTheSameTickIsRefused() {
        assertTrue(CraftRateLimiter.tryLaunch(alice, 100));
        assertFalse(CraftRateLimiter.tryLaunch(alice, 100));
        assertTrue(CraftRateLimiter.tryPlan(alice, 200));
        assertFalse(CraftRateLimiter.tryPlan(alice, 200));
    }

    @Test
    void theWaitIsTenTicks() {
        assertTrue(CraftRateLimiter.tryLaunch(alice, 100));
        assertFalse(CraftRateLimiter.tryLaunch(alice, 109));
        assertTrue(CraftRateLimiter.tryLaunch(alice, 110));
    }

    // un refus ne repousse pas l'attente : seule une demande acceptee compte
    @Test
    void aRefusedRequestDoesNotRestartTheWait() {
        assertTrue(CraftRateLimiter.tryPlan(alice, 100));
        assertFalse(CraftRateLimiter.tryPlan(alice, 105));
        assertTrue(CraftRateLimiter.tryPlan(alice, 110));
    }

    // calculer puis lancer dans le meme tick doit passer : deux budgets
    @Test
    void plansAndLaunchesHaveSeparateBudgets() {
        assertTrue(CraftRateLimiter.tryPlan(alice, 50));
        assertTrue(CraftRateLimiter.tryLaunch(alice, 50));
        assertFalse(CraftRateLimiter.tryPlan(alice, 50));
        assertFalse(CraftRateLimiter.tryLaunch(alice, 50));
    }

    @Test
    void playersDoNotShareABudget() {
        assertTrue(CraftRateLimiter.tryLaunch(alice, 50));
        assertTrue(CraftRateLimiter.tryLaunch(bob, 50));
        assertFalse(CraftRateLimiter.tryLaunch(alice, 50));
    }

    // la deconnexion efface les deux budgets du joueur, pas ceux des autres
    @Test
    void forgettingAPlayerClearsBothOfItsBudgets() {
        assertTrue(CraftRateLimiter.tryPlan(alice, 50));
        assertTrue(CraftRateLimiter.tryLaunch(alice, 50));
        assertTrue(CraftRateLimiter.tryLaunch(bob, 50));
        CraftRateLimiter.forget(alice);
        assertTrue(CraftRateLimiter.tryPlan(alice, 50));
        assertTrue(CraftRateLimiter.tryLaunch(alice, 50));
        assertFalse(CraftRateLimiter.tryLaunch(bob, 50));
    }

    // un autre monde (solo : on en quitte un, on en ouvre un autre) repart d'un temps plus petit : personne n'attend 10 000 ticks
    @Test
    void aClockGoingBackDoesNotLockAPlayerOut() {
        assertTrue(CraftRateLimiter.tryPlan(alice, 10_000));
        assertTrue(CraftRateLimiter.tryPlan(alice, 5));
        assertFalse(CraftRateLimiter.tryPlan(alice, 5));
    }
}
