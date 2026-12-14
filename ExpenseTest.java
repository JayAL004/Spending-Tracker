package spendingtracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExpenseTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 12);

    @Test
    void storesItsValues() {
        Expense e = new Expense(1850, "Food", DAY, "Pizza with friends");
        assertEquals(1850L, e.getAmountCents());
        assertEquals("Food", e.getCategory());
        assertEquals(DAY, e.getDate());
        assertEquals("Pizza with friends", e.getNote());
    }

    @Test
    void tidiesCategoryAndNote() {
        Expense e = new Expense(100, "  food    court ", DAY, "  line one\n   line two  ");
        assertEquals("food court", e.getCategory());
        assertEquals("line one line two", e.getNote());
    }

    @Test
    void aMissingNoteBecomesEmpty() {
        assertEquals("", new Expense(100, "Food", DAY, null).getNote());
        assertEquals("", new Expense(100, "Food", DAY, "   ").getNote());
    }

    @Test
    void rejectsAmountsOutsideTheAllowedRange() {
        assertThrows(IllegalArgumentException.class, () -> new Expense(0, "Food", DAY, ""));
        assertThrows(IllegalArgumentException.class, () -> new Expense(-1, "Food", DAY, ""));
        assertThrows(IllegalArgumentException.class, () -> new Expense(MoneyUtil.MAX_CENTS + 1, "Food", DAY, ""));
        assertEquals(MoneyUtil.MAX_CENTS, new Expense(MoneyUtil.MAX_CENTS, "Food", DAY, "").getAmountCents());
    }

    @Test
    void rejectsBadCategories() {
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, null, DAY, ""));
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, "", DAY, ""));
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, "    ", DAY, ""));
        String tooLong = "x".repeat(Expense.MAX_CATEGORY_LENGTH + 1);
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, tooLong, DAY, ""));
        String longest = "x".repeat(Expense.MAX_CATEGORY_LENGTH);
        assertEquals(longest, new Expense(100, longest, DAY, "").getCategory());
    }

    @Test
    void rejectsAMissingDate() {
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, "Food", null, ""));
    }

    @Test
    void rejectsATooLongNote() {
        String tooLong = "n".repeat(Expense.MAX_NOTE_LENGTH + 1);
        assertThrows(IllegalArgumentException.class, () -> new Expense(100, "Food", DAY, tooLong));
    }

    @Test
    void equalsAndHashCodeUseTheValues() {
        Expense a = new Expense(1850, "Food", DAY, "Pizza");
        Expense same = new Expense(1850, "Food", DAY, "Pizza");
        assertEquals(a, same);
        assertEquals(a.hashCode(), same.hashCode());
        assertFalse(a.equals(new Expense(1851, "Food", DAY, "Pizza")));
        assertFalse(a.equals(new Expense(1850, "Fun", DAY, "Pizza")));
        assertFalse(a.equals(new Expense(1850, "Food", DAY.plusDays(1), "Pizza")));
        assertFalse(a.equals(new Expense(1850, "Food", DAY, "Tacos")));
        assertFalse(a.equals(null));
    }

    @Test
    void toStringShowsDateCategoryAmountAndNote() {
        assertEquals("2026-11-12  Food  $18.50  Pizza with friends",
                new Expense(1850, "Food", DAY, "Pizza with friends").toString());
        assertEquals("2026-11-12  Food  $18.50", new Expense(1850, "Food", DAY, "").toString());
    }

    @Test
    void biggestFirstOrdersByAmountThenEarlierDate() {
        Expense small = new Expense(500, "Food", LocalDate.of(2026, 11, 1), "");
        Expense big = new Expense(2000, "Food", LocalDate.of(2026, 11, 20), "");
        Expense tieEarly = new Expense(500, "Food", LocalDate.of(2026, 10, 31), "");

        List<Expense> list = new ArrayList<>();
        list.add(small);
        list.add(big);
        list.add(tieEarly);
        list.sort(Expense.BIGGEST_FIRST);

        assertEquals(big, list.get(0));
        assertEquals(tieEarly, list.get(1));   // same amount as small, but an earlier date
        assertEquals(small, list.get(2));
    }

    @Test
    void biggestFirstGivesAConsistentOrderForFullTies() {
        Expense a = new Expense(500, "Alpha", DAY, "x");
        Expense b = new Expense(500, "Beta", DAY, "x");
        assertTrue(Expense.BIGGEST_FIRST.compare(a, b) < 0);
        assertTrue(Expense.BIGGEST_FIRST.compare(b, a) > 0);
        assertEquals(0, Expense.BIGGEST_FIRST.compare(a, new Expense(500, "Alpha", DAY, "x")));
    }
}
