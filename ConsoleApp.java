package spendingtracker;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * The text menu. It reads from a Scanner and prints to a PrintStream (instead of using
 * System.in and System.out directly) so the tests can type for the user and read the output.
 *
 * Every change is saved to the data file right away, so nothing is lost if the program closes.
 */
public class ConsoleApp {
    private static final int TOP_COUNT = 5;

    /** Thrown when the user types "cancel" at a prompt. */
    private static final class CancelException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    /** Thrown when there is no more input (for example Ctrl+D or the end of a test script). */
    private static final class EndOfInputException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private final SpendingTracker tracker;
    private final Path dataFile;
    private final Scanner in;
    private final PrintStream out;
    private final Clock clock;
    private final CategoryClassifier classifier;

    public ConsoleApp(SpendingTracker tracker, Path dataFile, Scanner in, PrintStream out, Clock clock) {
        this.tracker = tracker;
        this.dataFile = dataFile;
        this.in = in;
        this.out = out;
        this.clock = clock;
        // The classifier keeps its two files (categories.txt and keywords.txt) in the same folder as the expenses file.
        this.classifier = new CategoryClassifier(
                dataFile.resolveSibling("categories.txt").toString(),
                dataFile.resolveSibling("keywords.txt").toString());
    }

    /** Runs the menu until the user quits or the input ends. */
    public void run() {
        out.println("Where'd My Money Go? - spending tracker");
        out.println("Tip: type cancel at any prompt to go back to the menu.");
        try {
            while (true) {
                try {
                    printMenu();
                    String choice = ask("Choose an option (1-7): ");
                    switch (choice) {
                        case "1":
                            addExpense();
                            break;
                        case "2":
                            setLimit();
                            break;
                        case "3":
                            printReport();
                            break;
                        case "4":
                            printTopExpenses();
                            break;
                        case "5":
                            searchExpenses();
                            break;
                        case "6":
                            undoLast();
                            break;
                        case "7":
                            if (save()) {
                                out.println("Saved " + tracker.getExpenseCount() + " expense(s) to " + dataFile + ". Goodbye!");
                                return;
                            }
                            out.println("Your data was NOT saved, so the program is still running. "
                                    + "Fix the problem and choose 7 again.");
                            break;
                        default:
                            out.println("Please enter a number from 1 to 7.");
                    }
                } catch (CancelException e) {
                    out.println("Cancelled.");
                }
            }
        } catch (EndOfInputException e) {
            out.println();
            if (save()) {
                out.println("Input ended. Your data was saved. Goodbye!");
            } else {
                out.println("Input ended. Goodbye (your data could not be saved).");
            }
        }
    }

    private void printMenu() {
        out.println();
        out.println("--- Menu ---");
        out.println("1) Add expense");
        out.println("2) Set category limit");
        out.println("3) Monthly report");
        out.println("4) Top " + TOP_COUNT + " expenses");
        out.println("5) Search expenses");
        out.println("6) Undo last expense");
        out.println("7) Save and quit");
    }

    // ---------------------------------------------------------------
    // Menu options
    // ---------------------------------------------------------------

    private void addExpense() {
        long cents = askAmount("Amount (for example 18.50): ", false);
        // The note comes before the category, because the classifier reads the note to guess the category.
        String note = askNote("What was it for? (a note like pizza or uber, optional): ");
        String category = askCategoryWithSuggestion(note);
        LocalDate date = askDate("Date (yyyy-MM-dd, or press Enter for today): ");

        SpendingTracker.AddResult result;
        try {
            result = tracker.addExpense(cents, category, date, note);
        } catch (IllegalArgumentException e) {
            out.println("Could not add the expense: " + e.getMessage());
            return;
        }
        out.println("Added: " + result.getExpense());
        printLimitFeedback(result);
        save();
    }

    private void printLimitFeedback(SpendingTracker.AddResult result) {
        if (result.getStatus() == SpendingTracker.LimitStatus.NO_LIMIT) {
            return;
        }
        long spent = result.getMonthSpentCents();
        long limit = result.getLimitCents();
        String line = result.getExpense().getCategory() + " is at " + MoneyUtil.format(spent) + " of "
                + MoneyUtil.format(limit) + " (" + MoneyUtil.percentOf(spent, limit) + "%) for "
                + monthLabel(YearMonth.from(result.getExpense().getDate())) + ".";
        if (result.getStatus() == SpendingTracker.LimitStatus.NEAR) {
            line += " Heads up, you're close to your limit.";
        } else if (result.getStatus() == SpendingTracker.LimitStatus.OVER) {
            line += " You're over your limit by " + MoneyUtil.format(spent - limit) + ".";
        }
        out.println(line);
    }

