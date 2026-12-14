package spendingtracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MoneyUtilTest {

    @Test
    void parseHandlesCommonFormats() {
        assertEquals(1850L, MoneyUtil.parse("18.50"));
        assertEquals(1850L, MoneyUtil.parse("$18.50"));
        assertEquals(123450L, MoneyUtil.parse("1,234.5"));
        assertEquals(500L, MoneyUtil.parse("5"));
        assertEquals(99L, MoneyUtil.parse(".99"));
        assertEquals(500L, MoneyUtil.parse("5."));
        assertEquals(725L, MoneyUtil.parse("  7.25  "));
        assertEquals(0L, MoneyUtil.parse("0"));
    }

    @Test
    void parseIsExactForAmountsThatBreakDoubles() {
        // 0.1 + 0.2 is not exactly 0.3 as a double, but in cents it is
        assertEquals(30L, MoneyUtil.parse("0.10") + MoneyUtil.parse("0.20"));
        assertEquals(1999L, MoneyUtil.parse("19.99"));
    }

    @Test
    void parseRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse(""));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse(null));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("$"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("12.5.0"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("1e3"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("5 dollars"));
    }

    @Test
    void parseRejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("-5"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("-$5.00"));
    }

    @Test
    void parseRejectsMoreThanTwoDecimalPlaces() {
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("1.234"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("0.001"));
    }

    @Test
    void parseRejectsAmountsThatAreTooLarge() {
        assertEquals(MoneyUtil.MAX_CENTS, MoneyUtil.parse("1000000000"));          // exactly the maximum is fine
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("1000000000.01"));
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.parse("99999999999999999999"));
    }

    @Test
    void formatShowsDollarsAndCents() {
        assertEquals("$0.00", MoneyUtil.format(0));
        assertEquals("$0.05", MoneyUtil.format(5));
        assertEquals("$18.50", MoneyUtil.format(1850));
        assertEquals("$1,000.00", MoneyUtil.format(100000));
        assertEquals("$1,234,567.89", MoneyUtil.format(123456789));
        assertEquals("-$2.50", MoneyUtil.format(-250));
    }

    @Test
    void plainHasNoSymbolsOrCommas() {
        assertEquals("18.50", MoneyUtil.plain(1850));
        assertEquals("0.05", MoneyUtil.plain(5));
        assertEquals("1234567.89", MoneyUtil.plain(123456789));
    }

    @Test
    void formatAndParseAreInverses() {
        long[] samples = {1, 99, 100, 1850, 123456, 99999999};
        for (long cents : samples) {
            assertEquals(cents, MoneyUtil.parse(MoneyUtil.plain(cents)));
            assertEquals(cents, MoneyUtil.parse(MoneyUtil.format(cents)));
        }
    }

    @Test
    void percentOfRoundsToWholeNumbers() {
        assertEquals(82L, MoneyUtil.percentOf(16430, 20000));   // 82.15
        assertEquals(33L, MoneyUtil.percentOf(1, 3));
        assertEquals(67L, MoneyUtil.percentOf(2, 3));
        assertEquals(100L, MoneyUtil.percentOf(500, 500));
        assertEquals(0L, MoneyUtil.percentOf(0, 500));
        assertEquals(150L, MoneyUtil.percentOf(750, 500));
    }

    @Test
    void percentOfRejectsAZeroWhole() {
        assertThrows(IllegalArgumentException.class, () -> MoneyUtil.percentOf(5, 0));
    }
}
