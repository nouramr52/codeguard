package com.codeguard;

import com.codeguard.analyzer.AnalysisEngine;
import com.codeguard.model.AnalysisRequest;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.AnalysisSettings;
import com.codeguard.model.Issue;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Shared helpers for the analyzer tests. Every test runs the complete engine
 * (compiler + AST analysis), exactly like the real application does.
 */
public final class TestSupport {

    /** Line number of the first statement written with {@link #inMethod(String)}. */
    public static final int FIRST_BODY_LINE = 5;

    private TestSupport() {
    }

    public static AnalysisResult analyze(String source) {
        return analyze(source, new AnalysisSettings());
    }

    public static AnalysisResult analyze(String source, AnalysisSettings settings) {
        String className = source.contains("public class Test") ? "Test.java" : "Main.java";
        return new AnalysisEngine().analyze(new AnalysisRequest(className, source, settings));
    }

    /**
     * Wraps statements in a documented class and method, so the maintainability
     * rules do not report missing documentation for the test code itself.
     */
    public static String inMethod(String body) {
        return "/** Test class. */\n"
                + "public class Test {\n"
                + "    /** Test method. @param input a value */\n"
                + "    public void run(int input) {\n"
                + body + "\n"
                + "    }\n"
                + "}\n";
    }

    /** Wraps members (fields and methods) in a documented public class. */
    public static String inClass(String members) {
        return "/** Test class. */\npublic class Test {\n" + members + "\n}\n";
    }

    public static List<Issue> issues(AnalysisResult result, String ruleId) {
        return result.getIssues().stream()
                .filter(issue -> issue.getRuleId().equals(ruleId))
                .collect(Collectors.toList());
    }

    /** Issues whose rule or related rules include the given requirement ID. */
    public static List<Issue> issuesCovering(AnalysisResult result, String requirementId) {
        return result.getIssues().stream()
                .filter(issue -> issue.getRelatedRules().contains(requirementId))
                .collect(Collectors.toList());
    }

    public static String describe(AnalysisResult result) {
        return result.getIssues().stream().map(Issue::toString).collect(Collectors.joining("\n"));
    }
}