    private void setLimit() {
        String category = askCategory();
        long cents = askAmount("Monthly limit (enter 0 to remove the limit): ", true);
        String name = tracker.canonicalCategory(category);
        if (cents == 0) {
            if (tracker.removeLimit(category)) {
                out.println("Removed the limit for " + name + ".");
            } else {
                out.println(name + " does not have a limit to remove.");
            }
        } else {
            try {
                tracker.setLimit(category, cents);
                out.println("Limit for " + name + " set to " + MoneyUtil.format(cents) + " per month.");
            } catch (IllegalArgumentException e) {
                out.println("Could not set the limit: " + e.getMessage());
                return;
            }
        }
        save();
    }

    private void printReport() {
        YearMonth month = askMonth("Month (yyyy-MM, or press Enter for this month): ");
        List<SpendingTracker.CategoryTotal> rows = tracker.monthlyReport(month);
        if (rows.isEmpty()) {
            out.println("No expenses recorded for " + monthLabel(month) + ".");
            return;
        }
        long total = tracker.totalForMonth(month);

        int nameWidth = "Category".length();
        for (SpendingTracker.CategoryTotal row : rows) {
            nameWidth = Math.max(nameWidth, row.getCategory().length());
        }
        String format = "%-" + nameWidth + "s  %12s  %7s  %s";

        out.println();
        out.println("Spending report for " + monthLabel(month));
        out.println(String.format(Locale.US, format, "Category", "Spent", "Share", "Limit").trim());
        for (SpendingTracker.CategoryTotal row : rows) {
            String share = String.format(Locale.US, "%.1f%%", row.getCents() * 100.0 / total);
            out.println(String.format(Locale.US, format, row.getCategory(), MoneyUtil.format(row.getCents()),
                    share, limitColumn(row, month)).stripTrailing());
        }
        out.println(String.format(Locale.US, "%-" + nameWidth + "s  %12s", "Total", MoneyUtil.format(total)));

        SpendingTracker.CategoryTotal biggest = rows.get(0);
        out.println("Biggest category: " + biggest.getCategory() + ", "
                + MoneyUtil.percentOf(biggest.getCents(), total) + "% of the month's spending.");
    }

    private String limitColumn(SpendingTracker.CategoryTotal row, YearMonth month) {
        long limit = tracker.getLimitCents(row.getCategory());
        if (limit == 0) {
            return "-";
        }
        String text = MoneyUtil.format(limit) + " (" + MoneyUtil.percentOf(row.getCents(), limit) + "%)";
        SpendingTracker.LimitStatus status = tracker.limitStatus(row.getCategory(), month);
        if (status == SpendingTracker.LimitStatus.OVER) {
            return text + "  OVER LIMIT";
        }
        if (status == SpendingTracker.LimitStatus.NEAR) {
            return text + "  close to limit";
        }
        return text;
    }

    private void printTopExpenses() {
        YearMonth month = askMonth("Month (yyyy-MM, or press Enter for this month): ");
        List<Expense> top = tracker.topExpenses(month, TOP_COUNT);
        if (top.isEmpty()) {
            out.println("No expenses recorded for " + monthLabel(month) + ".");
            return;
        }
        out.println();
        out.println("Biggest expenses for " + monthLabel(month) + ":");
        for (int i = 0; i < top.size(); i++) {
            out.println((i + 1) + ". " + top.get(i));
        }
    }

    private void searchExpenses() {
        LocalDate from = askOptionalDate("Start date (yyyy-MM-dd, or press Enter for no start): ");
        LocalDate to = askOptionalDate("End date (yyyy-MM-dd, or press Enter for no end): ");
        if (from != null && to != null && from.isAfter(to)) {
            out.println("The start date is after the end date.");
            return;
        }
        String category = ask("Category (or press Enter for all): ");

        List<Expense> found;
        try {
            found = tracker.search(from, to, category.isEmpty() ? null : category);
        } catch (IllegalArgumentException e) {
            out.println(e.getMessage());
            return;
        }
        if (found.isEmpty()) {
            out.println("No expenses match that search.");
            return;
        }
        long total = 0;
        for (Expense e : found) {
            total += e.getAmountCents();
        }
        out.println();
        out.println(found.size() + (found.size() == 1 ? " expense found" : " expenses found")
                + ", totalling " + MoneyUtil.format(total) + ":");
        for (Expense e : found) {
            out.println("  " + e);
        }
    }

