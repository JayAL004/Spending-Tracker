package spendingtracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvStoreTest {
    private static final String HEADER = "type,amount,category,date,note";

    private static Path tempFile() throws IOException {
        Path file = Files.createTempFile("spending-test", ".csv");
        file.toFile().deleteOnExit();
        return file;
    }

    private static void write(Path file, String... lines) throws IOException {
        Files.write(file, Arrays.asList(lines), StandardCharsets.UTF_8);
    }

    private static SpendingTracker sampleTracker() {
        SpendingTracker tracker = new SpendingTracker();
        tracker.setLimit("Food", 20000);
        tracker.setLimit("Fun", 5000);
        tracker.addExpense(1850, "Food", LocalDate.of(2026, 11, 12), "Pizza with friends");
        tracker.addExpense(6200, "Transport", LocalDate.of(2026, 11, 5), "Bus pass, monthly");
        tracker.addExpense(4125, "Fun", LocalDate.of(2026, 11, 8), "Movie \"Dune\" night");
        tracker.addExpense(999, "Food", LocalDate.of(2026, 12, 1), "");
        tracker.addExpense(450, "Food", LocalDate.of(2026, 11, 2), "Caf\u00e9 au lait");
        return tracker;
    }

    // ---------- the CSV helpers ----------

    @Test
    void escapeLeavesPlainTextAlone() {
        assertEquals("plain", CsvStore.escape("plain"));
        assertEquals("", CsvStore.escape(""));
    }

    @Test
    void escapeQuotesFieldsWithCommasOrQuotes() {
        assertEquals("\"a,b\"", CsvStore.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvStore.escape("say \"hi\""));
    }

    @Test
    void parseLineSplitsOnCommas() {
        assertEquals(List.of("a", "b", "c"), CsvStore.parseLine("a,b,c"));
        assertEquals(List.of("", "", ""), CsvStore.parseLine(",,"));
        assertEquals(List.of("only"), CsvStore.parseLine("only"));
    }

    @Test
    void parseLineUnderstandsQuotedFields() {
        assertEquals(List.of("a,b", "c"), CsvStore.parseLine("\"a,b\",c"));
        assertEquals(List.of("say \"hi\"", "x"), CsvStore.parseLine("\"say \"\"hi\"\"\",x"));
    }

    @Test
    void parseLineRejectsAnUnclosedQuote() {
        assertThrows(IllegalArgumentException.class, () -> CsvStore.parseLine("\"never closed,x"));
    }

    @Test
    void escapeThenParseGivesBackTheOriginal() {
        String[] tricky = {"plain", "a,b", "\"q\"", "comma, and \"quote\"", ",", "\"", "", "x,,y"};
        for (String text : tricky) {
            List<String> fields = CsvStore.parseLine(CsvStore.escape(text) + "," + CsvStore.escape(text));
            assertEquals(Arrays.asList(text, text), fields);
        }
    }

    // ---------- saving and loading ----------

    @Test
    void savingThenLoadingGivesTheSameData() throws IOException {
        SpendingTracker original = sampleTracker();
        Path file = tempFile();
        CsvStore.save(original, file);
        SpendingTracker loaded = CsvStore.load(file);

        assertEquals(original.getAllExpenses(), loaded.getAllExpenses());
        assertEquals(original.getLimits(), loaded.getLimits());
        assertEquals(original.getCategories(), loaded.getCategories());
        assertEquals(original.totalForMonth(YearMonth.of(2026, 11)), loaded.totalForMonth(YearMonth.of(2026, 11)));
        assertEquals(original.totalForMonth(YearMonth.of(2026, 12)), loaded.totalForMonth(YearMonth.of(2026, 12)));
    }

    @Test
    void theSavedFileHasTheExpectedFormat() throws IOException {
        Path file = tempFile();
        CsvStore.save(sampleTracker(), file);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);

        assertEquals(HEADER, lines.get(0));
        assertTrue(lines.contains("LIMIT,200.00,Food,,"));
        assertTrue(lines.contains("LIMIT,50.00,Fun,,"));
        assertTrue(lines.contains("EXPENSE,18.50,Food,2026-11-12,Pizza with friends"));
        assertTrue(lines.contains("EXPENSE,62.00,Transport,2026-11-05,\"Bus pass, monthly\""));
        assertTrue(lines.contains("EXPENSE,41.25,Fun,2026-11-08,\"Movie \"\"Dune\"\" night\""));
        assertTrue(lines.contains("EXPENSE,9.99,Food,2026-12-01,"));
        assertEquals(1 + 2 + 5, lines.size());     // header + 2 limits + 5 expenses
    }

    @Test
    void savingTwiceOverwritesAndLeavesNoTemporaryFile() throws IOException {
        Path file = tempFile();
        SpendingTracker tracker = sampleTracker();
        CsvStore.save(tracker, file);
        tracker.addExpense(100, "Food", LocalDate.of(2026, 11, 20), "");
        CsvStore.save(tracker, file);

        assertEquals(6, CsvStore.load(file).getExpenseCount());
        assertFalse(Files.exists(file.resolveSibling(file.getFileName() + ".tmp")));
    }

    @Test
    void savingToAFolderThatDoesNotExistFails() {
        Path bad = Paths.get(System.getProperty("java.io.tmpdir"), "no-such-folder-xyz", "data.csv");
        assertThrows(IOException.class, () -> CsvStore.save(new SpendingTracker(), bad));
    }

    @Test
    void anEmptyTrackerRoundTrips() throws IOException {
        Path file = tempFile();
        CsvStore.save(new SpendingTracker(), file);
        assertEquals(0, CsvStore.load(file).getExpenseCount());
        assertEquals(List.of(HEADER), Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test
    void loadingAMissingFileGivesAnEmptyTracker() throws IOException {
        Path file = tempFile();
        Files.delete(file);
        SpendingTracker tracker = CsvStore.load(file);
        assertEquals(0, tracker.getExpenseCount());
        assertTrue(tracker.getLimits().isEmpty());
    }

    @Test
    void loadingAnEmptyFileGivesAnEmptyTracker() throws IOException {
        assertEquals(0, CsvStore.load(tempFile()).getExpenseCount());
    }

    @Test
    void loadingClearsTheUndoHistory() throws IOException {
        Path file = tempFile();
        CsvStore.save(sampleTracker(), file);
        SpendingTracker loaded = CsvStore.load(file);
        assertNull(loaded.undoLast());                 // loaded expenses can't be undone
        assertEquals(5, loaded.getExpenseCount());
    }

    @Test
    void aLoadedTrackerKeepsWorking() throws IOException {
        Path file = tempFile();
        CsvStore.save(sampleTracker(), file);
        SpendingTracker loaded = CsvStore.load(file);
        loaded.addExpense(777, "Food", LocalDate.of(2026, 11, 20), "new");
        assertEquals(777L, loaded.undoLast().getAmountCents());
    }

    @Test
    void blankLinesAndWindowsLineEndingsAreFine() throws IOException {
        Path file = tempFile();
        String text = HEADER + "\r\n\r\nEXPENSE,5.00,Food,2026-11-12,hi\r\n\r\n";
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        SpendingTracker tracker = CsvStore.load(file);
        assertEquals(1, tracker.getExpenseCount());
        assertEquals("hi", tracker.getAllExpenses().get(0).getNote());
    }

    @Test
    void anExcelByteOrderMarkIsIgnored() throws IOException {
        Path file = tempFile();
        String text = "\uFEFF" + HEADER + "\nEXPENSE,5.00,Food,2026-11-12,hi\n";
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, CsvStore.load(file).getExpenseCount());
    }

    @Test
    void differentSpellingsOfACategoryMergeWhenLoading() throws IOException {
        Path file = tempFile();
        write(file, HEADER, "EXPENSE,1.00,Food,2026-11-12,", "EXPENSE,2.00,food,2026-11-13,");
        SpendingTracker tracker = CsvStore.load(file);
        assertEquals(List.of("Food"), tracker.getCategories());
        assertEquals(300L, tracker.totalForMonth(YearMonth.of(2026, 11)));
    }

    // ---------- bad files: each error says which line is wrong ----------

    private static String loadError(String... lines) throws IOException {
        Path file = tempFile();
        write(file, lines);
        IOException e = assertThrows(IOException.class, () -> CsvStore.load(file));
        return e.getMessage();
    }

    @Test
    void aWrongHeaderIsReported() throws IOException {
        assertTrue(loadError("oops").contains("Line 1"));
        assertTrue(loadError("type,amount,category").contains("header"));
    }

    @Test
    void aBadAmountIsReportedWithItsLineNumber() throws IOException {
        String message = loadError(HEADER, "EXPENSE,5.00,Food,2026-11-12,ok", "EXPENSE,abc,Food,2026-11-12,bad");
        assertTrue(message.contains("Line 3"));
        assertTrue(message.contains("not a valid amount"));
    }

    @Test
    void aNegativeOrZeroExpenseIsRejected() throws IOException {
        assertTrue(loadError(HEADER, "EXPENSE,-5.00,Food,2026-11-12,x").contains("Line 2"));
        assertTrue(loadError(HEADER, "EXPENSE,0.00,Food,2026-11-12,x").contains("Line 2"));
    }

    @Test
    void aZeroLimitIsRejected() throws IOException {
        assertTrue(loadError(HEADER, "LIMIT,0.00,Food,,").contains("Line 2"));
    }

    @Test
    void aBadDateIsReported() throws IOException {
        String message = loadError(HEADER, "EXPENSE,5.00,Food,2026-13-45,x");
        assertTrue(message.contains("Line 2"));
        assertTrue(message.contains("bad date"));
    }

    @Test
    void aMissingDateOnAnExpenseIsReported() throws IOException {
        assertTrue(loadError(HEADER, "EXPENSE,5.00,Food,,x").contains("bad date"));
    }

    @Test
    void theWrongNumberOfFieldsIsReported() throws IOException {
        assertTrue(loadError(HEADER, "EXPENSE,5.00,Food").contains("expected 5 fields"));
        assertTrue(loadError(HEADER, "EXPENSE,5.00,Food,2026-11-12,a,b").contains("expected 5 fields"));
    }

    @Test
    void anUnknownTypeIsReported() throws IOException {
        assertTrue(loadError(HEADER, "SPEND,5.00,Food,2026-11-12,").contains("unknown type"));
    }

    @Test
    void aBlankCategoryIsReported() throws IOException {
        assertTrue(loadError(HEADER, "EXPENSE,5.00,,2026-11-12,").contains("Line 2"));
    }

    @Test
    void anUnclosedQuoteIsReported() throws IOException {
        assertTrue(loadError(HEADER, "EXPENSE,5.00,Food,2026-11-12,\"oops").contains("never closed"));
    }

    @Test
    void textThatIsNotUtf8IsReported() throws IOException {
        Path file = tempFile();
        byte[] bytes = (HEADER + "\n").getBytes(StandardCharsets.UTF_8);
        byte[] bad = Arrays.copyOf(bytes, bytes.length + 2);
        bad[bytes.length] = (byte) 0xFF;
        bad[bytes.length + 1] = (byte) 0xFE;
        Files.write(file, bad);
        IOException e = assertThrows(IOException.class, () -> CsvStore.load(file));
        assertTrue(e.getMessage().contains("UTF-8"));
    }
}
