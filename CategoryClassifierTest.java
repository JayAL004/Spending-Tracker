package spendingtracker;

public class CategoryClassifierTest {

    public static void main(String[] args) {

        CategoryClassifier classifier = new CategoryClassifier();

        // Test whole-word matching
        System.out.println("Las Vegas: " + classifier.classify("Las Vegas"));
        System.out.println("Training: " + classifier.classify("Training"));
        System.out.println("Uber ride: " + classifier.classify("Uber ride"));

        // Test longest keyword matching
        classifier.addKeyword("uber eats", "Food & Drinks");
        System.out.println("Uber Eats delivery: " +
            classifier.classify("Uber Eats delivery"));

        // Test corrected category names
        System.out.println("Internet bill: " +
            classifier.classify("Internet bill"));

        // Test invalid keyword validation
        System.out.println("Invalid keyword added: " +
            classifier.addKeyword("a=b", "Shopping"));
    }
}