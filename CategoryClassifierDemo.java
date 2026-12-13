package spendingtracker;

public class CategoryClassifierDemo {

    public static void main(String[] args) {

        CategoryClassifier classifier = new CategoryClassifier();

        // Check previously saved information
        System.out.println("Before adding new data:");
        System.out.println("Sephora: " + classifier.classify("Sephora"));

        classifier.displayCategories();

        System.out.println("Category added: " +
            classifier.addCategory("Beauty"));

        System.out.println("Keyword added: " +
            classifier.addKeyword("Sephora", "Beauty"));

        System.out.println("\nAfter adding new data:");
        System.out.println("Sephora: " + classifier.classify("Sephora"));

        classifier.displayCategories();
    }
}
