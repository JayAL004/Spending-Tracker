package spendingtracker;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;

/** One purchase. Immutable, so once it is created it can't change underneath the data structures holding it. */
public final class Expense {
    public static final int MAX_CATEGORY_LENGTH = 30;
    public static final int MAX_NOTE_LENGTH = 100;

    /**
     * Orders expenses from the biggest amount to the smallest. Ties go to the earlier date,
     * then category and note, so the order is always the same.
     */
    public static final Comparator<Expense> BIGGEST_FIRST =
            Comparator.comparingLong(Expense::getAmountCents).reversed()
                    .thenComparing(Expense::getDate)
                    .thenComparing(Expense::getCategory)
                    .thenComparing(Expense::getNote);

    private final long amountCents;
    private final String category;
    private final LocalDate date;
    private final String note;

    /**
     * @throws IllegalArgumentException if the amount is not between 1 cent and the maximum,
     *         the category is blank or too long, the date is missing, or the note is too long
     */
    public Expense(long amountCents, String category, LocalDate date, String note) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("The amount must be more than $0.00.");
        }
        if (amountCents > MoneyUtil.MAX_CENTS) {
            throw new IllegalArgumentException("That amount is too large.");
        }
        if (date == null) {
            throw new IllegalArgumentException("A date is required.");
        }
        this.amountCents = amountCents;
        this.category = cleanCategory(category);
        this.date = date;
        this.note = cleanNote(note);
    }

    /** Trims a category name and squeezes runs of spaces into one. */
    public static String cleanCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("A category is required.");
        }
        String cleaned = category.trim().replaceAll("\\s+", " ");
        if (cleaned.length() > MAX_CATEGORY_LENGTH) {
            throw new IllegalArgumentException("Category names can be at most " + MAX_CATEGORY_LENGTH + " characters.");
        }
        return cleaned;
    }

    /** Trims a note, squeezes runs of whitespace (including line breaks) into one space, and limits its length. */
    public static String cleanNote(String note) {
        if (note == null) {
            return "";
        }
        String cleaned = note.trim().replaceAll("\\s+", " ");   // also turns line breaks into spaces
        if (cleaned.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("Notes can be at most " + MAX_NOTE_LENGTH + " characters.");
        }
        return cleaned;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getCategory() {
        return category;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getNote() {
        return note;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Expense)) {
            return false;
        }
        Expense that = (Expense) other;
        return amountCents == that.amountCents && category.equals(that.category)
                && date.equals(that.date) && note.equals(that.note);
    }

    @Override
    public int hashCode() {
        return Objects.hash(amountCents, category, date, note);
    }

    /** Looks like: 2026-11-12  Food  $18.50  Pizza with friends */
    @Override
    public String toString() {
        String text = date + "  " + category + "  " + MoneyUtil.format(amountCents);
        return note.isEmpty() ? text : text + "  " + note;
    }
}
