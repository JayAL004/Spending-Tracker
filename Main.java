package spendingtracker;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.util.Scanner;

/**
 * Starts the program.
 *
 * Usage: run Main with no arguments to use expenses.csv in the current folder, or pass a file name:
 * <pre>
 *     java -cp out spendingtracker.Main sample-data/demo.csv
 * </pre>
 */
public class Main {
    public static void main(String[] args) {
        Path dataFile = Paths.get(args.length > 0 ? args[0] : "expenses.csv");

        SpendingTracker tracker;
        try {
            tracker = CsvStore.load(dataFile);
        } catch (IOException e) {
            System.out.println("Could not read " + dataFile + ": " + e.getMessage());
            System.out.println("Fix or rename the file and run the program again. Nothing was changed.");
            return;
        }

        ConsoleApp app = new ConsoleApp(tracker, dataFile, new Scanner(System.in), System.out, Clock.systemDefaultZone());
        app.run();
    }
}
