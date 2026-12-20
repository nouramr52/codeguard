package com.codeguard.model;

/**
 * The JSON input that the Node.js backend sends to the analyzer through standard input.
 */
public class AnalysisRequest {

    private String filename;
    private String sourceCode;
    private AnalysisSettings settings;

    public AnalysisRequest() {
    }

    public AnalysisRequest(String filename, String sourceCode, AnalysisSettings settings) {
        this.filename = filename;
        this.sourceCode = sourceCode;
        this.settings = settings;
    }

    public String getFilename() {
        return filename == null || filename.isBlank() ? "Main.java" : filename;
    }

    public String getSourceCode() {
        return sourceCode == null ? "" : sourceCode;
    }

    /** The maintainability thresholds of this request (the defaults when none were sent). */
    public AnalysisSettings getSettings() {
        if (settings == null) {
            settings = new AnalysisSettings();
        }
        settings.applyDefaults();
        return settings;
    }
}
