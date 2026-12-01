package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StockRuleTest {
    @Test
    void launchesMissingUpToBatch() {
        assertEquals(4, StockRule.amountToLaunch(2, 8, 4));
        assertEquals(6, StockRule.amountToLaunch(2, 8, 64));
    }

    @Test
    void nothingWhenStockReached() {
        assertEquals(0, StockRule.amountToLaunch(8, 8, 4));
        assertEquals(0, StockRule.amountToLaunch(9_999, 8, 4));
    }

    @Test
    void clampsToMaxAmount() {
        assertEquals(1_000_000, StockRule.amountToLaunch(0, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    // un lot nul ou negatif (NBT ecrit a la main) lance quand meme une unite : le mainteneur ne reste jamais bloque
    @Test
    void aBatchBelowOneStillLaunchesOne() {
        assertEquals(1, StockRule.amountToLaunch(0, 8, 0));
        assertEquals(1, StockRule.amountToLaunch(0, 8, -5));
    }

    // un stock negatif n'existe pas : il ne fait pas deborder la soustraction
    @Test
    void aNegativeStockDoesNotOverflow() {
        assertEquals(1_000_000, StockRule.amountToLaunch(Long.MIN_VALUE, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    // le recul d'une ligne en echec : 100, puis le double, jusqu'a une minute
    @Test
    void retryDelayDoublesUpToOneMinute() {
        assertEquals(100, StockRule.retryDelay(1, 100));
        assertEquals(200, StockRule.retryDelay(2, 100));
        assertEquals(400, StockRule.retryDelay(3, 100));
        assertEquals(800, StockRule.retryDelay(4, 100));
        assertEquals(1_200, StockRule.retryDelay(5, 100));
        assertEquals(1_200, StockRule.retryDelay(6, 100));
    }

    // aucun echec (ou un compte forge) vaut le prochain passage ; un compte immense ne deborde pas
    @Test
    void retryDelayIsBounded() {
        assertEquals(100, StockRule.retryDelay(0, 100));
        assertEquals(100, StockRule.retryDelay(-3, 100));
        assertEquals(1_200, StockRule.retryDelay(63, 100));
        assertEquals(1_200, StockRule.retryDelay(Integer.MAX_VALUE, 100));
        // une periode plus longue que le plafond reste la periode : jamais plus souvent qu'un passage
        assertEquals(2_000, StockRule.retryDelay(4, 2_000));
    }
}
