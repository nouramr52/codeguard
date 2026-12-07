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
    private String errorMessage;

    public static AnalysisResult error(String message) {
        AnalysisResult result = new AnalysisResult();
        result.status = "error";
        result.errorMessage = message;
        return result;
    }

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
}
