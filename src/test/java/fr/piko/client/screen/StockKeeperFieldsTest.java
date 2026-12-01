package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Les champs de quantite du mainteneur : le cran de la molette, les bornes, la lecture du texte. */
class StockKeeperFieldsTest {
    @Test
    void anItemWheelStepIsOneOrSixteenWithShift() {
        assertEquals(11, StockKeeperFields.wheel(10, false, false, true));
        assertEquals(9, StockKeeperFields.wheel(10, false, false, false));
        assertEquals(26, StockKeeperFields.wheel(10, false, true, true));
        assertEquals(1, StockKeeperFields.wheel(10, false, true, false));
    }

    @Test
    void aFluidWheelStepIsOneHundredOrOneThousandMillibucketsWithShift() {
        assertEquals(1_100, StockKeeperFields.wheel(1_000, true, false, true));
        assertEquals(900, StockKeeperFields.wheel(1_000, true, false, false));
        assertEquals(2_000, StockKeeperFields.wheel(1_000, true, true, true));
        assertEquals(1, StockKeeperFields.wheel(1_000, true, true, false));
    }

    @Test
    void theWheelStaysWithinOneAndAMillion() {
        assertEquals(1, StockKeeperFields.wheel(1, false, false, false));
        assertEquals(1_000_000, StockKeeperFields.wheel(1_000_000, false, false, true));
        assertEquals(1_000_000, StockKeeperFields.wheel(999_990, false, true, true));
        assertEquals(999_600, StockKeeperFields.wheel(999_500, true, false, true));
        assertEquals(1_000_000, StockKeeperFields.wheel(999_950, true, false, true));
    }

    @Test
    void aTypedTextIsReadAsDigitsWithinBounds() {
        assertEquals(64, StockKeeperFields.parse("64"));
        assertEquals(1, StockKeeperFields.parse("0"));
        assertEquals(1, StockKeeperFields.parse("0000000"));
        assertEquals(1_000_000, StockKeeperFields.parse("1000000"));
        assertEquals(1_000_000, StockKeeperFields.parse("9999999"));
    }

    @Test
    void anEmptyOrForeignTextIsNotAQuantity() {
        assertEquals(-1, StockKeeperFields.parse(""));
        assertEquals(-1, StockKeeperFields.parse("12a"));
        assertEquals(-1, StockKeeperFields.parse("-5"));
        assertEquals(-1, StockKeeperFields.parse("12345678"));
    }

    @Test
    void theFilterAcceptsOnlyDigits() {
        assertTrue(StockKeeperFields.digitsOnly(""));
        assertTrue(StockKeeperFields.digitsOnly("1234567"));
        assertFalse(StockKeeperFields.digitsOnly("12 3"));
        assertFalse(StockKeeperFields.digitsOnly("1.5"));
        assertFalse(StockKeeperFields.digitsOnly("-1"));
    }

    /**
     * La molette sous latence : trois crans de 1 envoyes coup sur coup, l'echo du premier arrivant entre le deuxieme et le troisieme. Le
     * champ garde ce que le joueur a regle : l'echo en retard ne le reecrit pas, et trois crans font bien +3.
     */
    @Test
    void aWheelUnderLatencyDoesNotLoseNotches() {
        StockKeeperFields.Echo echo = new StockKeeperFields.Echo();
        long box = 10;
        assertTrue(echo.rewrite(10, true, 0), "la premiere valeur du serveur s'ecrit");
        box = StockKeeperFields.wheel(box, false, false, true);
        echo.sent(box, 1);
        box = StockKeeperFields.wheel(box, false, false, true);
        echo.sent(box, 3);
        // l'echo du premier cran (11) arrive alors que le champ en est a 12 : il ne le reecrit pas
        if (echo.rewrite(11, false, 5)) {
            box = 11;
        }
        box = StockKeeperFields.wheel(box, false, false, true);
        echo.sent(box, 6);
        assertEquals(13, box, "trois crans font +3");
        // les echos suivants (12, puis 13) ne changent rien non plus, et le dernier rend la main au serveur
        assertFalse(echo.rewrite(12, false, 8));
        assertTrue(echo.rewrite(13, false, 10), "l'echo de la derniere valeur envoyee regle l'attente");
        assertFalse(echo.rewrite(13, false, 11), "puis plus rien a reecrire");
        assertTrue(echo.rewrite(20, false, 12), "une valeur du serveur qu'on n'attend plus s'ecrit");
    }

