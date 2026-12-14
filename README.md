# Where'd My Money Go? (Spending Tracker)

A spending tracker written in Java. You enter each purchase as you make it, the program sorts it into a category, and at the end of the month it shows you where your money actually went. You can also set a monthly limit for a category, like food or fun, and the program will warn you when you're getting close to it.

It runs in the terminal, keeps your data in a CSV file on your own computer, and doesn't need an account or an internet connection.

CS 241 final project by Jordan and Haylie.

## Features

1. **Add an expense** with an amount, a note, a category, and a date. Bad input (a negative amount, a date that doesn't exist) is rejected and the program asks again.
   - **Category suggestions.** The program reads the note and suggests a category (for example, "Uber to airport" suggests Transportation). Press Enter to accept it, or type a different category.
   - **It learns.** If you type a different category, it offers to remember a word from the note, so next time that word suggests your category. You can also invent your own categories just by typing them.
   - What it learns is saved in `categories.txt` and `keywords.txt` (next to your expenses file), so it is still there next time.
2. **Monthly limits.** Set a limit for any category. When an expense puts the category over 80% of its limit you get a heads-up, and when it goes over you're told by how much.
3. **Monthly report** with the total for each category, biggest first, each category's share of the month, and how it stands against its limit.
4. **Top 5 expenses** for any month.
5. **Search** by date range and/or category.
6. **Undo** the last expense you entered (you can keep undoing back to the start of the session).
7. **Saved automatically** to a CSV file after every change, and loaded again the next time you start.

Type `cancel` at any prompt to go back to the menu.

## How to run it

You need Java 11 or newer. In VS Code, install the **Extension Pack for Java**.

**In VS Code:** open this folder, open `src/main/java/spendingtracker/Main.java`, and click **Run** above the `main` method.

**In a terminal** (from this folder):

```
javac -d out src/main/java/spendingtracker/*.java
java -cp out spendingtracker.Main
```

Your data is saved in `expenses.csv` in the folder you run the program from. To use a different file, put its name at the end:

```
java -cp out spendingtracker.Main sample-data/demo.csv
```

`sample-data/demo.csv` has two months of made-up spending and four limits, so you can try every menu option right away. (The program saves changes to whatever file you open, so copy the file first if you want to keep the original.)

### Example

```
--- Menu ---
1) Add expense
2) Set category limit
3) Monthly report
4) Top 5 expenses
5) Search expenses
6) Undo last expense
7) Save and quit
Choose an option (1-7): 1
Amount (for example 18.50): 40
What was it for? (a note like pizza or uber, optional): Hot pot
Category: food
Want me to remember a word from the note for food next time? Type it, or press Enter to skip: hot pot
Got it. Next time "hot pot" will suggest food.
Date (yyyy-MM-dd, or press Enter for today): 2026-11-17
Added: 2026-11-17  Food  $40.00  Hot pot
Food is at $253.60 of $250.00 (101%) for November 2026. You're over your limit by $3.60.
```

```
Spending report for November 2026
Category          Spent    Share  Limit
Food            $213.60    46.5%  $250.00 (85%)  close to limit
Shopping        $112.44    24.5%  $150.00 (75%)
Fun              $69.00    15.0%  $80.00 (86%)  close to limit
Transport        $64.50    14.0%  $100.00 (65%)
Total           $459.54
Biggest category: Food, 46% of the month's spending.
```

## How to run the tests

The tests use JUnit 5.

**In VS Code:** open this folder (it has a `pom.xml`, so the Java extensions set everything up and download JUnit for you), then click the **Testing** icon (the flask) in the left bar and press the play button. Every test should pass.

**With Maven, if you have it installed:**

```
mvn test
```

## ADTs and algorithms used

| ADT / algorithm | Where it is used | Custom or built in | Why |
|---|---|---|---|
| **Min-heap** | Finding the top 5 expenses (`SpendingTracker.topExpenses`) | Built in (`PriorityQueue`) | Keeps only the 5 biggest expenses seen so far, so we never sort the whole list. O(m log n) for m expenses and the top n. |
| **Stack** | Undo (`ArrayDeque` used as a stack) | Built in | The last expense entered is the first one undone (last in, first out). |
| **Hash map** | The limit for each category, the first spelling used for each category name, and the totals while building the report | Built in (`HashMap`) | Constant-time lookups, so checking a limit after every new expense is instant. |
| **Self-balancing search tree** | Expenses by date (`TreeMap`, a red-black tree) | Built in | Keeps dates sorted, so "everything from Nov 5 to Nov 15" is a quick range lookup, O(log n + k). |
| **Sorting with comparators** | Ordering the monthly report, biggest first (`List.sort`) | Built in (Java uses TimSort, a merge sort variant) | O(n log n), and equal totals stay in a predictable order (ties are broken by name). |
| **Linked hash map and set** | The classifier's keyword-to-category map and its list of categories (`LinkedHashMap`, `LinkedHashSet`) | Built in | Keeps keywords and categories in the order they were added, so the saved files and the category list stay in a stable order. |
| **Comparators / lambdas** | Different orderings for expenses and category totals | Built in | One comparator per ordering instead of a separate sort method for each. |

## Project layout

```
src/main/java/spendingtracker/
    Main.java            starts the program
    ConsoleApp.java      the text menu (reads input, prints output)
    SpendingTracker.java the logic: expenses, limits, reports, search, undo (no printing)
    CsvStore.java        saves and loads the CSV file
    Expense.java         one purchase (immutable)
    MoneyUtil.java       parsing and formatting money
    CategoryClassifier.java  suggests a category from a note, learns new keywords
    CategoryClassifierDemo.java  a small demo main for the classifier
src/test/java/spendingtracker/
    one test class for each of the classes above
sample-data/demo.csv     example data to try
pom.xml                  Maven file (this is what pulls in JUnit)
```

## Design notes

- **Money is stored as whole cents in a `long`, never a `double`.** A double can't store 0.10 exactly, so totals would slowly drift. In cents, 10 + 20 is always 30.
- **The logic and the menu are separate.** `SpendingTracker` never prints or reads input, which is why it can be tested directly. `ConsoleApp` takes its input and output as parameters, so the tests can type into the menu and read what it prints.
- **Categories ignore capitalization.** `food`, `FOOD`, and ` Food ` are the same category, and the first spelling used is kept.
- **A limit is per month.** Spending in November doesn't count against December's limit.
- **Saving is safe.** The file is written to a temporary file and then renamed, and if the program can't read an existing file it stops without changing it.

- **How the classifier guesses.** It keeps a map of keyword to category (`netflix` -> Entertainment). It looks for keywords that appear as whole words in the note, and if more than one matches, the longest keyword wins (so a learned `uber eats` beats `uber`). Whole words only means `gas` does not match `Las Vegas`. If nothing matches it says Unknown and you type the category yourself.

## Data file format

A plain CSV file you can also open in Excel:

```
type,amount,category,date,note
LIMIT,250.00,Food,,
EXPENSE,12.40,Food,2026-11-01,Coffee and bagel
```
