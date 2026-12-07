/**
 * Demonstrates logic and programming defects.
 */
public class LogicDefects {

    /**
     * Suspicious conditions and an empty branch.
     */
    public void checkConditions(int age, String name) {
        boolean isReady = false;
        if (isReady = true) {
            System.out.println("Ready");
        }
        if (age > 18) {
        }
        if (age > 65 && age < 18) {
            System.out.println("Impossible");
        }
        if (name == "admin") {
            System.out.println("Welcome admin");
        }
    }

    /**
     * Statements after return can never run.
     */
    public int deadCode() {
        return 10;
        System.out.println("Unreachable");
    }

    /**
     * This method forgets to return a value.
     */
    public int getNumber() {
        int number = 10;
    }

    /**
     * Loops that never stop or have wrong conditions.
     */
    public void loops() {
        int i = 0;
        while (i < 10) {
            System.out.println(i);
        }
        for (int j = 0; j < 10; j--) {
            System.out.println(j);
        }
    }

    /**
     * Divisions by zero.
     */
    public void divisions(int[] values) {
        int result = 10 / 0;
        int denominator = 0;
        int second = 10 / denominator;
        int count = 0;
        int sum = 0;
        for (int value : values) {
            if (value > 0) {
                sum += value;
                count++;
            }
        }
        int average = sum / count;
        System.out.println(result + second + average);
    }
}
