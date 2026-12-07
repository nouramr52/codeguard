package com.codeguard;

import com.codeguard.model.AnalysisResult;
import com.codeguard.model.Issue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.codeguard.TestSupport.FIRST_BODY_LINE;
import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.inClass;
import static com.codeguard.TestSupport.inMethod;
import static com.codeguard.TestSupport.issues;
import static com.codeguard.TestSupport.issuesCovering;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for Category 2: Variable and Data Handling Defects (Student 2).
 */
class VariableAnalyzerTest {

    // ----------------------------------------------------------------- VAR-01 / VAR-04

    @Test
    @DisplayName("TC-VAR-01-P1: unused local variable is reported once and covers VAR-04")
    void unusedVariable() {
        AnalysisResult result = analyze(inMethod("        int unusedNumber = 50;"));
        List<Issue> found = issues(result, "VAR-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        Issue issue = found.get(0);
        assertEquals(FIRST_BODY_LINE, issue.getLine());
        assertEquals(Issue.LOW, issue.getSeverity());
        assertTrue(issue.getRelatedRules().contains("VAR-04"));
        // VAR-04 shares the detection logic, so there must not be a second finding
        assertEquals(1, issuesCovering(result, "VAR-04").size());
    }

    @Test
    @DisplayName("TC-VAR-01-P2: variable that is only assigned but never read")
    void assignedButNeverRead() {
        AnalysisResult result = analyze(inMethod("        int total = 0;\n        total = 5;\n        total++;"));
        List<Issue> found = issues(result, "VAR-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertTrue(found.get(0).getDescription().contains("never read"));
    }

    @Test
    @DisplayName("TC-VAR-01-N1: used variables and fields are not reported")
    void usedVariablesNotReported() {
        AnalysisResult result = analyze(inClass("    private int counter;\n"
                + "    /** Runs. */\n    public void run() {\n        int value = 5;\n        counter = value * 2;\n    }"));
        assertTrue(issues(result, "VAR-01").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-VAR-01-E1: shadowing - a field with the same name in an inner class does not count as a use")
    void shadowedNameIsNotAUse() {
        AnalysisResult result = analyze(inMethod(
                "        int value = 10;\n"
                        + "        Runnable task = new Runnable() {\n"
                        + "            int value = 5;\n"
                        + "            @Override\n"
                        + "            public void run() {\n"
                        + "                System.out.println(value);\n"
                        + "            }\n"
                        + "        };\n"
                        + "        task.run();"));
        List<Issue> found = issues(result, "VAR-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Unused variable 'value'", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-VAR-01-E2: nested scopes - variables with the same name in separate blocks")
    void nestedScopes() {
        AnalysisResult result = analyze(inMethod(
                "        if (input > 0) {\n            int temp = 1;\n            System.out.println(temp);\n        }\n"
                        + "        if (input < 0) {\n            int temp = 2;\n        }"));
        List<Issue> found = issues(result, "VAR-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 5, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-VAR-01-E3: variable used only inside an anonymous class or lambda is used")
    void usedInsideLambda() {
        AnalysisResult result = analyze(inMethod(
                "        int limit = 3;\n        Runnable task = () -> System.out.println(limit);\n        task.run();"));
        assertTrue(issues(result, "VAR-01").isEmpty(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- VAR-02

    @Test
    @DisplayName("TC-VAR-02-P1: undefined variable")
    void undefinedVariable() {
        AnalysisResult result = analyze(inMethod("        System.out.println(total);"));
        List<Issue> found = issues(result, "VAR-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
        assertEquals(Issue.SOURCE_COMPILER, found.get(0).getSource());
        assertTrue(found.get(0).getTitle().contains("total"));
    }

    @Test
    @DisplayName("TC-VAR-02-N1: variable declared in scope is not undefined")
    void definedVariable() {
        AnalysisResult result = analyze(inMethod("        int total = 5;\n        System.out.println(total);"));
        assertTrue(issues(result, "VAR-02").isEmpty());
    }

    @Test
    @DisplayName("TC-VAR-02-E1: variable used outside the block where it was declared")
    void variableOutOfScope() {
        AnalysisResult result = analyze(inMethod(
                "        if (input > 0) {\n            int inner = 1;\n            System.out.println(inner);\n        }\n"
                        + "        System.out.println(inner);"));
        List<Issue> found = issues(result, "VAR-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 4, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-VAR-02-E2: unknown external class is a warning, not an undefined-variable defect")
    void externalDependencyIsWarning() {
        AnalysisResult result = analyze("import org.apache.commons.lang3.StringUtils;\n"
                + inMethod("        System.out.println(StringUtils.isEmpty(\"x\"));"));
        assertTrue(issues(result, "VAR-02").isEmpty(), TestSupport.describe(result));
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("External libraries")), result.getWarnings().toString());
    }

    // ----------------------------------------------------------------- VAR-03

    @Test
    @DisplayName("TC-VAR-03-P1: local variable read before initialization (reported once)")
    void uninitializedVariable() {
        AnalysisResult result = analyze(inMethod("        int number;\n        System.out.println(number);"));
        List<Issue> found = issues(result, "VAR-03");
        // Both the compiler and the AST check find it; only one finding may remain
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
        assertEquals(Issue.SOURCE_COMPILER, found.get(0).getSource());
        assertEquals("int number = 0;", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-VAR-03-N1: fields have default values and are not reported")
    void fieldsAreInitializedByDefault() {
        AnalysisResult result = analyze(inClass("    private int count;\n"
                + "    /** Prints. */\n    public void print() {\n        System.out.println(count);\n    }"));
        assertTrue(issues(result, "VAR-03").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-VAR-03-E1: variable assigned in both branches is initialized")
    void assignedInAllBranches() {
        AnalysisResult result = analyze(inMethod(
                "        int sign;\n        if (input > 0) {\n            sign = 1;\n        } else {\n            sign = -1;\n        }\n"
                        + "        System.out.println(sign);"));
        assertTrue(issues(result, "VAR-03").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-VAR-03-E2: variable assigned in only one branch is reported by flow analysis")
    void assignedInOneBranch() {
        AnalysisResult result = analyze(inMethod(
                "        int sign;\n        if (input > 0) {\n            sign = 1;\n        }\n        System.out.println(sign);"));
        assertEquals(1, issues(result, "VAR-03").size(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- VAR-05

    @Test
    @DisplayName("TC-VAR-05-P1: String assigned to int")
    void incompatibleTypes() {
        AnalysisResult result = analyze(inMethod("        int age = \"Twenty\";\n        System.out.println(age);"));
        List<Issue> found = issues(result, "VAR-05");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.HIGH, found.get(0).getSeverity());
        assertTrue(found.get(0).getDescription().contains("String"));
        assertTrue(found.get(0).getSuggestion().contains("Integer.parseInt"));
    }

    @Test
    @DisplayName("TC-VAR-05-N1: compatible assignments, including widening, are valid")
    void compatibleTypes() {
        AnalysisResult result = analyze(inMethod("        int age = 20;\n        long big = age;\n        double ratio = age;\n"
                + "        String text = \"Age \" + age;\n        System.out.println(big + ratio + text);"));
        assertTrue(issues(result, "VAR-05").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-VAR-05-E1: comparing incompatible operand types")
    void incompatibleOperands() {
        AnalysisResult result = analyze(inMethod("        String name = \"a\";\n        if (name == 5) {\n            System.out.println(name);\n        }"));
        assertEquals(1, issues(result, "VAR-05").size(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- VAR-06

    @Test
    @DisplayName("TC-VAR-06-P1: explicit cast from double to int")
    void unsafeCast() {
        AnalysisResult result = analyze(inMethod("        double price = 19.99;\n        int roundedPrice = (int) price;\n"
                + "        System.out.println(roundedPrice);"));
        List<Issue> found = issues(result, "VAR-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
        assertEquals(Issue.POTENTIAL, found.get(0).getConfidence());
        assertTrue(found.get(0).getDescription().contains("fractional part"));
    }

    @Test
    @DisplayName("TC-VAR-06-P2: implicit lossy conversion is reported by the compiler")
    void implicitLossyConversion() {
        AnalysisResult result = analyze(inMethod("        double price = 2.5;\n        int whole = price;\n        System.out.println(whole);"));
        List<Issue> found = issues(result, "VAR-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.SOURCE_COMPILER, found.get(0).getSource());
    }

    @Test
    @DisplayName("TC-VAR-06-N1: widening casts, constants that fit and explicit rounding are safe")
    void safeConversions() {
        AnalysisResult result = analyze(inMethod("        int count = 10;\n        double asDouble = (double) count;\n"
                + "        byte small = (byte) 10;\n        int rounded = (int) Math.round(asDouble);\n"
                + "        char letter = (char) 65;\n        System.out.println(asDouble + small + rounded + letter);"));
        assertTrue(issues(result, "VAR-06").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-VAR-06-E1: long to int cast explains overflow and suggests Math.toIntExact")
    void longToIntOverflow() {
        AnalysisResult result = analyze(inMethod("        long population = 8000000000L;\n        int people = (int) population;\n"
                + "        System.out.println(people);"));
        List<Issue> found = issues(result, "VAR-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertTrue(found.get(0).getDescription().contains("overflow"));
        assertTrue(found.get(0).getExampleFix().contains("Math.toIntExact"));
    }
}