    @Test
    void anEchoThatNeverComesDoesNotBlockTheFieldForever() {
        StockKeeperFields.Echo echo = new StockKeeperFields.Echo();
        echo.rewrite(10, true, 0);
        echo.sent(500, 1);
        assertFalse(echo.rewrite(40, false, 50), "pendant l'attente, une valeur autre ne s'ecrit pas");
        assertTrue(echo.rewrite(40, false, 1 + StockKeeperFields.Echo.HOLD_TICKS), "l'attente finie, la valeur du serveur reprend la main");
    }

    /**
     * Le serveur garde 10 (un refus, une borne) alors que le joueur a regle 11 : l'attente finie, le champ montre de nouveau ce que le serveur
     * dit, meme si c'est la valeur que le champ montrait avant le reglage. Sans cela il resterait a 11 jusqu'au prochain changement du serveur.
     */
    @Test
    void anExpiredWaitRewritesAFieldThatShowsAValueTheServerNeverHad() {
        StockKeeperFields.Echo echo = new StockKeeperFields.Echo();
        assertTrue(echo.rewrite(10, true, 0));
        echo.sent(11, 1);
        assertFalse(echo.rewrite(10, false, 50), "pendant l'attente, le champ garde ce que le joueur a regle");
        assertTrue(echo.rewrite(10, false, 1 + StockKeeperFields.Echo.HOLD_TICKS), "l'attente finie, le champ reprend la valeur du serveur");
        assertEquals(10, echo.known(10), "la valeur connue est celle du serveur");
        assertFalse(echo.rewrite(10, false, 2 + StockKeeperFields.Echo.HOLD_TICKS), "puis plus rien a reecrire");
    }

    @Test
    void aNewKeyForgetsWhatWasSent() {
        StockKeeperFields.Echo echo = new StockKeeperFields.Echo();
        echo.rewrite(10, true, 0);
        echo.sent(500, 1);
        assertTrue(echo.rewrite(64, true, 2), "la cle a change : le champ montre ce que le serveur dit, sans attendre l'echo d'une autre ligne");
        assertEquals(64, echo.known(64));
    }

    @Test
    void theKnownValueIsTheLastOneSentWhileItsEchoIsAwaited() {
        StockKeeperFields.Echo echo = new StockKeeperFields.Echo();
        echo.rewrite(10, true, 0);
        assertEquals(10, echo.known(10));
        echo.sent(12, 1);
        assertEquals(12, echo.known(10), "le serveur dit encore 10, le joueur a envoye 12");
        echo.rewrite(12, false, 2);
        assertEquals(12, echo.known(12));
    }

    // le compte a rebours du recul : en secondes entieres, arrondi au-dessus, rien quand la ligne n'attend pas
    @Test
    void retrySecondsRoundUp() {
        assertEquals(0, StockKeeperFields.retrySeconds(0, 5_000));
        assertEquals(0, StockKeeperFields.retrySeconds(5_000, 5_000));
        assertEquals(0, StockKeeperFields.retrySeconds(4_000, 5_000));
        assertEquals(1, StockKeeperFields.retrySeconds(5_001, 5_000));
        assertEquals(1, StockKeeperFields.retrySeconds(5_020, 5_000));
        assertEquals(2, StockKeeperFields.retrySeconds(5_021, 5_000));
        assertEquals(60, StockKeeperFields.retrySeconds(6_200, 5_000));
    }
}
