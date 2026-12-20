package com.codeguard.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The JSON output of the analyzer. The Node.js backend adds the quality score and statistics.
 */
public class AnalysisResult {

    private String status = "completed";
    private String filename;
    private String analyzedClassName;
    private Boolean compilationSuccessful;
    private boolean compilerAvailable = true;
    private boolean astAnalysisCompleted;
    private int totalLines;
    private long analyzerDurationMs;
    private List<Issue> issues = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> skippedChecks = new ArrayList<>();
    private int methodCount;
    private List<MethodMetric> methodMetrics = new ArrayList<>();
    private String errorMessage;

    /** Creates a result with status "error" and a message instead of findings. */
    public static AnalysisResult error(String message) {
        AnalysisResult result = new AnalysisResult();
        result.status = "error";
        result.errorMessage = message;
        return result;
    }

    /** Adds a warning for the user; the same text is stored only once. */
    public void addWarning(String warning) {
        if (!warnings.contains(warning)) {
            warnings.add(warning);
        }
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }
    public String getAnalyzedClassName() { return analyzedClassName; }
    public void setAnalyzedClassName(String name) { this.analyzedClassName = name; }
    public Boolean getCompilationSuccessful() { return compilationSuccessful; }
    public void setCompilationSuccessful(Boolean value) { this.compilationSuccessful = value; }
    public boolean isCompilerAvailable() { return compilerAvailable; }
    public void setCompilerAvailable(boolean value) { this.compilerAvailable = value; }
    public boolean isAstAnalysisCompleted() { return astAnalysisCompleted; }
    public void setAstAnalysisCompleted(boolean value) { this.astAnalysisCompleted = value; }
    public int getTotalLines() { return totalLines; }
    public void setTotalLines(int totalLines) { this.totalLines = totalLines; }
    public long getAnalyzerDurationMs() { return analyzerDurationMs; }
    public void setAnalyzerDurationMs(long ms) { this.analyzerDurationMs = ms; }
    public List<Issue> getIssues() { return issues; }
    public void setIssues(List<Issue> issues) { this.issues = issues; }
    public List<String> getWarnings() { return warnings; }
    public List<String> getSkippedChecks() { return skippedChecks; }
    public String getErrorMessage() { return errorMessage; }
    /** Number of methods and constructors that were measured. */
    public int getMethodCount() { return methodCount; }
    /** The measured methods, the most complex first; the list is limited to the most complex ones. */
    public List<MethodMetric> getMethodMetrics() { return methodMetrics; }

    /** Stores the measures of all methods: the count of all of them and the {@code limit} most complex ones. */
    public void setMethodMetrics(List<MethodMetric> all, int limit) {
        this.methodCount = all.size();
        this.methodMetrics = new ArrayList<>(all.subList(0, Math.min(limit, all.size())));
    }
}
