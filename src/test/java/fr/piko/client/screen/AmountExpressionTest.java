package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.client.screen.AmountExpression.Result;
import fr.piko.client.screen.AmountExpression.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Le calcul du champ de quantite du plan de fabrication : operations, priorites, arrondi, bornes et textes invalides. */
class AmountExpressionTest {
    /** La borne du plan de fabrication ({@code CraftingService.MAX_AMOUNT}). */
    private static final long MAX = 1_000_000;

    private static Result eval(String text) {
        return AmountExpression.evaluate(text, MAX);
    }

    private static void assertValue(long expected, String text) {
        assertEquals(new Result(Status.VALID, expected), eval(text), text);
    }

    private static void assertStatus(Status expected, String text) {
        Result result = eval(text);
        assertEquals(expected, result.status(), text);
    }

    // --- nombres seuls : le cas d'avant le calcul ---

    @Test
    void aPlainNumberIsItsOwnValue() {
        assertValue(1, "1");
        assertValue(64, "64");
        assertValue(320, "320");
        assertValue(1_000_000, "1000000");
    }

    @Test
    void leadingZerosAreIgnored() {
        assertValue(64, "064");
        assertValue(7, "0000007");
    }

    @Test
    void anEmptyTextIsEmptyNotInvalid() {
        assertEquals(new Result(Status.EMPTY, 0), eval(""));
        assertEquals(new Result(Status.EMPTY, 0), eval("   "));
        assertFalse(eval("").usable());
    }

    // --- les quatre operations ---

    @Test
    void theExampleOfTheIssue() {
        assertValue(320, "64*5");
    }

    @Test
    void additionAndSubtraction() {
        assertValue(80, "64+16");
        assertValue(48, "64-16");
        assertValue(100, "1+2+3+94");
        assertValue(10, "20-5-5");
    }

    @Test
    void multiplicationAliases() {
        assertValue(320, "64x5");
        assertValue(320, "64X5");
        assertValue(320, "64×5");
        assertValue(320, "64 x 5");
        assertValue(320, "64 * 5");
    }

    @Test
    void divisionAndMinusAliases() {
        assertValue(32, "64÷2");
        assertValue(32, "64/2");
        assertValue(48, "64−16");
    }

    // --- priorites et parentheses ---

    @Test
    void multiplicationAndDivisionComeBeforeAdditionAndSubtraction() {
        assertValue(14, "2+3*4");
        assertValue(14, "3*4+2");
        assertValue(10, "2*3+8/2");
        assertValue(1, "7-3*2");
        assertValue(5, "1+8/2");
    }

    @Test
    void sameLevelOperationsGoFromLeftToRight() {
        assertValue(5, "10-3-2"); // (10-3)-2, pas 10-(3-2)
        assertValue(5, "100/10/2"); // (100/10)/2, pas 100/(10/2)
        assertValue(20, "10/2*4"); // (10/2)*4, pas 10/(2*4)
    }

    @Test
    void parenthesesComeFirst() {
        assertValue(160, "(64+16)*2");
        assertValue(896, "2*(3+4)*64");
        assertValue(20, "(2+3)*4");
        assertValue(64, "(64)");
        assertValue(64, "((((64))))");
        assertValue(9, "10-(3-2)");
        assertValue(10, "100/(10/2)/4+5");
    }

    // --- espaces ---

    @Test
    void spacesAreIgnoredEverywhere() {
        assertValue(320, " 64 * 5 ");
        assertValue(160, "( 64 + 16 ) * 2");
        assertValue(1000, "1 000"); // les milliers groupes a la francaise
        assertValue(16000, "16 * 1 000");
    }

    // --- division et arrondi ---

    @Test
    void anExactDivisionIsExact() {
        assertValue(16, "64/4");
        assertValue(1000, "16000/16");
    }

