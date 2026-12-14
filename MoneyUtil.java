package spendingtracker;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Helpers for working with money.
 *
 * All money in this program is stored as a whole number of cents in a long, never
 * as a double, so totals never pick up rounding errors (0.1 + 0.2 is not 0.3 in a double).
 */
public final class MoneyUtil {
    /** The largest amount accepted: $1,000,000,000.00. Keeps sums far away from overflowing a long. */
    public static final long MAX_CENTS = 100_000_000_000L;

    private MoneyUtil() {
    }

    /**
     * Turns text like "18.50", "$18.50" or "1,234.5" into cents.
     *
     * @throws IllegalArgumentException if the text is not a valid, non-negative amount
     *         with at most 2 decimal places that is not too large
     */
    public static long parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Please enter an amount.");
        }
        String cleaned = text.trim().replace("$", "").replace(",", "").trim();
        if (cleaned.startsWith("-")) {
            throw new IllegalArgumentException("Amounts can't be negative.");
        }
        if (!cleaned.matches("\\d+\\.?\\d*|\\.\\d+")) {
            throw new IllegalArgumentException("\"" + text.trim() + "\" is not a valid amount.");
        }
        int dot = cleaned.indexOf('.');
        if (dot >= 0 && cleaned.length() - dot - 1 > 2) {
            throw new IllegalArgumentException("Use at most 2 decimal places (cents).");
        }
        BigDecimal cents = new BigDecimal(cleaned).movePointRight(2);
        if (cents.compareTo(BigDecimal.valueOf(MAX_CENTS)) > 0) {
            throw new IllegalArgumentException("That amount is too large.");
        }
        return cents.longValueExact();
    }

    /** Formats cents for display, like $1,234.50 (or -$2.50 for a negative amount). */
    public static String format(long cents) {
        long abs = Math.abs(cents);
        String text = String.format(Locale.US, "%,d.%02d", abs / 100, abs % 100);
        return (cents < 0 ? "-$" : "$") + text;
    }

    /** Formats a non-negative amount for the data file, with no dollar sign or commas: 1234.50 */
    public static String plain(long cents) {
        return String.format(Locale.US, "%d.%02d", cents / 100, cents % 100);
    }

    /** What percent {@code part} is of {@code whole}, rounded to a whole number. */
    public static long percentOf(long part, long whole) {
        if (whole <= 0) {
            throw new IllegalArgumentException("The whole must be greater than zero.");
        }
        return Math.round(part * 100.0 / whole);
    }
}
