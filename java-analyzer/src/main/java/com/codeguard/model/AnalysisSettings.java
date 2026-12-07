package com.codeguard.model;

/**
 * Configurable thresholds for the maintainability rules.
 * The default values are project design decisions, not values from the assignment.
 */
public class AnalysisSettings {

    public static final int DEFAULT_MAX_NESTING_DEPTH = 3;
    public static final int DEFAULT_MAX_METHOD_LINES = 30;
    public static final int DEFAULT_MAX_PARAMETERS = 5;
    public static final int DEFAULT_MIN_DUPLICATE_STATEMENTS = 4;

    private int maxNestingDepth = DEFAULT_MAX_NESTING_DEPTH;
    private int maxMethodLines = DEFAULT_MAX_METHOD_LINES;
    private int maxParameters = DEFAULT_MAX_PARAMETERS;
    private int minDuplicateStatements = DEFAULT_MIN_DUPLICATE_STATEMENTS;

    public AnalysisSettings() {
    }

    public AnalysisSettings(int maxNestingDepth, int maxMethodLines, int maxParameters, int minDuplicateStatements) {
        this.maxNestingDepth = maxNestingDepth;
        this.maxMethodLines = maxMethodLines;
        this.maxParameters = maxParameters;
        this.minDuplicateStatements = minDuplicateStatements;
    }

    /** Replaces missing or invalid values (zero or negative) with the defaults. */
    public void applyDefaults() {
        if (maxNestingDepth <= 0) maxNestingDepth = DEFAULT_MAX_NESTING_DEPTH;
        if (maxMethodLines <= 0) maxMethodLines = DEFAULT_MAX_METHOD_LINES;
        if (maxParameters <= 0) maxParameters = DEFAULT_MAX_PARAMETERS;
        if (minDuplicateStatements < 2) minDuplicateStatements = DEFAULT_MIN_DUPLICATE_STATEMENTS;
    }

    public int getMaxNestingDepth() { return maxNestingDepth; }
    public int getMaxMethodLines() { return maxMethodLines; }
    public int getMaxParameters() { return maxParameters; }
    public int getMinDuplicateStatements() { return minDuplicateStatements; }
}