    @Test
    void aFractionalResultIsRoundedUp() {
        assertValue(34, "100/3"); // 33,33… : on fabrique de quoi couvrir
        assertValue(4, "7/2");
        assertValue(1, "1/3");
        assertValue(1, "1/1000000");
        assertValue(34, "(100/3)");
        assertValue(3, "5/2+0"); // 2,5 → 3
    }

    @Test
    void onlyTheResultIsRoundedNotEachDivision() {
        assertValue(100, "100/3*3");
        assertValue(64, "64/3*3");
        assertValue(12, "100/9"); // 11,1… → 12
        assertValue(12, "100/3/3"); // le meme nombre, exactement : 100/9
        assertValue(2, "1/2+1/2+1/2"); // 1,5 → 2 (et non 1+1+1)
    }

    @Test
    void aDivisionByZeroIsInvalid() {
        assertStatus(Status.INVALID, "5/0");
        assertStatus(Status.INVALID, "5/(3-3)");
        assertStatus(Status.INVALID, "0/0");
        assertStatus(Status.INVALID, "64÷0");
        assertStatus(Status.INVALID, "1/(1/2-1/2)");
    }

    // --- resultats nuls ou negatifs ---

    @Test
    void zeroIsTooSmall() {
        assertEquals(new Result(Status.TOO_SMALL, 0), eval("0"));
        assertStatus(Status.TOO_SMALL, "000");
        assertStatus(Status.TOO_SMALL, "64-64");
        assertStatus(Status.TOO_SMALL, "0*64");
        assertStatus(Status.TOO_SMALL, "0/5");
        assertFalse(eval("0").usable());
    }

    @Test
    void aNegativeResultIsTooSmall() {
        assertEquals(new Result(Status.TOO_SMALL, 0), eval("5-10"));
        assertStatus(Status.TOO_SMALL, "-16");
        assertStatus(Status.TOO_SMALL, "−16");
        assertStatus(Status.TOO_SMALL, "-1/3"); // -0,33… arrondi au-dessus : 0
        assertStatus(Status.TOO_SMALL, "(5-10)*64");
        assertFalse(eval("5-10").usable());
    }

    @Test
    void aSignBeforeANumberOrABracket() {
        assertValue(5, "-5+10");
        assertValue(5, "+5");
        assertValue(8, "5--3");
        assertValue(15, "-(2-5)*5");
        assertValue(6, "-2*-3");
        assertValue(2, "-(-2)");
    }

    @Test
    void aNegativeIntermediateValueIsFine() {
        assertValue(1, "(1-5)/2+3"); // -2 + 3
        assertValue(2, "-3/2+3"); // -1,5 + 3 = 1,5 → 2
    }

    // --- depassement ---

    @Test
    void aResultAboveTheMaximumIsCappedToTheMaximum() {
        assertEquals(new Result(Status.CAPPED, MAX), eval("1000001"));
        assertEquals(new Result(Status.CAPPED, MAX), eval("9999999"));
        assertEquals(new Result(Status.CAPPED, MAX), eval("999999*999999"));
        assertEquals(new Result(Status.CAPPED, MAX), eval("500001*2"));
        assertTrue(eval("9999999").usable());
    }

    @Test
    void numbersBeyondALongDoNotOverflow() {
        assertEquals(new Result(Status.CAPPED, MAX), eval("9999999999999999999")); // au-dela d'un long
        assertEquals(new Result(Status.CAPPED, MAX), eval("9223372036854775807*9223372036854775807"));
        assertEquals(new Result(Status.CAPPED, MAX), eval("99999999999999999999999999999999"));
        assertStatus(Status.TOO_SMALL, "0-99999999999999999999"); // tres negatif : trop petit, pas ramene au maximum
        assertStatus(Status.TOO_SMALL, "-9223372036854775808/-1*-1");
    }

    @Test
    void aHugeIntermediateValueCanComeBackWithinBounds() {
        assertValue(1, "99999999999999999999-99999999999999999998");
        assertValue(64, "9999999999999999999*64/9999999999999999999");
        assertValue(1, "9223372036854775807-9223372036854775806");
    }

