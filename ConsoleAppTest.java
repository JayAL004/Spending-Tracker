package spendingtracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Scanner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Types into the menu for the user (using a script of input lines) and checks what the program prints. */
class ConsoleAppTest {
    /** Pretend today is November 12, 2026. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneOffset.UTC);

    private SpendingTracker tracker;
    private Path file;

    @BeforeEach
    void setUp() throws IOException {
        tracker = new SpendingTracker();
        // Each test gets its own folder, because the classifier saves its two files next to the expenses file.
        Path folder = Files.createTempDirectory("spending-app");
        file = folder.resolve("expenses.csv");
    }

    /** Runs the program with these lines typed in (one per Enter press) and returns everything it printed. */
    private String run(String... inputLines) {
        String input = String.join("\n", inputLines) + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ConsoleApp(tracker, file, new Scanner(input), new PrintStream(bytes, true), CLOCK).run();
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    /** Food $145.80 (limit $200.00), Transport $62.00 and Fun $41.25 in November 2026. */
    private void addNovemberData() {
        tracker.setLimit("Food", 20000);
        tracker.addExpense(14580, "Food", d(11, 3), "Groceries");
        tracker.addExpense(6200, "Transport", d(11, 5), "Bus pass");
        tracker.addExpense(4125, "Fun", d(11, 8), "Movie night");
    }

    // ---------- the menu and quitting ----------

    @Test
    void theMenuListsAllSevenOptions() {
        String out = run("7");
        assertTrue(out.contains("1) Add expense"));
        assertTrue(out.contains("2) Set category limit"));
        assertTrue(out.contains("3) Monthly report"));
        assertTrue(out.contains("4) Top 5 expenses"));
        assertTrue(out.contains("5) Search expenses"));
        assertTrue(out.contains("6) Undo last expense"));
        assertTrue(out.contains("7) Save and quit"));
    }

    @Test
    void quittingSavesTheFileAndSaysGoodbye() throws IOException {
        String out = run("7");
        assertTrue(out.contains("Goodbye"));
        assertEquals("type,amount,category,date,note", Files.readAllLines(file).get(0));
    }

    @Test
    void anInvalidMenuChoiceIsRejected() {
        String out = run("9", "abc", "", "7");
        assertTrue(out.contains("Please enter a number from 1 to 7."));
        assertTrue(out.contains("Goodbye"));
    }

    @Test
    void whenTheInputEndsTheDataIsSaved() throws IOException {
        String out = run("1", "12.00", "lunch", "Food", "", "");      // no "7": the input just stops
        assertTrue(out.contains("Input ended"));
        SpendingTracker loaded = CsvStore.load(file);
        assertEquals(1, loaded.getExpenseCount());
    }

    @Test
    void typingCancelGoesBackToTheMenu() {
        String out = run("1", "12.00", "cancel", "7");
        assertTrue(out.contains("Cancelled."));
        assertEquals(0, tracker.getExpenseCount());
        assertTrue(out.contains("Goodbye"));
    }

    @Test
    void aFailedSaveIsReportedAndTheProgramKeepsRunning() {
        file = Paths.get(System.getProperty("java.io.tmpdir"), "no-such-folder-xyz", "data.csv");
        String out = run("1", "5", "", "Fun", "", "7");
        assertTrue(out.contains("Warning: could not save"));
        assertTrue(out.contains("was NOT saved"));
        assertTrue(out.contains("could not be saved"));       // and the input then ended
    }

    // ---------- adding expenses ----------

    @Test
    void addingAnExpense() {
        String out = run("1", "18.50", "Pizza with friends", "Food", "", "2026-11-12", "7");
        assertTrue(out.contains("Added: 2026-11-12  Food  $18.50  Pizza with friends"));
        assertEquals(1, tracker.getExpenseCount());
    }

    @Test
    void badInputIsAskedAgainUntilItIsValid() {
        String out = run("1", "abc", "-5", "0", "12.00", "lunch", "Food", "", "11/12/2026", "2026-11-12", "7");
        assertTrue(out.contains("is not a valid amount"));
        assertTrue(out.contains("can't be negative"));
        assertTrue(out.contains("must be more than $0.00"));
        assertTrue(out.contains("yyyy-MM-dd"));
        assertEquals(1, tracker.getExpenseCount());
        assertEquals(1200L, tracker.getAllExpenses().get(0).getAmountCents());
        assertEquals(d(11, 12), tracker.getAllExpenses().get(0).getDate());
    }

    @Test
    void pressingEnterForTheDateUsesToday() {
        run("1", "5.00", "", "Fun", "", "7");
        assertEquals(d(11, 12), tracker.getAllExpenses().get(0).getDate());
    }

    @Test
    void aBlankCategoryIsAskedAgain() {
        String out = run("1", "5.00", "", "", "   ", "Fun", "", "7");
        assertTrue(out.contains("A category is required."));
        assertEquals("Fun", tracker.getAllExpenses().get(0).getCategory());
    }

    @Test
    void aTooLongNoteIsAskedAgain() {
        String out = run("1", "5.00", "n".repeat(101), "short note", "Fun", "", "", "7");
        assertTrue(out.contains("Notes can be at most"));
        assertEquals("short note", tracker.getAllExpenses().get(0).getNote());
    }

    @Test
    void existingCategoriesAreSuggestedAndSpellingIsMatched() {
        addNovemberData();
        String out = run("1", "5.00", "", "FOOD", "2026-11-20", "7");
        assertTrue(out.contains("Categories so far: Food, Fun, Transport"));
        assertTrue(out.contains("Added: 2026-11-20  Food  $5.00"));
    }

    // ---------- limits ----------

    @Test
    void theLimitWarningMatchesTheProposalExample() {
        addNovemberData();
        String out = run("1", "18.50", "Pizza with friends", "Food", "", "2026-11-12", "7");
        assertTrue(out.contains("Food is at $164.30 of $200.00 (82%)"));
        assertTrue(out.contains("close to your limit"));
    }

    @Test
    void goingOverTheLimitSaysByHowMuch() {
        addNovemberData();
        String out = run("1", "60", "", "Food", "2026-11-20", "7");     // 145.80 + 60.00 = 205.80
        assertTrue(out.contains("over your limit by $5.80"));
    }

    @Test
    void anExpenseWellUnderTheLimitGetsNoWarning() {
        addNovemberData();
        String out = run("1", "5.00", "", "Food", "2026-11-20", "7");   // 150.80 of 200.00
        assertTrue(out.contains("Food is at $150.80 of $200.00 (75%)"));
        assertFalse(out.contains("Heads up"));
        assertFalse(out.contains("over your limit"));
    }

    @Test
    void categoriesWithoutALimitGetNoLimitMessage() {
        String out = run("1", "5.00", "", "Fun", "", "7");
        assertFalse(out.contains(" is at "));
        assertFalse(out.contains("Heads up"));
    }

    @Test
    void settingALimit() {
        String out = run("2", "Food", "200", "7");
        assertTrue(out.contains("Limit for Food set to $200.00 per month."));
        assertEquals(20000L, tracker.getLimitCents("Food"));
    }

    @Test
    void enteringZeroRemovesALimit() {
        tracker.setLimit("Food", 20000);
        String out = run("2", "food", "0", "7");
        assertTrue(out.contains("Removed the limit for Food."));
        assertEquals(0L, tracker.getLimitCents("Food"));
    }

    @Test
    void removingALimitThatDoesNotExist() {
        String out = run("2", "Rent", "0", "7");
        assertTrue(out.contains("Rent does not have a limit to remove."));
    }

    // ---------- reports ----------

    @Test
    void theMonthlyReport() {
        addNovemberData();
        tracker.addExpense(1850, "Food", d(11, 12), "Pizza with friends");
        String out = run("3", "2026-11", "7");

        assertTrue(out.contains("Spending report for November 2026"));
        assertTrue(out.contains("$164.30"));
        assertTrue(out.contains("$267.55"));
        assertTrue(out.contains("61.4%"));
        assertTrue(out.contains("$200.00 (82%)"));
        assertTrue(out.contains("close to limit"));
        assertTrue(out.contains("Biggest category: Food, 61% of the month's spending."));
        // biggest first: Food, then Transport, then Fun
        assertTrue(out.indexOf("$164.30") < out.indexOf("$62.00"));
        assertTrue(out.indexOf("$62.00") < out.indexOf("$41.25"));
    }

    @Test
    void theReportFlagsACategoryThatIsOverItsLimit() {
        addNovemberData();
        tracker.addExpense(6000, "Food", d(11, 20), "");
        assertTrue(run("3", "2026-11", "7").contains("OVER LIMIT"));
    }

    @Test
    void theReportForAMonthWithNoExpenses() {
        addNovemberData();
        assertTrue(run("3", "2026-10", "7").contains("No expenses recorded for October 2026."));
    }

    @Test
    void pressingEnterForTheMonthUsesThisMonth() {
        addNovemberData();
        assertTrue(run("3", "", "7").contains("Spending report for November 2026"));
    }

    @Test
    void aBadMonthIsAskedAgain() {
        addNovemberData();
        String out = run("3", "nov", "2026-11", "7");
        assertTrue(out.contains("yyyy-MM"));
        assertTrue(out.contains("Spending report for November 2026"));
    }

    // ---------- top 5 ----------

    @Test
    void theTopFiveShowsOnlyTheFiveBiggest() {
        for (int i = 1; i <= 6; i++) {
            tracker.addExpense(i * 1000L, "Food", d(11, i), "n");
        }
        String out = run("4", "2026-11", "7");
        assertTrue(out.contains("Biggest expenses for November 2026:"));
        assertTrue(out.contains("1. 2026-11-06  Food  $60.00  n"));
        assertTrue(out.contains("5. 2026-11-02  Food  $20.00  n"));
        assertFalse(out.contains("6. 2026"));
        assertFalse(out.contains("$10.00"));              // the smallest was left out
    }

    @Test
    void theTopFiveForAMonthWithNoExpenses() {
        assertTrue(run("4", "2026-11", "7").contains("No expenses recorded for November 2026."));
    }

    // ---------- search ----------

    @Test
    void searchingByDatesAndCategory() {
        addNovemberData();
        tracker.addExpense(1850, "Food", d(11, 12), "Pizza with friends");
        String out = run("5", "2026-11-01", "2026-11-30", "food", "7");
        assertTrue(out.contains("2 expenses found, totalling $164.30:"));
        assertTrue(out.contains("Groceries"));
        assertTrue(out.contains("Pizza with friends"));
        assertFalse(out.contains("Bus pass"));
    }

    @Test
    void searchingWithNoFiltersShowsEverything() {
        addNovemberData();
        tracker.addExpense(1850, "Food", d(11, 12), "Pizza with friends");
        assertTrue(run("5", "", "", "", "7").contains("4 expenses found"));
    }

    @Test
    void aSingleResultIsNotPlural() {
        addNovemberData();
        assertTrue(run("5", "", "", "transport", "7").contains("1 expense found, totalling $62.00:"));
    }

    @Test
    void searchingWhenNothingMatches() {
        addNovemberData();
        assertTrue(run("5", "", "", "Rent", "7").contains("No expenses match that search."));
    }

    @Test
    void aStartDateAfterTheEndDateIsExplained() {
        addNovemberData();
        assertTrue(run("5", "2026-11-30", "2026-11-01", "7").contains("The start date is after the end date."));
    }

    // ---------- undo ----------

    @Test
    void undoRemovesTheLastExpenseAndTheSavedFileAgrees() throws IOException {
        String out = run("1", "18.50", "Pizza", "Food", "", "2026-11-12", "6", "7");
        assertTrue(out.contains("Removed: 2026-11-12  Food  $18.50  Pizza"));
        assertEquals(0, tracker.getExpenseCount());
        List<String> lines = Files.readAllLines(file);
        for (String line : lines) {
            assertFalse(line.startsWith("EXPENSE"));
        }
    }

    @Test
    void undoWithNothingToUndo() {
        assertTrue(run("6", "7").contains("Nothing to undo."));
    }

    // ---------- saving ----------

    @Test
    void changesAreSavedAndCanBeLoadedAgain() throws IOException {
        run("2", "Food", "200", "1", "18.50", "Pizza with friends", "Food", "", "2026-11-12", "7");
        SpendingTracker loaded = CsvStore.load(file);
        assertEquals(1, loaded.getExpenseCount());
        assertEquals(20000L, loaded.getLimitCents("Food"));
        assertEquals("Pizza with friends", loaded.getAllExpenses().get(0).getNote());
    }

    // ---------- category suggestions ----------

    @Test
    void theClassifierSuggestsACategoryFromTheNote() {
        String out = run("1", "9.00", "Netflix", "", "", "7");     // Enter accepts the suggestion, Enter again = today
        assertTrue(out.contains("Category (press Enter for Entertainment): "));
        assertEquals("Entertainment", tracker.getAllExpenses().get(0).getCategory());
    }

    @Test
    void typingADifferentCategoryOverridesTheSuggestion() {
        run("1", "9.00", "Netflix", "Fun", "", "", "7");           // "" skips the "remember a word" question
        assertEquals("Fun", tracker.getAllExpenses().get(0).getCategory());
    }

    @Test
    void withNoGuessTheUserTypesTheCategoryLikeBefore() {
        String out = run("1", "9.00", "zzz", "Misc", "", "", "7");
        assertTrue(out.contains("Category: "));
        assertEquals("Misc", tracker.getAllExpenses().get(0).getCategory());
    }

    @Test
    void aCorrectionCanTeachTheClassifierAWord() {
        String out = run("1", "20.00", "Sushi night", "Dining out", "sushi", "", "7");
        assertTrue(out.contains("Next time \"sushi\" will suggest Dining out."));

        // A second expense with the same word now gets the suggestion.
        out = run("1", "15.00", "sushi lunch", "", "", "7");
        assertTrue(out.contains("Category (press Enter for Dining out): "));
        assertEquals("Dining out", tracker.getAllExpenses().get(1).getCategory());
    }

    @Test
    void whatTheClassifierLearnedIsStillThereNextSession() {
        run("1", "20.00", "Sushi night", "Dining out", "sushi", "", "7");

        // A brand new app (like starting the program again) reads categories.txt and keywords.txt.
        String out = run("1", "15.00", "sushi", "", "", "7");
        assertTrue(out.contains("Enter for Dining out"));
    }

    @Test
    void skippingTheLearnQuestionTeachesNothing() {
        run("1", "20.00", "Sushi night", "Dining out", "", "", "7");
        String out = run("1", "15.00", "sushi", "Dining out", "", "", "7");
        assertFalse(out.contains("Enter for Dining out"));
    }

    @Test
    void aWordWithAnEqualsSignIsNotRemembered() {
        String out = run("1", "20.00", "Sushi night", "Dining out", "a=b", "", "7");
        assertTrue(out.contains("could not remember that word"));
    }
}
