package spendingtracker;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.io.*;
import java.util.Locale;
import java.util.regex.Pattern;


public class CategoryClassifier {
    
    private LinkedHashMap<String, String> keywords;
    private LinkedHashSet<String> categories;

    private final String CATEGORY_FILE;
    private final String KEYWORD_FILE;


    //Initialize classifier with default storage files
    public CategoryClassifier() {
        this("categories.txt", "keywords.txt");
    }
    //Initialize classifier w/ customizable storage files
    public CategoryClassifier(String categoryFile, String keywordFile) {
        CATEGORY_FILE = categoryFile;
        KEYWORD_FILE = keywordFile;
       
        keywords = new LinkedHashMap<>();
        categories = new LinkedHashSet<>();

        //Default Categories
        categories.add("Food & Drinks");
        categories.add("Groceries");
        categories.add("Transportation");
        categories.add("Shopping");
        categories.add("Entertainment");
        categories.add("Bills & Utilities");
        categories.add("Other");

        //Food and Drinks
        keywords.put("starbucks", "Food & Drinks");
        keywords.put("mcdonalds", "Food & Drinks");
        keywords.put("coffee", "Food & Drinks");
        keywords.put("restaurant", "Food & Drinks");
        keywords.put("takeout", "Food & Drinks");
        keywords.put("eat out", "Food & Drinks");
        keywords.put("pizza", "Food & Drinks");
        keywords.put("mcdonald's", "Food & Drinks");
        keywords.put("uber eats", "Food & Drinks");

        //Groceries
        keywords.put("costco", "Groceries");
        keywords.put("shoprite", "Groceries");
        keywords.put("stop & shop", "Groceries");
        keywords.put("aldi", "Groceries");
        keywords.put("groceries", "Groceries");

        //Transportation
        keywords.put("uber", "Transportation");
        keywords.put("gas", "Transportation");
        keywords.put("train", "Transportation");
        keywords.put("parking", "Transportation");
        keywords.put("flight", "Transportation");

        //Shopping
        keywords.put("amazon", "Shopping");
        keywords.put("online purchase", "Shopping");
        keywords.put("target", "Shopping");
        keywords.put("clothing", "Shopping");
        
        //Entertainment
        keywords.put("netflix", "Entertainment");
        keywords.put("spotify", "Entertainment");
        keywords.put("movies", "Entertainment");
        keywords.put("movie", "Entertainment");
        
        //Bills & utilities
        keywords.put("electricity", "Bills & Utilities");
        keywords.put("internet", "Bills & Utilities");
        keywords.put("rent", "Bills & Utilities");

        loadData();
    }
    //Auto classify purchase
    public String classify(String description) {
       if (description == null) {
        return "Unknown";
       }
       description = description.toLowerCase(Locale.ROOT).trim();

        //Check for exact match first
        if (keywords.containsKey(description)) {
            return keywords.get(description);
        }

        String bestMatch = "";

        //Search for whole-word keyword matches
        for (String keyword : keywords.keySet()) {
            String regex = "(?<![\\p{L}\\p{N}])" + Pattern.quote(keyword) + "(?![\\p{L}\\p{N}])";

            Pattern pattern = Pattern.compile(regex);

            if (pattern.matcher(description).find() && keyword.length() > bestMatch.length()) {
                bestMatch = keyword;
            }
        }
        if (!bestMatch.isEmpty()) {
            return keywords.get(bestMatch);
        }
        
        return "Unknown";

    }

    //Add a new custom category
    public boolean addCategory(String category) {
        if (category == null) {
            return false;
        }
        category = category.trim();

        //Prevent empty, reserved, or invalid category names
        if(category.isEmpty() ||
            category.equalsIgnoreCase("Unknown") ||
            category.contains("\n") ||
            category.contains("\r")) {
            return false;
        }
        //Prevent duplicates
        for (String existing : categories) {
            if(existing.equalsIgnoreCase(category)) {
                return false;
            }
        }
        categories.add(category);
        saveData();
        return true;
    }
    //Learn new keyword or update existing one
    public boolean addKeyword(String keyword, String category) {
        if (keyword == null || category == null) {
            return false;
        }
       
        keyword = keyword.toLowerCase(Locale.ROOT).trim();
        category = category.trim();

        if (keyword.isEmpty() ||
            keyword.contains("=") ||
            keyword.contains("\n") ||
            keyword.contains("\r")) {
            return false;
        }

        //Ensure category exists
        for (String existing : categories) {
            if (existing.equalsIgnoreCase(category)) {
                keywords.put(keyword, existing);
                saveData();
                return true;
            }
        }
        return false;
    }
    //Return all avaliable categories
    public LinkedHashSet<String> getCategories() {
        return new LinkedHashSet<>(categories);
    }
    //Display all avaliable categories
    public void displayCategories() {
        int number = 1;

        for(String category : categories) {
            System.out.println(number + ". " + category);
            number++;
        }
    }
    //Display all known keyword associations
    public void displayKeywords() {
        for (String keyword : keywords.keySet()) {
            System.out.println(keyword + ": " + keywords.get(keyword));
        }
    }
    //Save categories and keyword associations to files
    public void saveData() {
        try(
            PrintWriter categoryWriter = new PrintWriter(CATEGORY_FILE);
            PrintWriter keywordWriter = new PrintWriter(KEYWORD_FILE)
        ) {
            //Save all categories
            for (String category : categories) {
                categoryWriter.println(category);
            }
            //Save all keyword category associations
            for (String keyword : keywords.keySet()) {
                keywordWriter.println(keyword + "=" + keywords.get(keyword));
            }
        } catch (IOException e) {
            System.out.println("Error saving classifier data.");
        }
    }
    //Load previously saved 
    public void loadData() {

        //Load categories
        try(BufferedReader reader = new BufferedReader(new FileReader(CATEGORY_FILE))) {
            String line;

            while ((line = reader.readLine()) != null) {
                categories.add(line);
            }
        } catch (FileNotFoundException e) {
            //No saved categories yet
        } catch (IOException e) {
            System.out.println("Error loading categories.");
        }
        //Load keywords
         try (BufferedReader reader =
            new BufferedReader(new FileReader(KEYWORD_FILE))) {

        String line;

        while ((line = reader.readLine()) != null) {
            String[] parts = line.split("=", 2);

            if (parts.length == 2) {
                keywords.put(parts[0].toLowerCase(Locale.ROOT).trim(), parts[1].trim());
            }
        }

    } catch (FileNotFoundException e) {
        // No saved keywords yet
    } catch (IOException e) {
        System.out.println("Error loading keywords.");
        }
    }
}

