package spendingtracker;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Saves and loads a SpendingTracker as a CSV file you can also open in Excel.
 *
 * <pre>
 * type,amount,category,date,note
 * LIMIT,200.00,Food,,
 * EXPENSE,18.50,Food,2026-11-12,Pizza with friends
 * </pre>
 */
public final class CsvStore {
    static final String HEADER = "type,amount,category,date,note";

    private CsvStore() {
    }

    /** Writes the tracker to a file. The file is written to a temporary file first so a crash can't leave half a file. */
    public static void save(SpendingTracker tracker, Path file) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (Map.Entry<String, Long> limit : tracker.getLimits().entrySet()) {
            lines.add(String.join(",", "LIMIT", MoneyUtil.plain(limit.getValue()), escape(limit.getKey()), "", ""));
        }
        for (Expense e : tracker.getAllExpenses()) {
            lines.add(String.join(",", "EXPENSE", MoneyUtil.plain(e.getAmountCents()), escape(e.getCategory()),
                    e.getDate().toString(), escape(e.getNote())));
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Reads a tracker from a file. If the file does not exist yet, an empty tracker is returned.
     *
     * @throws IOException if the file can't be read or a line is not valid (the message says which line)
     */
    public static SpendingTracker load(Path file) throws IOException {
        SpendingTracker tracker = new SpendingTracker();
        if (!Files.exists(file)) {
            return tracker;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException e) {
            throw new IOException("The file is not valid UTF-8 text.");
        }

        boolean sawHeader = false;
        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);              // Excel adds an invisible marker at the start
            }
            if (line.isBlank()) {
                continue;
            }
            if (!sawHeader) {
                if (!line.trim().equalsIgnoreCase(HEADER)) {
                    throw new IOException("Line " + lineNumber + ": expected the header \"" + HEADER + "\".");
                }
                sawHeader = true;
                continue;
            }
            try {
                applyLine(tracker, line);
            } catch (IllegalArgumentException e) {
                throw new IOException("Line " + lineNumber + ": " + e.getMessage());
            }
        }
        tracker.clearUndoHistory();
        return tracker;
    }

    private static void applyLine(SpendingTracker tracker, String line) {
        List<String> fields = parseLine(line);
        if (fields.size() != 5) {
            throw new IllegalArgumentException("expected 5 fields but found " + fields.size());
        }
        String type = fields.get(0).trim().toUpperCase();
        long cents = MoneyUtil.parse(fields.get(1));
        String category = fields.get(2);
        switch (type) {
            case "LIMIT":
                tracker.setLimit(category, cents);
                break;
            case "EXPENSE":
                tracker.addExpense(cents, category, parseDate(fields.get(3)), fields.get(4));
                break;
            default:
                throw new IllegalArgumentException("unknown type \"" + fields.get(0) + "\"");
        }
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad date \"" + text + "\" (use yyyy-MM-dd)");
        }
    }

    /** Wraps a field in quotes if it contains a comma or quote, doubling any quotes inside. */
    static String escape(String field) {
        if (field.contains(",") || field.contains("\"") || !field.equals(field.trim())) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }

    /** Splits one line of CSV into fields, understanding quoted fields. */
    static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');           // "" inside quotes is one quote character
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("a quoted field was never closed");
        }
        fields.add(current.toString());
        return fields;
    }
}
