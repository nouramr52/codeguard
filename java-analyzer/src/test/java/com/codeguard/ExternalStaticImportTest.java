package com.codeguard;

import com.codeguard.model.AnalysisResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.describe;
import static com.codeguard.TestSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Static imports from libraries that CodeGuard does not have (for example JUnit) must be treated like
 * other external dependencies: a warning, never a compiler defect. Real errors in the same file are still reported.
 */
class ExternalStaticImportTest {

    private static String source(String imports, String body) {
        return imports + "\n"
                + "/** Test class. */\n"
                + "public class Test {\n"
                + "    /** Test method. @param input a value */\n"
                + "    public void run(int input) {\n"
                + body + "\n"
                + "    }\n"
                + "}\n";
    }

    @Test
    @DisplayName("TC-CMP-EXT-1: a single static import from a missing library gives a warning, not a defect")
    void singleStaticImport() {
        AnalysisResult result = analyze(source(
                "import static org.example.Assertions.assertEquals;", "        assertEquals(2, 1 + input);"));
        assertTrue(issues(result, "CMP-01").isEmpty(), describe(result));
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("assertEquals")), result.getWarnings().toString());
    }

    @Test
    @DisplayName("TC-CMP-EXT-2: a wildcard static import from a missing library hides the unresolved method calls")
    void wildcardStaticImport() {
        AnalysisResult result = analyze(source(
                "import static org.example.Assertions.*;", "        assertEquals(2, 1 + input);\n        assertTrue(input > 0);"));
        assertTrue(issues(result, "CMP-01").isEmpty(), describe(result));
        assertTrue(issues(result, "VAR-02").isEmpty(), describe(result));
    }

    @Test
    @DisplayName("TC-CMP-EXT-3: a statically imported constant from a missing library is not an undefined variable")
    void staticImportedConstant() {
        AnalysisResult result = analyze(source(
                "import static org.example.Limits.MAX_VALUE;", "        int copy = MAX_VALUE + input;\n        System.out.println(copy);"));
        assertTrue(issues(result, "VAR-02").isEmpty(), describe(result));
        assertTrue(issues(result, "CMP-01").isEmpty(), describe(result));
    }

    @Test
    @DisplayName("TC-CMP-EXT-4: a method that is not statically imported is still reported as undefined")
    void otherUndefinedMethodStillReported() {
        AnalysisResult result = analyze(source(
                "import static org.example.Assertions.assertEquals;", "        assertEquals(2, 1 + input);\n        undefinedCall();"));
        assertEquals(1, issues(result, "CMP-01").size(), describe(result));
        assertEquals("Undefined method", issues(result, "CMP-01").get(0).getTitle());
        assertTrue(issues(result, "CMP-01").get(0).getDescription().contains("undefinedCall"));
    }

    @Test
    @DisplayName("TC-CMP-EXT-5: a real error in the same file is still reported next to a missing static import")
    void realErrorStillReported() {
        AnalysisResult result = analyze(source(
                "import static org.example.Assertions.assertEquals;", "        int count = \"text\";\n        assertEquals(1, count);"));
        assertEquals(1, issues(result, "VAR-05").size(), describe(result));
    }

    @Test
    @DisplayName("TC-CMP-EXT-6: a static import from the standard library still compiles without findings")
    void standardLibraryStaticImport() {
        AnalysisResult result = analyze(source(
                "import static java.lang.Math.max;", "        System.out.println(max(input, 1));"));
        assertTrue(issues(result, "CMP-01").isEmpty(), describe(result));
        assertTrue(result.getWarnings().isEmpty(), result.getWarnings().toString());
    }

    @Test
    @DisplayName("TC-CMP-EXT-7: a misspelled standard-library static import is not silently accepted")
    void misspelledStandardLibraryStaticImport() {
        AnalysisResult result = analyze(source(
                "import static java.lang.Math.maxx;", "        System.out.println(maxx(input, 1));"));
        // The member does not exist in a class that does exist: this is a real error, not a missing library
        assertEquals(1, issues(result, "CMP-01").stream().filter(i -> i.getLine() == 1).count(), describe(result));
    }

    @Test
    @DisplayName("TC-CMP-EXT-8: case labels of a switch on a type that is not available are not undefined variables")
    void caseLabelsOfUnavailableEnum() {
        AnalysisResult colon = analyze(source("import org.example.Status;",
                "        Status status = null;\n        switch (status) {\n            case ACTIVE:\n                input++;\n                break;\n            default:\n                break;\n        }"));
        assertTrue(issues(colon, "VAR-02").isEmpty(), describe(colon));
        assertTrue(issues(colon, "CMP-01").isEmpty(), describe(colon));
        AnalysisResult arrow = analyze(source("import org.example.Status;",
                "        Status status = null;\n        switch (status) {\n            case ACTIVE -> input++;\n            case CLOSED, ARCHIVED -> input--;\n            default -> { }\n        }"));
        assertTrue(issues(arrow, "VAR-02").isEmpty(), describe(arrow));
        assertTrue(arrow.getWarnings().stream().anyMatch(w -> w.contains("ACTIVE")), arrow.getWarnings().toString());
    }

    @Test
    @DisplayName("TC-CMP-EXT-9: a type from another file of the same package gives the same result")
    void caseLabelsOfSamePackageEnum() {
        AnalysisResult result = analyze(source("",
                "        Priority priority = null;\n        switch (priority) {\n            case HIGH:\n                input++;\n                break;\n            default:\n                break;\n        }"));
        assertTrue(issues(result, "VAR-02").isEmpty(), describe(result));
    }

    @Test
    @DisplayName("TC-CMP-EXT-10: a misspelled case label of an enum in the same file, and ordinary undefined variables, are still reported")
    void realUndefinedNamesStillReported() {
        AnalysisResult label = analyze(source("",
                "        Mode mode = Mode.FAST;\n        switch (mode) {\n            case SLOW:\n                input++;\n                break;\n            default:\n                break;\n        }")
                .replace("/** Test class. */", "enum Mode { FAST }\n/** Test class. */"));
        assertFalse(label.getIssues().stream().noneMatch(i -> i.getLine() >= 1 && i.getRuleId().matches("VAR-02|CMP-01")), describe(label));
        AnalysisResult variable = analyze(source("import org.example.Status;", "        Status status = null;\n        int total = count + input;"));
        assertEquals(1, issues(variable, "VAR-02").size(), describe(variable));
    }
}
