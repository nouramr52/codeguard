package com.codeguard.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One defect found in the analyzed source code.
 * The fields are public-facing JSON properties, so their names match the API response.
 */
public class Issue {

    public static final String CRITICAL = "Critical";
    public static final String HIGH = "High";
    public static final String MEDIUM = "Medium";
    public static final String LOW = "Low";

    public static final String DEFINITE = "Definite";
    public static final String POTENTIAL = "Potential";

    public static final String SOURCE_COMPILER = "Compiler";
    public static final String SOURCE_STATIC = "Static Analysis";

    /** A short, general explanation of why each kind of defect matters. */
    private static final Map<String, String> WHY_IT_MATTERS = Map.ofEntries(
            Map.entry("SYN-01", "The Java compiler cannot build a program with missing semicolons or braces, so nothing in the file can run."),
            Map.entry("SYN-02", "An unclosed parenthesis, bracket or quotation mark makes the rest of the statement unreadable for the compiler."),
            Map.entry("SYN-03", "Java only accepts declarations with a valid type and name. An invalid declaration stops compilation."),
            Map.entry("CMP-01", "The file cannot be compiled until this error is fixed."),
            Map.entry("VAR-01", "Unused variables add noise, make code harder to read and often point to unfinished or forgotten logic."),
            Map.entry("VAR-02", "Using a variable that does not exist in the current scope is a compilation error."),
            Map.entry("VAR-03", "Java does not give local variables a default value. Reading one before assigning it is a compilation error."),
            Map.entry("VAR-05", "Assigning a value of the wrong type is rejected by the compiler and usually shows a misunderstanding of the data."),
            Map.entry("VAR-06", "Narrowing conversions can silently lose the fractional part of a number or overflow to a completely different value."),
            Map.entry("LOG-01", "A wrong condition makes the program take the wrong branch, which is one of the most common sources of logic bugs."),
            Map.entry("LOG-02", "Code that can never run is misleading for readers and usually means the control flow is not what the author intended."),
            Map.entry("LOG-03", "An empty branch does nothing. It is either unfinished work or a condition that should be removed."),
            Map.entry("LOG-04", "A loop that never terminates freezes the program and can consume CPU indefinitely."),
            Map.entry("LOG-05", "A non-void method must return a value on every path, otherwise the code does not compile."),
            Map.entry("LOG-06", "A loop whose condition and update do not match runs too often, too rarely, or forever."),
            Map.entry("LOG-07", "Integer division by zero throws an ArithmeticException at runtime; floating-point division by zero produces Infinity or NaN."),
            Map.entry("QLT-01", "Duplicated code must be changed in several places at once, which makes bugs easy to introduce and hard to fix."),
            Map.entry("QLT-02", "Missing documentation makes it harder for other developers to understand and correctly use the code."),
            Map.entry("QLT-03", "Consistent naming conventions make Java code easier to read and help distinguish classes, methods and constants."),
            Map.entry("QLT-04", "Deeply nested code is hard to read, test and change because the reader has to track many conditions at once."),
            Map.entry("QLT-05", "Long methods usually do several things at once, which makes them hard to understand, test and reuse."),
            Map.entry("QLT-06", "Methods with many parameters are hard to call correctly; it is easy to pass arguments in the wrong order.")
    );

    private String id;
    private String ruleId;
    private List<String> relatedRules = new ArrayList<>();
    private String title;
    private String category;
    private String categoryKey;
    private String severity;
    private String confidence;
    private int line;
    private int column;
    private Integer endLine;
    private Integer relatedLine;
    private String description;
    private String whyItMatters;
    private String suggestion;
    private String exampleFix;
    private String source;

    public Issue(String ruleId, String title, String severity, String confidence, int line, int column) {
        this.ruleId = ruleId;
        this.title = title;
        this.severity = severity;
        this.confidence = confidence;
        this.line = line;
        this.column = column;
        this.relatedRules.add(ruleId);
        this.whyItMatters = WHY_IT_MATTERS.getOrDefault(ruleId, "");
        this.source = SOURCE_STATIC;
        setCategoryFromRule(ruleId);
    }

    /** The rule prefix decides the checklist category (SYN, VAR, LOG or QLT). */
    private void setCategoryFromRule(String rule) {
        if (rule.startsWith("VAR")) {
            category = "Variables and Data Handling";
            categoryKey = "variables";
        } else if (rule.startsWith("LOG")) {
            category = "Logic and Programming";
            categoryKey = "logic";
        } else if (rule.startsWith("QLT")) {
            category = "Code Quality and Maintainability";
            categoryKey = "maintainability";
        } else {
            category = "Syntax and Compilation";
            categoryKey = "syntax";
        }
    }

    // Small fluent setters keep the analyzers short and readable.

    /** Sets the explanation of the problem. */
    public Issue description(String text) { this.description = text; return this; }
    /** Sets the suggested way to fix the problem. */
    public Issue suggestion(String text) { this.suggestion = text; return this; }
    /** Sets a corrected code example. */
    public Issue exampleFix(String code) { this.exampleFix = code; return this; }
    /** Sets the last line of a problem that spans several lines. */
    public Issue endLine(int value) { this.endLine = value; return this; }
    /** Sets another line that belongs to the finding, for example where an unclosed block starts. */
    public Issue relatedLine(int value) { this.relatedLine = value; return this; }
    /** Marks the finding as reported by the Java compiler (the default is static analysis). */
    public Issue fromCompiler() { this.source = SOURCE_COMPILER; return this; }

    /** Marks another checklist entry that the same finding also covers. */
    public Issue alsoCovers(String otherRuleId) {
        if (!relatedRules.contains(otherRuleId)) {
            relatedRules.add(otherRuleId);
        }
        return this;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRuleId() { return ruleId; }
    public List<String> getRelatedRules() { return relatedRules; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getCategoryKey() { return categoryKey; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
    public int getLine() { return line; }
    public int getColumn() { return column; }
    public Integer getEndLine() { return endLine; }
    public Integer getRelatedLine() { return relatedLine; }
    public String getDescription() { return description; }
    public String getWhyItMatters() { return whyItMatters; }
    public String getSuggestion() { return suggestion; }
    public String getExampleFix() { return exampleFix; }
    public String getSource() { return source; }

    @Override
    public String toString() {
        return ruleId + " line " + line + ": " + title + " - " + description;
    }
}
