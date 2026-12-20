package com.codeguard;

import com.codeguard.analyzer.AnalysisEngine;
import com.codeguard.model.AnalysisRequest;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.AnalysisSettings;
import com.codeguard.model.Issue;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.inMethod;
import static com.codeguard.TestSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the complete engine: input handling, result merging and the built-in examples.
 */
class AnalysisEngineTest {

    private static final Path EXAMPLES = Path.of("..", "examples");

    private static AnalysisResult analyzeExample(String fileName) throws IOException {
        String source = Files.readString(EXAMPLES.resolve(fileName));
        return new AnalysisEngine().analyze(new AnalysisRequest(fileName, source, new AnalysisSettings()));
    }

    private static Set<String> ruleIds(AnalysisResult result) {
        Set<String> ids = result.getIssues().stream().map(Issue::getRuleId).collect(Collectors.toSet());
        result.getIssues().forEach(issue -> ids.addAll(issue.getRelatedRules()));
        return ids;
    }

    @Test
    @DisplayName("TC-ENG-01: empty input returns an error result instead of crashing")
    void emptyInput() {
        AnalysisResult result = analyze("   \n  ");
        assertEquals("error", result.getStatus());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getIssues().isEmpty());
    }

    @Test
    @DisplayName("TC-ENG-02: clean example produces no findings and a complete analysis")
    void cleanExample() throws IOException {
        AnalysisResult result = analyzeExample("CleanCode.java");
        assertEquals("completed", result.getStatus());
        assertTrue(result.getCompilationSuccessful());
        assertTrue(result.isAstAnalysisCompleted());
        assertTrue(result.getIssues().isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-ENG-03: valid code that resembles defects produces no false positives")
    void safePatternsExample() throws IOException {
        AnalysisResult result = analyzeExample("SafePatterns.java");
        assertTrue(result.getIssues().isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-ENG-04: syntax examples are detected through the real engine")
    void syntaxExamples() throws IOException {
        assertTrue(ruleIds(analyzeExample("SyntaxMissingSemicolon.java")).contains("SYN-01"));
        assertTrue(ruleIds(analyzeExample("SyntaxMissingBrace.java")).contains("SYN-01"));
        assertTrue(ruleIds(analyzeExample("SyntaxUnclosedString.java")).contains("SYN-02"));
        assertTrue(ruleIds(analyzeExample("SyntaxInvalidDeclaration.java")).contains("SYN-03"));
    }

    @Test
    @DisplayName("TC-ENG-05: variable example covers VAR-01 to VAR-06")
    void variableExample() throws IOException {
        Set<String> ids = ruleIds(analyzeExample("VariableDefects.java"));
        assertTrue(ids.containsAll(List.of("VAR-01", "VAR-02", "VAR-03", "VAR-04", "VAR-05", "VAR-06")), ids.toString());
    }

    @Test
    @DisplayName("TC-ENG-06: logic example covers LOG-01 to LOG-07")
    void logicExample() throws IOException {
        Set<String> ids = ruleIds(analyzeExample("LogicDefects.java"));
        assertTrue(ids.containsAll(List.of("LOG-01", "LOG-02", "LOG-03", "LOG-04", "LOG-05", "LOG-06", "LOG-07")), ids.toString());
    }

    @Test
    @DisplayName("TC-ENG-07: maintainability example covers QLT-01 to QLT-06")
    void maintainabilityExample() throws IOException {
        Set<String> ids = ruleIds(analyzeExample("MaintainabilityIssues.java"));
        assertTrue(ids.containsAll(List.of("QLT-01", "QLT-02", "QLT-03", "QLT-04", "QLT-05", "QLT-06")), ids.toString());
    }

    @Test
    @DisplayName("TC-ENG-08: mixed example contains findings from several categories")
    void mixedExample() throws IOException {
        AnalysisResult result = analyzeExample("MixedDefects.java");
        Set<String> categories = result.getIssues().stream().map(Issue::getCategoryKey).collect(Collectors.toSet());
        assertTrue(categories.containsAll(List.of("variables", "logic", "maintainability")), categories.toString());
    }

    @Test
    @DisplayName("TC-ENG-09: every finding has a description, an explanation and a suggestion")
    void everyIssueIsExplained() throws IOException {
        for (String example : List.of("VariableDefects.java", "LogicDefects.java", "MaintainabilityIssues.java",
                "MixedDefects.java", "SyntaxUnclosedString.java", "SyntaxMissingBrace.java")) {
            for (Issue issue : analyzeExample(example).getIssues()) {
                assertFalse(issue.getDescription() == null || issue.getDescription().isBlank(), issue.toString());
                assertFalse(issue.getSuggestion() == null || issue.getSuggestion().isBlank(), issue.toString());
                assertFalse(issue.getWhyItMatters().isBlank(), issue.toString());
                assertTrue(issue.getLine() > 0, issue.toString());
            }
        }
    }

    @Test
    @DisplayName("TC-ENG-10: compiler and AST findings for the same problem are merged")
    void compilerAndAstFindingsAreMerged() {
        AnalysisResult result = analyze(inMethod("        int number;\n        System.out.println(number);\n"
                + "        return;\n        System.out.println(\"x\");"));
        assertEquals(1, issues(result, "VAR-03").size(), TestSupport.describe(result));
        assertEquals(1, issues(result, "LOG-02").size(), TestSupport.describe(result));
        long distinctIds = result.getIssues().stream().map(Issue::getId).distinct().count();
        assertEquals(result.getIssues().size(), distinctIds);
    }

    @Test
    @DisplayName("TC-ENG-11: multiple classes in one file are all analyzed")
    void multipleClasses() {
        AnalysisResult result = analyze("/** Main. */\npublic class Test {\n    /** Runs. */\n    public void run() {\n"
                + "        new helper_class().work();\n    }\n}\n\nclass helper_class {\n    void work() {\n"
                + "        int unused = 1;\n    }\n}\n");
        assertTrue(result.getCompilationSuccessful());
        assertEquals(1, issues(result, "QLT-03").size(), TestSupport.describe(result));
        assertEquals(1, issues(result, "VAR-01").size(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-ENG-12: file name that does not match the public class produces a warning")
    void filenameMismatch() {
        String source = "/** Calc. */\npublic class Calculator {\n}\n";
        AnalysisResult result = new AnalysisEngine().analyze(new AnalysisRequest("Main.java", source, null));
        assertEquals("Calculator", result.getAnalyzedClassName());
        assertTrue(result.getCompilationSuccessful());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("Calculator.java")));
    }

    @Test
    @DisplayName("TC-ENG-13: submitted code is never executed")
    void codeIsNotExecuted() {
        // If the analyzer ran this program, the static initializer would stop the test JVM
        AnalysisResult result = analyze("/** Exit. */\npublic class Test {\n    static {\n        System.exit(3);\n    }\n}\n");
        assertTrue(result.getCompilationSuccessful());
    }

    @Test
    @DisplayName("TC-ENG-14: Windows line endings keep the correct line numbers")
    void windowsLineEndings() {
        AnalysisResult result = analyze(inMethod("        int unusedNumber = 50;").replace("\n", "\r\n"));
        assertEquals(5, issues(result, "VAR-01").get(0).getLine());
    }

    @Test
    @DisplayName("TC-ENG-15: the JSON output contains the fields used by the backend")
    void jsonOutput() {
        AnalysisResult result = analyze(inMethod("        int result = 10 / 0;\n        System.out.println(result);"));
        JsonObject json = new Gson().toJsonTree(result).getAsJsonObject();
        assertEquals("completed", json.get("status").getAsString());
        JsonObject issue = json.getAsJsonArray("issues").get(0).getAsJsonObject();
        for (String field : List.of("id", "ruleId", "relatedRules", "title", "category", "categoryKey", "severity",
                "confidence", "line", "column", "description", "whyItMatters", "suggestion", "source")) {
            assertTrue(issue.has(field), "missing field " + field);
        }
    }

    @Test
    @DisplayName("TC-ENG-16: missing settings fall back to the documented defaults")
    void defaultSettings() {
        AnalysisRequest request = new AnalysisRequest("Test.java", "public class Test {}", null);
        AnalysisSettings settings = request.getSettings();
        assertEquals(3, settings.getMaxNestingDepth());
        assertEquals(30, settings.getMaxMethodLines());
        assertEquals(5, settings.getMaxParameters());
        assertEquals(4, settings.getMinDuplicateStatements());
    }

    @Test
    @DisplayName("TC-ENG-17: code nested too deeply gives a partial result with a clear warning, not an error")
    void deepNesting() {
        // 20,000 levels overflow the stack of the parser on every usual stack size
        String nested = "(".repeat(20000) + "1" + ")".repeat(20000);
        AnalysisResult result = analyze("/** Test class. */\npublic class Test {\n    int value = " + nested + ";\n}\n");

        assertEquals("partial", result.getStatus());
        assertNull(result.getErrorMessage());
        assertFalse(result.isAstAnalysisCompleted());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("nested too deeply")), result.getWarnings().toString());
        assertTrue(result.getWarnings().stream().noneMatch(w -> w.contains("because of syntax errors")), result.getWarnings().toString());
        assertEquals(14, result.getSkippedChecks().size());
    }

    @Test
    @DisplayName("TC-ENG-18: code that is nested deeply, but within the limit, is still analyzed completely")
    void moderateNesting() {
        String nested = "(".repeat(100) + "1" + ")".repeat(100);
        AnalysisResult result = analyze("/** Test class. */\npublic class Test {\n    int value = " + nested + ";\n}\n");
        assertEquals("completed", result.getStatus());
        assertTrue(result.isAstAnalysisCompleted());
    }
}
