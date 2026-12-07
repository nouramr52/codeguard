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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for Category 3: Logic and Programming Defects (Student 3).
 */
class LogicAnalyzerTest {

    // ----------------------------------------------------------------- LOG-01

    @Test
    @DisplayName("TC-LOG-01-P1: assignment inside an if condition")
    void assignmentInCondition() {
        AnalysisResult result = analyze(inMethod("        boolean isReady = false;\n"
                + "        if (isReady = true) {\n            System.out.println(\"Ready\");\n        }"));
        List<Issue> found = issues(result, "LOG-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
        assertEquals(Issue.DEFINITE, found.get(0).getConfidence());
        assertEquals("if (isReady) {", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-LOG-01-P2: contradictory range condition")
    void contradictoryCondition() {
        AnalysisResult result = analyze(inMethod("        if (input > 65 && input < 18) {\n            System.out.println(input);\n        }"));
        List<Issue> found = issues(result, "LOG-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Contradictory condition", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-LOG-01-P3: expression compared with itself (labeled Potential)")
    void selfComparison() {
        AnalysisResult result = analyze(inMethod("        int limit = 5;\n        if (limit == limit) {\n            System.out.println(limit);\n        }"));
        List<Issue> found = issues(result, "LOG-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.POTENTIAL, found.get(0).getConfidence());
    }

    @Test
    @DisplayName("TC-LOG-01-P4: strings compared with ==")
    void stringReferenceComparison() {
        AnalysisResult result = analyze(inMethod("        String name = String.valueOf(input);\n"
                + "        if (name == \"admin\") {\n            System.out.println(name);\n        }"));
        List<Issue> found = issues(result, "LOG-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("\"admin\".equals(name)", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-LOG-01-N1: normal comparisons and range checks are not reported")
    void validConditions() {
        AnalysisResult result = analyze(inMethod("        String name = String.valueOf(input);\n"
                + "        if (input > 18 && input < 65) {\n            System.out.println(input);\n        }\n"
                + "        if (name.equals(\"admin\") || input == 0) {\n            System.out.println(name);\n        }"));
        assertTrue(issues(result, "LOG-01").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-01-E1: comparing with null and assignment inside a larger condition are allowed")
    void assignmentInsideComparisonIsAllowed() {
        AnalysisResult result = analyze(inMethod("        java.util.Iterator<String> items = java.util.List.of(\"a\").iterator();\n"
                + "        String item;\n        while (items.hasNext() && (item = items.next()) != null) {\n"
                + "            System.out.println(item);\n        }"));
        assertTrue(issues(result, "LOG-01").isEmpty(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- LOG-02

    @Test
    @DisplayName("TC-LOG-02-P1: statement after return is unreachable (compiler and AST merged)")
    void codeAfterReturn() {
        AnalysisResult result = analyze(inClass("    /** @return ten */\n    public int deadCode() {\n"
                + "        return 10;\n        System.out.println(\"Unreachable\");\n    }"));
        List<Issue> found = issues(result, "LOG-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(6, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-LOG-02-P2: if (false) block is dead code")
    void ifFalseIsDeadCode() {
        AnalysisResult result = analyze(inMethod("        if (false) {\n            System.out.println(\"never\");\n        }"));
        List<Issue> found = issues(result, "LOG-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertTrue(found.get(0).getRelatedRules().contains("LOG-01"));
        assertTrue(issues(result, "LOG-01").isEmpty(), "if (false) must not be reported twice");
    }

    @Test
    @DisplayName("TC-LOG-02-N1: return at the end of a block is not dead code")
    void returnAtEnd() {
        AnalysisResult result = analyze(inClass("    /** @param x v @return r */\n    public int value(int x) {\n"
                + "        if (x > 0) {\n            return 1;\n        }\n        return 0;\n    }"));
        assertTrue(issues(result, "LOG-02").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-02-E1: statement after throw is unreachable")
    void codeAfterThrow() {
        AnalysisResult result = analyze(inMethod("        throw new IllegalStateException(\"stop\");\n        // comment\n"
                + "        System.out.println(\"never\");"));
        List<Issue> found = issues(result, "LOG-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 2, found.get(0).getLine());
    }

    // ----------------------------------------------------------------- LOG-03

    @Test
    @DisplayName("TC-LOG-03-P1: empty if block")
    void emptyIf() {
        AnalysisResult result = analyze(inMethod("        if (input > 18) {\n        }"));
        List<Issue> found = issues(result, "LOG-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
        assertEquals(Issue.MEDIUM, found.get(0).getSeverity());
    }

    @Test
    @DisplayName("TC-LOG-03-P2: empty else block and semicolon after if")
    void emptyElseAndSemicolon() {
        AnalysisResult result = analyze(inMethod("        if (input > 1) {\n            System.out.println(1);\n        } else {\n        }\n"
                + "        if (input > 2);\n        System.out.println(2);"));
        List<Issue> found = issues(result, "LOG-03");
        assertEquals(2, found.size(), TestSupport.describe(result));
        assertEquals("Empty else branch", found.get(0).getTitle());
        assertEquals("Semicolon after if condition", found.get(1).getTitle());
    }

    @Test
    @DisplayName("TC-LOG-03-N1: branches with statements are not reported")
    void nonEmptyBranches() {
        AnalysisResult result = analyze(inMethod("        if (input > 18) {\n            System.out.println(\"adult\");\n"
                + "        } else {\n            System.out.println(\"minor\");\n        }"));
        assertTrue(issues(result, "LOG-03").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-03-E1: branch with only a comment is a low-severity potential issue")
    void commentOnlyBranch() {
        AnalysisResult result = analyze(inMethod("        if (input > 18) {\n            // nothing to do yet\n        }"));
        List<Issue> found = issues(result, "LOG-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.POTENTIAL, found.get(0).getConfidence());
        assertEquals(Issue.LOW, found.get(0).getSeverity());
    }

    // ----------------------------------------------------------------- LOG-04

    @Test
    @DisplayName("TC-LOG-04-P1: while (true) without an exit")
    void whileTrueWithoutExit() {
        AnalysisResult result = analyze(inMethod("        while (true) {\n            System.out.println(\"Running\");\n        }"));
        List<Issue> found = issues(result, "LOG-04");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.DEFINITE, found.get(0).getConfidence());
    }

    @Test
    @DisplayName("TC-LOG-04-P2: loop variable never changes")
    void conditionNeverChanges() {
        AnalysisResult result = analyze(inMethod("        int i = 0;\n        while (i < 10) {\n            System.out.println(i);\n        }"));
        List<Issue> found = issues(result, "LOG-04");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
        assertTrue(found.get(0).getRelatedRules().contains("LOG-06"));
    }

    @Test
    @DisplayName("TC-LOG-04-N1: loops with break, return or an updated counter are not reported")
    void loopsWithValidExits() {
        AnalysisResult result = analyze(inMethod("        int i = 0;\n        while (i < 10) {\n            i++;\n        }\n"
                + "        while (true) {\n            if (input > 5) {\n                break;\n            }\n            input++;\n        }\n"
                + "        for (;;) {\n            return;\n        }"));
        assertTrue(issues(result, "LOG-04").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-04-E1: while (true) that calls other methods is only a potential infinite loop")
    void potentialInfiniteLoop() {
        AnalysisResult result = analyze(inClass("    /** Works. */\n    public void work() {\n"
                + "        while (true) {\n            process();\n        }\n    }\n"
                + "    private void process() {\n        System.out.println(\"x\");\n    }"));
        List<Issue> found = issues(result, "LOG-04");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.POTENTIAL, found.get(0).getConfidence());
    }

    @Test
    @DisplayName("TC-LOG-04-E2: break inside a nested loop does not exit the outer loop")
    void breakInNestedLoop() {
        AnalysisResult result = analyze(inMethod("        while (true) {\n            for (int k = 0; k < 3; k++) {\n"
                + "                break;\n            }\n        }"));
        assertEquals(1, issues(result, "LOG-04").size(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- LOG-05

    @Test
    @DisplayName("TC-LOG-05-P1: non-void method without return")
    void missingReturn() {
        AnalysisResult result = analyze(inClass("    /** @return a number */\n    public int getNumber() {\n"
                + "        int number = 10;\n    }"));
        List<Issue> found = issues(result, "LOG-05");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(6, found.get(0).getLine());
        assertTrue(found.get(0).getExampleFix().startsWith("return 0;"));
    }

    @Test
    @DisplayName("TC-LOG-05-P2: return missing on one path (compiler flow analysis)")
    void missingReturnOnOnePath() {
        AnalysisResult result = analyze(inClass("    /** @param x v @return sign */\n    public int sign(int x) {\n"
                + "        if (x > 0) {\n            return 1;\n        }\n    }"));
        assertEquals(1, issues(result, "LOG-05").size(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-05-N1: void methods and methods that always return are not reported")
    void voidAndCompleteMethods() {
        AnalysisResult result = analyze(inClass("    /** Prints. */\n    public void print() {\n        System.out.println(1);\n    }\n"
                + "    /** @param x v @return r */\n    public int abs(int x) {\n        if (x < 0) {\n            return -x;\n        } else {\n            return x;\n        }\n    }"));
        assertTrue(issues(result, "LOG-05").isEmpty(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- LOG-06

    @Test
    @DisplayName("TC-LOG-06-P1: counter moves away from the limit")
    void wrongDirection() {
        AnalysisResult result = analyze(inMethod("        for (int i = 0; i < 10; i--) {\n            System.out.println(i);\n        }"));
        List<Issue> found = issues(result, "LOG-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("for (int i = 0; i < 10; i++) {", found.get(0).getExampleFix());
        assertTrue(issues(result, "LOG-04").isEmpty(), "the same loop must not be reported twice");
    }

    @Test
    @DisplayName("TC-LOG-06-P2: off-by-one array loop with <=")
    void offByOne() {
        AnalysisResult result = analyze(inMethod("        int[] values = {1, 2, 3};\n"
                + "        for (int i = 0; i <= values.length; i++) {\n            System.out.println(values[i]);\n        }"));
        List<Issue> found = issues(result, "LOG-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Off-by-one loop condition", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-LOG-06-P3: loop that never runs and loop that skips its exit value")
    void neverRunsAndSkipsExit() {
        AnalysisResult result = analyze(inMethod("        for (int i = 0; i > 10; i++) {\n            System.out.println(i);\n        }\n"
                + "        for (int j = 0; j != 10; j += 3) {\n            System.out.println(j);\n        }"));
        List<Issue> found = issues(result, "LOG-06");
        assertEquals(2, found.size(), TestSupport.describe(result));
        assertEquals("Loop body never executes", found.get(0).getTitle());
        assertEquals("Loop counter skips the exit value", found.get(1).getTitle());
    }

    @Test
    @DisplayName("TC-LOG-06-N1: normal counting loops are not reported")
    void validLoops() {
        AnalysisResult result = analyze(inMethod("        int[] values = {1, 2, 3};\n"
                + "        for (int i = 0; i < values.length; i++) {\n            System.out.println(values[i]);\n        }\n"
                + "        for (int j = 10; j > 0; j -= 2) {\n            System.out.println(j);\n        }\n"
                + "        for (int k = 0; k != 10; k += 2) {\n            System.out.println(k);\n        }"));
        assertTrue(issues(result, "LOG-06").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-06-E1: for loop that updates the wrong variable")
    void updatesWrongVariable() {
        AnalysisResult result = analyze(inMethod("        int j = 0;\n        for (int i = 0; j < 10; i++) {\n            System.out.println(i);\n        }"));
        assertEquals(1, issues(result, "LOG-04").size(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- LOG-07

    @Test
    @DisplayName("TC-LOG-07-P1: integer division by literal zero is critical")
    void divisionByLiteralZero() {
        AnalysisResult result = analyze(inMethod("        int result = 10 / 0;\n        System.out.println(result);"));
        List<Issue> found = issues(result, "LOG-07");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.CRITICAL, found.get(0).getSeverity());
        assertEquals(Issue.DEFINITE, found.get(0).getConfidence());
    }

    @Test
    @DisplayName("TC-LOG-07-P2: division by a variable that is zero")
    void divisionByZeroVariable() {
        AnalysisResult result = analyze(inMethod("        int denominator = 0;\n        int result = 10 / denominator;\n"
                + "        System.out.println(result);"));
        List<Issue> found = issues(result, "LOG-07");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.CRITICAL, found.get(0).getSeverity());
        assertTrue(found.get(0).getExampleFix().startsWith("if (denominator != 0) {"));
    }

    @Test
    @DisplayName("TC-LOG-07-P3: counter that may still be zero after a loop is a possible division by zero")
    void possibleDivisionByZero() {
        AnalysisResult result = analyze(inMethod("        int count = 0;\n        for (int k = 0; k < input; k++) {\n            count++;\n        }\n"
                + "        int average = 100 / count;\n        System.out.println(average);"));
        List<Issue> found = issues(result, "LOG-07");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.POTENTIAL, found.get(0).getConfidence());
        assertEquals(Issue.MEDIUM, found.get(0).getSeverity());
    }

    @Test
    @DisplayName("TC-LOG-07-N1: guarded divisions are not reported")
    void guardedDivision() {
        AnalysisResult result = analyze(inMethod("        int denominator = 0;\n"
                + "        if (denominator != 0) {\n            System.out.println(10 / denominator);\n        }\n"
                + "        int other = 0;\n        int safe = other != 0 ? 10 / other : 0;\n"
                + "        int third = 0;\n        if (third == 0) {\n            return;\n        }\n"
                + "        System.out.println(safe + 10 / third + 10 / input);"));
        assertTrue(issues(result, "LOG-07").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-LOG-07-E1: floating-point division by zero is medium (Infinity, no exception)")
    void floatingPointDivision() {
        AnalysisResult result = analyze(inMethod("        double ratio = 5.0 / 0;\n        System.out.println(ratio);"));
        List<Issue> found = issues(result, "LOG-07");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(Issue.MEDIUM, found.get(0).getSeverity());
        assertTrue(found.get(0).getDescription().contains("Infinity"));
    }

    @Test
    @DisplayName("TC-LOG-07-E2: variable reassigned to a non-zero value before division")
    void reassignedBeforeDivision() {
        AnalysisResult result = analyze(inMethod("        int divisor = 0;\n        divisor = 4;\n"
                + "        System.out.println(20 / divisor);"));
        assertTrue(issues(result, "LOG-07").isEmpty(), TestSupport.describe(result));
    }
}
