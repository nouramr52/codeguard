/**
 * Valid code that looks similar to common defects but is correct.
 * CodeGuard should not report any issue for this file.
 */
public class SafePatterns {

    /**
     * Divides only after checking that the divisor is not zero.
     *
     * @param total the total amount
     * @param count the number of items
     * @return the average, or 0 when count is 0
     */
    public int safeAverage(int total, int count) {
        if (count == 0) {
            return 0;
        }
        return total / count;
    }

    /**
     * Uses a guarded division inside an if statement.
     *
     * @param value the value to divide
     * @return the divided value
     */
    public int guardedDivision(int value) {
        int divisor = 0;
        if (divisor != 0) {
            return value / divisor;
        }
        return value;
    }

    /**
     * A while(true) loop that stops with break.
     *
     * @param limit the number of steps
     * @return the number of steps performed
     */
    public int loopWithExit(int limit) {
        int steps = 0;
        while (true) {
            steps++;
            if (steps >= limit) {
                break;
            }
        }
        return steps;
    }

    /**
     * Safe conversions: widening and explicit rounding.
     *
     * @param price the price
     * @return the rounded price in cents
     */
    public long safeConversions(double price) {
        int count = 10;
        long bigCount = count;
        double asDouble = (double) count;
        int rounded = (int) Math.round(price);
        byte small = (byte) 10;
        return bigCount + rounded + small + Math.round(asDouble);
    }

    /**
     * Strings in text and comments that contain braces { and semicolons ; are ignored.
     *
     * @return a text with special characters
     */
    public String textWithSymbols() {
        // if (x = true) { int unused = 5; }
        String text = "if (a > b) { return; }";
        return text + " ;) ";
    }
}