    private void undoLast() {
        Expense removed = tracker.undoLast();
        if (removed == null) {
            out.println("Nothing to undo.");
            return;
        }
        out.println("Removed: " + removed);
        save();
    }

    // ---------------------------------------------------------------
    // Asking for input (each one keeps asking until the answer is valid)
    // ---------------------------------------------------------------

    private String ask(String prompt) {
        out.print(prompt);
        out.flush();
        if (!in.hasNextLine()) {
            throw new EndOfInputException();
        }
        String line = in.nextLine().trim();
        if (line.equalsIgnoreCase("cancel")) {
            throw new CancelException();
        }
        return line;
    }

    private long askAmount(String prompt, boolean allowZero) {
        while (true) {
            try {
                long cents = MoneyUtil.parse(ask(prompt));
                if (cents == 0 && !allowZero) {
                    out.println("The amount must be more than $0.00.");
                    continue;
                }
                return cents;
            } catch (IllegalArgumentException e) {
                out.println(e.getMessage());
            }
        }
    }

    private String askCategory() {
        List<String> existing = tracker.getCategories();
        if (!existing.isEmpty()) {
            out.println("Categories so far: " + String.join(", ", existing));
        }
        while (true) {
            String text = ask("Category: ");
            try {
                Expense.cleanCategory(text);
                return text;
            } catch (IllegalArgumentException e) {
                out.println(e.getMessage());
            }
        }
    }

    /**
     * Asks for the category. If the classifier can guess one from the note, pressing Enter accepts the guess.
     * If the user types a different category, we offer to teach the classifier a keyword for next time.
     */
    private String askCategoryWithSuggestion(String note) {
        String suggestion = classifier.classify(note);
        boolean hasSuggestion = !suggestion.equals("Unknown");

        List<String> existing = tracker.getCategories();
        if (!existing.isEmpty()) {
            out.println("Categories so far: " + String.join(", ", existing));
        }

        String chosen;
        while (true) {
            String prompt = hasSuggestion ? "Category (press Enter for " + suggestion + "): " : "Category: ";
            String text = ask(prompt);
            if (text.isEmpty() && hasSuggestion) {
                return suggestion;              // accepted the suggestion, nothing to learn
            }
            try {
                chosen = Expense.cleanCategory(text);
                break;
            } catch (IllegalArgumentException e) {
                out.println(e.getMessage());
            }
        }

        if (!chosen.equalsIgnoreCase(suggestion) && !note.isEmpty()) {
            teachClassifier(note, chosen);
        }
        return chosen;
    }

    /** Lets the user pick a word from the note and remember it for the chosen category. */
    private void teachClassifier(String note, String category) {
        String word = ask("Want me to remember a word from the note for " + category
                + " next time? Type it, or press Enter to skip: ");
        if (word.isEmpty()) {
            return;
        }
        classifier.addCategory(category);       // does nothing if the classifier already has it
        if (classifier.addKeyword(word, category)) {
            out.println("Got it. Next time \"" + word.toLowerCase() + "\" will suggest " + category + ".");
        } else {
            out.println("Sorry, I could not remember that word.");
        }
    }

    private String askNote(String prompt) {
        while (true) {
            String text = ask(prompt);
            try {
                return Expense.cleanNote(text);
            } catch (IllegalArgumentException e) {
                out.println(e.getMessage());
            }
        }
    }

    /** Asks for a date. Pressing Enter means today. */
    private LocalDate askDate(String prompt) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                return LocalDate.now(clock);
            }
            try {
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                out.println("Please use the format yyyy-MM-dd, like 2026-11-12.");
            }
        }
    }

    /** Asks for a date. Pressing Enter means "no date" (null). */
    private LocalDate askOptionalDate(String prompt) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                out.println("Please use the format yyyy-MM-dd, like 2026-11-12.");
            }
        }
    }

    /** Asks for a month. Pressing Enter means the current month. */
    private YearMonth askMonth(String prompt) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                return YearMonth.now(clock);
            }
            try {
                return YearMonth.parse(text);
            } catch (DateTimeParseException e) {
                out.println("Please use the format yyyy-MM, like 2026-11.");
            }
        }
    }

    private static String monthLabel(YearMonth month) {
        return month.getMonth().getDisplayName(TextStyle.FULL, Locale.US) + " " + month.getYear();
    }

    /** Saves to the data file. Returns false (after printing a warning) if that fails. */
    private boolean save() {
        try {
            CsvStore.save(tracker, dataFile);
            return true;
        } catch (IOException e) {
            out.println("Warning: could not save to " + dataFile + " (" + e.getMessage() + ").");
            return false;
        }
    }
}
