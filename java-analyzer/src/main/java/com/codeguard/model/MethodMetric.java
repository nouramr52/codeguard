package com.codeguard.model;

/**
 * Size and complexity measures of one method or constructor. They are information for the report and
 * are not defects; the thresholds of the maintainability rules are separate (see QLT-04, QLT-05, QLT-06).
 */
public class MethodMetric {

    private final String name;
    private final int line;
    private final int cyclomaticComplexity;
    private final String rating;
    private final int codeLines;
    private final int maxNesting;

    public MethodMetric(String name, int line, int cyclomaticComplexity, int codeLines, int maxNesting) {
        this.name = name;
        this.line = line;
        this.cyclomaticComplexity = cyclomaticComplexity;
        this.rating = ratingOf(cyclomaticComplexity);
        this.codeLines = codeLines;
        this.maxNesting = maxNesting;
    }

    /** The commonly used bands for McCabe's measure: up to 10, 11 to 20, 21 to 50 and above 50. */
    public static String ratingOf(int cyclomaticComplexity) {
        if (cyclomaticComplexity <= 10) return "Low";
        if (cyclomaticComplexity <= 20) return "Moderate";
        if (cyclomaticComplexity <= 50) return "High";
        return "Very high";
    }

    /** Name of the method with its type, for example "Order.total". */
    public String getName() { return name; }
    /** Line of the method declaration. */
    public int getLine() { return line; }
    /** McCabe's cyclomatic complexity of the method. */
    public int getCyclomaticComplexity() { return cyclomaticComplexity; }
    /** Low, Moderate, High or Very high, derived from the cyclomatic complexity. */
    public String getRating() { return rating; }
    /** Lines of the method that contain code (blank and comment-only lines are not counted). */
    public int getCodeLines() { return codeLines; }
    /** Depth of the deepest nested control structure. */
    public int getMaxNesting() { return maxNesting; }
}
