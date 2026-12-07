package com.codeguard;

import com.codeguard.model.AnalysisResult;
import com.codeguard.model.Issue;
import com.codeguard.util.DelimiterScanner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.codeguard.TestSupport.FIRST_BODY_LINE;
import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.inClass;
import static com.codeguard.TestSupport.inMethod;
import static com.codeguard.TestSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for Category 1: Syntax and Compilation Defects (Student 1).
 */
class SyntaxAnalyzerTest {

    // ----------------------------------------------------------------- SYN-01

    @Test
    @DisplayName("TC-SYN-01-P1: missing semicolon is reported with location and fix")
    void missingSemicolon() {
        AnalysisResult result = analyze(inMethod("        int number = 10\n        System.out.println(number);"));
        List<Issue> found = issues(result, "SYN-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        Issue issue = found.get(0);
        assertEquals(FIRST_BODY_LINE, issue.getLine());
        assertEquals(Issue.HIGH, issue.getSeverity());
        assertEquals(Issue.SOURCE_COMPILER, issue.getSource());
        assertEquals("int number = 10;", issue.getExampleFix());
        assertTrue(issue.getSuggestion().contains(";"));
    }

    @Test
    @DisplayName("TC-SYN-01-P2: missing closing brace points to the unclosed block")
    void missingClosingBrace() {
        String source = "/** Test class. */\n"
                + "public class Test {\n"
                + "    /** Runs. */\n"
                + "    public void run(int age) {\n"
                + "        if (age > 18) {\n"
                + "            System.out.println(\"Adult\");\n"
                + "    }\n"
                + "\n"
                + "    /** Greets. */\n"
                + "    public void greet() {\n"
                + "    }\n"
                + "}\n";
        AnalysisResult result = analyze(source);
        List<Issue> found = issues(result, "SYN-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Missing closing brace", found.get(0).getTitle());
        assertEquals(5, found.get(0).getRelatedLine());
    }

    @Test
    @DisplayName("TC-SYN-01-N1: valid code produces no syntax issues")
    void validCodeHasNoSyntaxIssues() {
        AnalysisResult result = analyze(inMethod("        int number = 10;\n        System.out.println(number);"));
        assertTrue(issues(result, "SYN-01").isEmpty());
        assertTrue(result.getCompilationSuccessful());
    }

    @Test
    @DisplayName("TC-SYN-01-E1: braces and semicolons inside strings and comments are ignored")
    void bracesInStringsAndComments() {
        AnalysisResult result = analyze(inMethod(
                "        String text = \"{ ; } (\";  // { missing ; here\n"
                        + "        /* if (x) { */\n"
                        + "        System.out.println(text + '}');"));
        assertTrue(result.getIssues().stream().noneMatch(i -> i.getRuleId().startsWith("SYN")), TestSupport.describe(result));
        assertTrue(result.getCompilationSuccessful());
    }

    // ----------------------------------------------------------------- SYN-02

    @Test
    @DisplayName("TC-SYN-02-P1: unclosed string literal")
    void unclosedString() {
        AnalysisResult result = analyze(inMethod("        System.out.println(\"Hello);"));
        List<Issue> found = issues(result, "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Unclosed string literal", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
        assertEquals("System.out.println(\"Hello\");", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-SYN-02-P2: unclosed parenthesis")
    void unclosedParenthesis() {
        AnalysisResult result = analyze(inMethod("        int total = (5 + 3;\n        System.out.println(total);"));
        List<Issue> found = issues(result, "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("int total = (5 + 3);", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-SYN-02-N1: escaped quotes and parentheses inside a string are valid")
    void escapedQuotesAreValid() {
        AnalysisResult result = analyze(inMethod("        System.out.println(\"say \\\"hi\\\" (ok\");"));
        assertTrue(issues(result, "SYN-02").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-SYN-02-E1: unclosed parenthesis inside a comment is not an error")
    void parenthesisInComment() {
        AnalysisResult result = analyze(inMethod("        // System.out.println(\n        int value = 1;\n        System.out.println(value);"));
        assertTrue(issues(result, "SYN-02").isEmpty(), TestSupport.describe(result));
    }

    // ----------------------------------------------------------------- SYN-03

    @Test
    @DisplayName("TC-SYN-03-P1: variable declaration without a name")
    void declarationWithoutName() {
        AnalysisResult result = analyze(inMethod("        int = 10;"));
        List<Issue> found = issues(result, "SYN-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Invalid variable declaration", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
        // The follow-up "';' expected" error on the same line must not create a second finding
        assertEquals(1, result.getIssues().size(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-SYN-03-P2: method declaration without a return type")
    void methodWithoutReturnType() {
        AnalysisResult result = analyze(inClass("    /** Calculates. @param price p @return r */\n"
                + "    public calculateTotal(int price) {\n        return price * 2;\n    }"));
        List<Issue> found = issues(result, "SYN-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Invalid method declaration", found.get(0).getTitle());
        assertTrue(found.get(0).getExampleFix().contains("public void calculateTotal"));
    }

    @Test
    @DisplayName("TC-SYN-03-P3: duplicate variable declaration in the same scope")
    void duplicateDeclaration() {
        AnalysisResult result = analyze(inMethod("        int value = 1;\n        int value = 2;\n        System.out.println(value);"));
        List<Issue> found = issues(result, "SYN-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-03-N1: constructors without a return type are valid")
    void constructorIsValid() {
        AnalysisResult result = analyze(inClass("    private final int value;\n"
                + "    /** Creates it. @param value v */\n    public Test(int value) {\n        this.value = value;\n    }\n"
                + "    /** @return the value */\n    public int getValue() {\n        return value;\n    }"));
        assertTrue(issues(result, "SYN-03").isEmpty(), TestSupport.describe(result));
        assertTrue(result.getCompilationSuccessful());
    }

    // ----------------------------------------------------------------- incomplete analysis

    @Test
    @DisplayName("TC-SYN-INC-1: syntax errors make the analysis partial and are clearly labeled")
    void syntaxErrorsMakeAnalysisPartial() {
        AnalysisResult result = analyze(inMethod("        int number = 10\n        int unused = 5;"));
        assertEquals("partial", result.getStatus());
        assertFalse(result.isAstAnalysisCompleted());
        assertFalse(result.getCompilationSuccessful());
        assertTrue(result.getSkippedChecks().contains("VAR-01"));
        assertFalse(result.getWarnings().isEmpty());
    }

    @Test
    @DisplayName("TC-SYN-SCAN-1: delimiter scanner counts braces outside strings and comments")
    void delimiterScanner() {
        String source = "class A {\n    void b() {\n        if (x) {\n    }\n    String s = \"}}}\"; // }\n}\n";
        DelimiterScanner scanner = new DelimiterScanner(source);
        assertEquals(3, scanner.getOpenBraces());
        assertEquals(2, scanner.getCloseBraces());
        assertEquals(1, scanner.missingClosingBraces());
        assertEquals(3, scanner.getSuspiciousBraceLine());
    }
}