    @Test
    void theBoundIsTheGivenMaximum() {
        assertEquals(new Result(Status.VALID, 64), AmountExpression.evaluate("64", 64));
        assertEquals(new Result(Status.CAPPED, 64), AmountExpression.evaluate("65", 64));
        assertEquals(new Result(Status.CAPPED, 1), AmountExpression.evaluate("2", 1));
    }

    // --- textes invalides ---

    @ParameterizedTest
    @ValueSource(strings = {"64*", "*5", "/5", "64/", "64+", "-", "+", "*", "64**5", "64*/5", "64+*5", "x", "64xx5"})
    void aMissingNumberIsInvalid(String text) {
        assertStatus(Status.INVALID, text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"(64", "64)", "(", ")", "()", "(64))", "((64)", ")64(", "(64+16", "2*(3+4", "64(", "(64)("})
    void unbalancedBracketsAreInvalid(String text) {
        assertStatus(Status.INVALID, text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2(3+4)", "(3+4)2", "(2)(3)", "2^3", "1.5", "1,5", "abc", "64a", "3s", "1e3", "64%", "5!", "64=", "\t64", "64\n"})
    void anythingElseIsInvalid(String text) {
        assertStatus(Status.INVALID, text);
    }

    @Test
    void anInvalidTextGivesZero() {
        assertEquals(new Result(Status.INVALID, 0), eval("64*"));
        assertFalse(eval("64*").usable());
    }

    @Test
    void tooDeepANestingIsInvalidWithoutAStackOverflow() {
        String deep = "(".repeat(10_000) + "1" + ")".repeat(10_000);
        assertStatus(Status.INVALID, deep);
        assertStatus(Status.INVALID, "-".repeat(10_000) + "1");
        String fine = "(".repeat(AmountExpression.MAX_DEPTH - 1) + "1" + ")".repeat(AmountExpression.MAX_DEPTH - 1);
        assertValue(1, fine);
    }

    @Test
    void aLongButFlatCalculationWorks() {
        assertValue(1000, "1" + "+1".repeat(999));
    }

    // --- le filtre du champ et ce qu'est un calcul ---

    @Test
    void theFilterAcceptsCalculationsBeingTyped() {
        assertTrue(AmountExpression.allowed(""));
        assertTrue(AmountExpression.allowed("64"));
        assertTrue(AmountExpression.allowed("64*"));
        assertTrue(AmountExpression.allowed("(64+16)*2"));
        assertTrue(AmountExpression.allowed("64 x 5"));
        assertTrue(AmountExpression.allowed("64×5÷2−1"));
        assertTrue(AmountExpression.allowed("((("));
    }

    @Test
    void theFilterRefusesOtherCharacters() {
        assertFalse(AmountExpression.allowed("1.5"));
        assertFalse(AmountExpression.allowed("2^3"));
        assertFalse(AmountExpression.allowed("abc"));
        assertFalse(AmountExpression.allowed("64y"));
        assertFalse(AmountExpression.allowed("64\t"));
        assertFalse(AmountExpression.allowed("64="));
    }

    @Test
    void aCalculationIsAnythingButDigitsAndSpaces() {
        assertFalse(AmountExpression.calculation(""));
        assertFalse(AmountExpression.calculation("64"));
        assertFalse(AmountExpression.calculation("1 000"));
        assertTrue(AmountExpression.calculation("64*5"));
        assertTrue(AmountExpression.calculation("(64)"));
        assertTrue(AmountExpression.calculation("-5"));
        assertTrue(AmountExpression.calculation("64x5"));
    }

    @Test
    void theFieldLengthHoldsAReasonableCalculation() {
        String text = "(64+16)*2*(1000/3)";
        assertTrue(text.length() <= AmountExpression.MAX_LENGTH);
        assertValue(53334, text); // 160 × 333,33… = 53 333,33… → 53 334
    }
}
