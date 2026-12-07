/**
 * Demonstrates variable and data handling defects.
 */
public class VariableDefects {

    /**
     * Contains unused, undefined and uninitialized variables.
     */
    public void variableUsage() {
        int unusedNumber = 50;
        int count;
        System.out.println(count);
        System.out.println(total);
    }

    /**
     * Contains type errors and unsafe conversions.
     */
    public void typeHandling() {
        int age = "Twenty";
        double price = 19.99;
        int roundedPrice = (int) price;
        long population = 8000000000L;
        int people = (int) population;
        System.out.println(age + roundedPrice + people);
    }
}
