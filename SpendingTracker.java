package spendingtracker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Collections;
import java.util.NavigableMap;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.time.LocalDate;
import java.time.YearMonth;


public class SpendingTracker {
    //Stores all recorded expenses
    private final ArrayList<Expense> expenses;

    //Stores monthly limists for each category
    private final HashMap<String, Long> limits;

    //Stores consistent category names
    private final HashMap<String, String> categories;

    //Organizes expense by date
    private final TreeMap<LocalDate, ArrayList<Expense>> expensesByDate;

    //Stack used to undo recently added expenses
    private final ArrayDeque<Expense> undoStack;

    //Initialize spending tracker
    public SpendingTracker() {
        expenses = new ArrayList<>();
        limits = new HashMap<>();
        categories = new HashMap<>();
        expensesByDate = new TreeMap<>();
        undoStack = new ArrayDeque<>();
    }
    //Return number of recorded expenses
    public int getExpenseCount() {
        return expenses.size();
    }
    //Return copy of all recorded expenses
    public List<Expense> getAllExpenses() {
        return new ArrayList<>(expenses);
    }
    public String canonicalCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new IllegalArgumentException("A category is required.");
        }
        category = category.trim();
        String key = category.toLowerCase(Locale.ROOT);

        return categories.getOrDefault(key, category);
    }
    //Register a category while preserving original spelling
    private String registerCategory(String category) {
        String name = canonicalCategory(category);
        String key = name.toLowerCase(Locale.ROOT);

        categories.putIfAbsent(key, name);

        return categories.get(key);
    }
    //Return all registered categories in alphebetical order
    public List<String> getCategories() {
        ArrayList<String> result = new ArrayList<>(categories.values());

        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);

        return result;
    }
    //Set monthly spending limit for a category
    public void setLimit(String category, long cents) {
        if (cents <= 0) {
            throw new IllegalArgumentException("Limit must be greater than zero.");

        }
        String name = registerCategory(category);
        String key = name.toLowerCase(Locale.ROOT);

        limits.put(key, cents);
    }
    //Remove monthly spending limit for a category
    public boolean removeLimit(String category) {
        String name = canonicalCategory(category);
        String key = name.toLowerCase(Locale.ROOT);

        return limits.remove(key) != null;
    }
    public long getLimitCents(String category) {
        String name = canonicalCategory(category);
        String key = name.toLowerCase(Locale.ROOT);

        return limits.getOrDefault(key, 0L);
    }
    //Calculate total spending for a specific month
    public long totalForMonth(YearMonth month) {
        long total = 0;

        for (Expense expense : expenses) {
            if(YearMonth.from(expense.getDate()).equals(month)) {
                total += expense.getAmountCents();
            }
        }
        return total;
    }
    //Calculate monthly spending for a specific category
    public long totalForCategory(String category, YearMonth month) {
        String name = canonicalCategory(category);
        long total = 0;

        for (Expense expense : expenses) {
            if (expense.getCategory().equalsIgnoreCase(name) && YearMonth.from(expense.getDate()).equals(month)) {
                total += expense.getAmountCents();
            }
        }
        return total;
    }
    //Possible spending limits statuses
    public enum LimitStatus {
        NO_LIMIT,
        UNDER,
        NEAR,
        OVER
    }
    //Determine spending status for a category
    public LimitStatus limitStatus(String category, YearMonth month) {
        long limit = getLimitCents(category);

        if (limit == 0) {
            return LimitStatus.NO_LIMIT;
        }
        long spent = totalForCategory(category, month);

        if (spent > limit) {
            return LimitStatus.OVER;
        }
        if (spent >= limit * 0.80) {
            return LimitStatus.NEAR;
        }
        return LimitStatus.UNDER;
    }
    //Stores result of adding an expense
    public static class AddResult {
        private final Expense expense;
        private final LimitStatus status;
        private final long monthSpentCents;
        private final long limitCents;

        public AddResult(Expense expense, LimitStatus status, long monthSpentCents, long limitCents) {
            this.expense = expense;
            this.status = status;
            this.monthSpentCents = monthSpentCents;
            this.limitCents = limitCents;
        }
        public Expense getExpense() {
            return expense;
        }
        public LimitStatus getStatus() {
            return status;
        }
        public long getMonthSpentCents() {
            return monthSpentCents;
        }
        public long getLimitCents() {
            return limitCents;
        }
    }
    //Add a new expense to the spending tracker
    public AddResult addExpense(long cents, String category, LocalDate date, String note) {

        if (cents <= 0) {
            throw new IllegalArgumentException("Expense amount must be greater than 0");
        }
        if (date == null) {
            throw new IllegalArgumentException("A date is required.");
        }
        //Get consistent category name
        String name = canonicalCategory(category);

        //Create a new expense 
        Expense expense = new Expense(cents, name, date, note);

        //Register category
        registerCategory(name);

        //Add expense to purchase history
        expenses.add(expense);

        //Organize expense by date
        expensesByDate.putIfAbsent(date, new ArrayList<>());
        expensesByDate.get(date).add(expense);

        //Add expense to undo stack
        undoStack.push(expense);

        //Calculate monthly spending and limit status
        YearMonth month = YearMonth.from(date);
        long spent = totalForCategory(name, month);
        long limit = getLimitCents(name);
        LimitStatus status = limitStatus(name, month);

        return new AddResult(expense, status, spent, limit);
    }
    //Undo most recently added expense
    public Expense undoLast() {
        //Check if there are any expenses to undo
        if (undoStack.isEmpty()) {
            return null;
        }
        //Remove the most recent expense from stack
        Expense expense = undoStack.pop();

        //Remove from purchase history
        expenses.remove(expenses.size() - 1);

        //Remove from date-based collection
        LocalDate date = expense.getDate();
        ArrayList<Expense> dailyExpenses = expensesByDate.get(date);

        dailyExpenses.remove(dailyExpenses.size() - 1);

        //Remove the date if no expenses reamin
        if (dailyExpenses.isEmpty()) {
            expensesByDate.remove(date);
        }
        return expense;
    }
    //Search expenses by date range and/or category
    public List<Expense> search(LocalDate from, LocalDate to, String category) {
        //Invalid date range
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("The start date is after the end date.");
        }
        ArrayList<Expense> results = new ArrayList<>();

        //Select date range
        NavigableMap<LocalDate, ArrayList<Expense>> range;

        if (from != null && to != null) {
            range = expensesByDate.subMap(from, true, to, true);
        } else if (from != null) {
            range = expensesByDate.tailMap(from, true);
        } else if (to != null) {
            range = expensesByDate.headMap(to, true);
        } else {
            range = expensesByDate;
        }

        //Search expenses within the selected date range
        for (ArrayList<Expense> dailyExpenses : range.values()) {
            for (Expense expense : dailyExpenses) {
                if (category == null || category.trim().isEmpty() ||
                    expense.getCategory().equalsIgnoreCase(category.trim())) {

                    results.add(expense);
                }
            }
        }
        return results;
    }
    //Stores total monthly spending for a category
    public static class CategoryTotal {
        private final String category;
        private final long cents;

        public CategoryTotal(String category, long cents) {
            this.category = category;
            this.cents = cents;
        }
        public String getCategory() {
            return category;
        }
        public long getCents() {
            return cents;
        }
    }
    //Generate a monthly spending report by category
    public List<CategoryTotal> monthlyReport(YearMonth month) {
        HashMap<String, Long> totals = new HashMap<>();

        //Calculate total spending for each category
        for (Expense expense : expenses) {
            if (YearMonth.from(expense.getDate()).equals(month)) {
                String category = expense.getCategory();

                totals.put(category, totals.getOrDefault(category, 0L) + expense.getAmountCents());
            }
        }
        //Convert category totals into a list
        ArrayList<CategoryTotal> report = new ArrayList<>();

        for (String category : totals.keySet()) {
            report.add(new CategoryTotal(category, totals.get(category)));
        }
        //Sort from highest to lowest
         report.sort(Comparator.comparingLong(CategoryTotal::getCents)
            .reversed()
            .thenComparing(CategoryTotal::getCategory));

        return report;
    }
    //Find the largest expenses for a specific month
    public List<Expense> topExpenses(YearMonth month, int count) {
        ArrayList<Expense> results = new ArrayList<>();

        if (count <= 0) {
            return results;
        }
        //Create a min-heap ordered by expense amount
        PriorityQueue<Expense> heap = new PriorityQueue<>(Comparator.comparingLong(Expense::getAmountCents));

        //Find expenses within selected month
        for (Expense expense : expenses) {
            if (YearMonth.from(expense.getDate()).equals(month)) {
                heap.offer(expense);

                //Remoe the smallest expense if heap exceeds count
                if (heap.size() > count) {
                    heap.poll();
                }
            }
        }
        //Retrieve expenses from heap
        while (!heap.isEmpty()) {
            results.add(heap.poll());
        }
        //Reverse the list so largest expenses are seen first 
        Collections.reverse(results);
        
        return results;
    }
    //Return a copy of all category spending limits
    public HashMap<String, Long> getLimits() {
        HashMap<String, Long> result = new HashMap<>();

        for (String key : limits.keySet()) {
            result.put(categories.get(key), limits.get(key));
        }
        return result;
    }
    //Clear undo history after loading saved expenses
    public void clearUndoHistory() {
        undoStack.clear();
    }
}

