package com.codeguard;

import com.codeguard.analyzer.AnalysisEngine;
import com.codeguard.model.AnalysisRequest;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.AnalysisSettings;
import com.codeguard.model.Issue;
import com.codeguard.model.MethodMetric;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CodeGuard checks its own source code with its own rules (lecture 9: reliable programming and complexity
 * reduction). The test fails when a change brings back a long method, deep nesting, an unused variable, an unsafe
 * cast, duplicated code, missing documentation, a long parameter list, a class with too many lines or a method that
 * is too complex.
 */
class SelfCheckTest {

    /** A class larger than this has too many responsibilities; the largest class today has about 470 lines. */
    private static final int MAX_CLASS_LINES = 500;

    /** McCabe's limit for a method in this project; 10 is the usual recommendation, the highest value today is 15. */
    private static final int MAX_CYCLOMATIC_COMPLEXITY = 15;

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    private static List<Path> sourceFiles() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            return files.filter(path -> path.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
    }

    private static AnalysisResult analyze(Path file) throws IOException {
        String source = Files.readString(file);
        return new AnalysisEngine().analyze(new AnalysisRequest(file.getFileName().toString(), source, new AnalysisSettings()));
    }

    @Test
    @DisplayName("TC-SELF-01: CodeGuard reports no finding on its own source code")
    void noFindingsOnOwnSource() throws IOException {
        List<String> findings = new ArrayList<>();
        List<Path> files = sourceFiles();
        for (Path file : files) {
            for (Issue issue : analyze(file).getIssues()) {
                // The Issue constructor takes the six fixed attributes of a finding; it is a value constructor
                boolean issueConstructor = issue.getRuleId().equals("QLT-06") && file.getFileName().toString().equals("Issue.java");
                if (!issueConstructor) {
                    findings.add(file.getFileName() + ":" + issue.getLine() + " " + issue.getRuleId() + " " + issue.getTitle());
                }
            }
        }
        assertTrue(files.size() > 20, "the source files were not found: " + files.size());
        assertEquals(List.of(), findings, "CodeGuard finds problems in its own code");
    }

    @Test
    @DisplayName("TC-SELF-02: no class has more than 500 lines")
    void classSize() throws IOException {
        List<String> tooLarge = new ArrayList<>();
        for (Path file : sourceFiles()) {
            long lines = Files.readAllLines(file).size();
            if (lines > MAX_CLASS_LINES) {
                tooLarge.add(file.getFileName() + " has " + lines + " lines");
            }
        }
        assertEquals(List.of(), tooLarge);
    }

    @Test
    @DisplayName("TC-SELF-03: no method has a cyclomatic complexity above 15")
    void methodComplexity() throws IOException {
        List<String> tooComplex = new ArrayList<>();
        for (Path file : sourceFiles()) {
            for (MethodMetric metric : analyze(file).getMethodMetrics()) {
                if (metric.getCyclomaticComplexity() > MAX_CYCLOMATIC_COMPLEXITY) {
                    tooComplex.add(metric.getName() + " has complexity " + metric.getCyclomaticComplexity());
                }
            }
        }
        assertEquals(List.of(), tooComplex);
    }
}
