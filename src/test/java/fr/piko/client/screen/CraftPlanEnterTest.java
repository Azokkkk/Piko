package fr.piko.client.screen;

import static fr.piko.client.screen.CraftPlanEnter.Action.COMPUTE_THEN_LAUNCH;
import static fr.piko.client.screen.CraftPlanEnter.Action.LAUNCH;
import static fr.piko.client.screen.CraftPlanEnter.Action.REFRESH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** La touche Entree sur l'ecran de plan : lancer quand c'est possible, sinon calculer, et lancer a l'arrivee du plan attendu. */
class CraftPlanEnterTest {
    @Test
    void aPlanThatCanStartIsLaunched() {
        assertEquals(LAUNCH, CraftPlanEnter.of(true, true));
    }

    @Test
    void anUpToDatePlanThatCannotStartIsOnlyRecomputed() {
        // il manque des objets ou aucune unite n'est libre : Entree ne lance rien, elle refait le plan comme « Calculer »
        assertEquals(REFRESH, CraftPlanEnter.of(false, true));
    }

    @Test
    void withoutAnUpToDatePlanEnterComputesAndWaits() {
        assertEquals(COMPUTE_THEN_LAUNCH, CraftPlanEnter.of(false, false));
    }

    @Test
    void theAwaitedPlanLaunchesOnArrival() {
        assertTrue(CraftPlanEnter.launchOnArrival(64, 64, 64));
    }

    @Test
    void nothingLaunchesWhenEnterWaitedForNothing() {
        assertFalse(CraftPlanEnter.launchOnArrival(0, 64, 64));
    }

    @Test
    void aPlanForAnotherAmountDoesNotLaunch() {
        // un plan plus ancien (32) arrive alors qu'Entree attend celui de 64
        assertFalse(CraftPlanEnter.launchOnArrival(64, 32, 64));
    }

    @Test
    void changingTheAmountAfterEnterCancelsTheLaunch() {
        // Entree sur 64, puis le joueur tape 640 : le plan de 64 arrive, il ne part pas
        assertFalse(CraftPlanEnter.launchOnArrival(64, 64, 640));
    }
}
