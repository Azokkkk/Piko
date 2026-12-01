package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** L'etiquette d'une case liquide du terminal : des seaux, trois signes au plus, jamais de reduction ; l'infobulle dit la quantite exacte. */
class FluidLabelTest {
    @Test
    void underABucketTheFractionIsWrittenWithoutALeadingZero() {
        assertEquals(".75", FluidLabel.of(750));
        assertEquals(".99", FluidLabel.of(999), "la fraction est tronquee, jamais arrondie au seau");
        assertEquals(".1", FluidLabel.of(100), "un zero final ne s'ecrit pas");
        assertEquals(".01", FluidLabel.of(10));
    }

    @Test
    void lessThanAHundredthOfABucketIsApproximatelyNothing() {
        assertEquals("~0", FluidLabel.of(9));
        assertEquals("~0", FluidLabel.of(1));
    }

    @Test
    void oneDigitOfBucketsKeepsOneDecimalWhenItIsNotZero() {
        assertEquals("1", FluidLabel.of(1_000));
        assertEquals("1.5", FluidLabel.of(1_500));
        assertEquals("1", FluidLabel.of(1_050), "1,05 seau : la decimale tronquee est un zero, elle ne s'ecrit pas");
        assertEquals("9.9", FluidLabel.of(9_999));
    }

    @Test
    void twoOrThreeDigitsOfBucketsAreWholeNumbers() {
        assertEquals("10", FluidLabel.of(10_000));
        assertEquals("12", FluidLabel.of(12_345));
        assertEquals("999", FluidLabel.of(999_999));
    }

    @Test
    void biggerStocksTakeTheSiSuffixOfBuckets() {
        assertEquals("1K", FluidLabel.of(1_000_000));
        assertEquals("1K", FluidLabel.of(1_500_000), "1,5K ferait quatre signes");
        assertEquals("12K", FluidLabel.of(12_345_678));
        assertEquals("99K", FluidLabel.of(99_999_999), "avec un suffixe, deux chiffres au plus");
        assertEquals(".1M", FluidLabel.of(100_000_000), "a 100K, le suffixe suivant prend la fraction, comme AE2");
        assertEquals(".9M", FluidLabel.of(999_999_999));
        assertEquals("1M", FluidLabel.of(1_234_567_890L));
    }

    @Test
    void noLabelIsEverLongerThanThreeSigns() {
        long[] amounts = {1, 9, 10, 99, 100, 750, 999, 1_000, 1_001, 1_999, 9_999, 10_000, 99_999, 100_000, 999_999, 1_000_000, 9_999_999, 99_999_999,
                999_999_999, 1_000_000_000L, 999_999_999_999L, Long.MAX_VALUE};
        for (long amount : amounts) {
            String label = FluidLabel.of(amount);
            assertTrue(label.length() <= 3, amount + " mB : « " + label + " » est trop long");
            assertTrue(!label.isEmpty(), amount + " mB : etiquette vide");
        }
    }

    // le meme abrege sert au nombre d'une case d'objets quand le texte ne peut pas etre reduit (l'echelle d'interface 1)
    @Test
    void aCountIsCompactedToThreeSigns() {
        assertEquals("0", FluidLabel.compact(0));
        assertEquals("0", FluidLabel.compact(-5));
        assertEquals("64", FluidLabel.compact(64));
        assertEquals("999", FluidLabel.compact(999));
        assertEquals("1K", FluidLabel.compact(1_000));
        assertEquals("1K", FluidLabel.compact(1_999), "arrondi vers le bas, comme les seaux");
        assertEquals("99K", FluidLabel.compact(99_999));
        assertEquals(".1M", FluidLabel.compact(100_000));
        assertEquals("12M", FluidLabel.compact(12_345_678));
        for (long count = 1; count < Long.MAX_VALUE / 7; count *= 7) {
            assertTrue(FluidLabel.compact(count).length() <= 3, count + " : " + FluidLabel.compact(count));
        }
    }
}
