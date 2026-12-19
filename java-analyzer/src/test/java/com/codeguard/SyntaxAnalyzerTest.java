package com.codeguard;

import com.codeguard.analyzer.SyntaxAnalyzer;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.CompilerDiagnostic;
import com.codeguard.model.Issue;
import com.codeguard.util.DelimiterScanner;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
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

    @Test
    @DisplayName("TC-SYN-SCAN-2: a balanced file has no missing or extra braces and no suspicious block")
    void delimiterScannerBalanced() {
        DelimiterScanner scanner = new DelimiterScanner("class A {\n    void b() {\n        if (x) {\n        }\n    }\n}\n");
        assertEquals(0, scanner.missingClosingBraces());
        assertEquals(0, scanner.extraClosingBraces());
        assertEquals(0, scanner.getSuspiciousBraceLine());
    }

    // ----------------------------------------------------------------- more SYN-01 cases

    @Test
    @DisplayName("TC-SYN-01-P3: else without a matching if")
    void elseWithoutIf() {
        AnalysisResult result = analyze(inMethod("        int value = 1;\n        else {\n            value = 2;\n        }"));
        List<Issue> found = issues(result, "SYN-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("'else' without matching 'if'", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE + 1, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-01-P4: a method placed after an extra closing brace is reported as outside the class")
    void extraClosingBrace() {
        AnalysisResult result = analyze("/** Test class. */\n"
                + "public class Test {\n"
                + "    /** Runs. */\n"
                + "    public void run() {\n"
                + "    }\n"
                + "}\n"
                + "    /** Stops. */\n"
                + "    public void stop() {\n"
                + "    }\n"
                + "}\n");
        List<Issue> found = issues(result, "SYN-01");
        assertFalse(found.isEmpty(), TestSupport.describe(result));
        assertEquals("Code outside of a class or extra closing brace", found.get(0).getTitle());
        assertEquals(8, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-01-E2: the suggested semicolon fix ignores a trailing line comment")
    void semicolonFixIgnoresComment() {
        AnalysisResult result = analyze(inMethod("        int number = 10 // the start value\n        System.out.println(number);"));
        List<Issue> found = issues(result, "SYN-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("int number = 10;", found.get(0).getExampleFix());
    }

    // ----------------------------------------------------------------- more SYN-02 cases

    @Test
    @DisplayName("TC-SYN-02-P3: unclosed character literal")
    void unclosedCharacterLiteral() {
        AnalysisResult result = analyze(inMethod("        char letter = 'a;\n        System.out.println(letter);"));
        List<Issue> found = issues(result, "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Invalid or unclosed character literal", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-02-P4: unclosed block comment")
    void unclosedComment() {
        AnalysisResult result = analyze(inMethod("        /* this comment is never closed\n        int value = 1;"));
        List<Issue> found = issues(result, "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Unclosed comment", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-02-P5: unclosed text block")
    void unclosedTextBlock() {
        AnalysisResult result = analyze(inMethod("        String text = \"\"\"\n        hello;"));
        List<Issue> found = issues(result, "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Unclosed text block", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    // ----------------------------------------------------------------- corrected-line suggestions

    @Test
    @DisplayName("TC-SYN-FIX-1: unclosed string fix closes the quote before the final semicolon, or at the end of the line")
    void closeStringFix() {
        List<Issue> withSemicolon = issues(analyze(inMethod("        String text = \"abc;")), "SYN-02");
        assertEquals(1, withSemicolon.size());
        assertEquals("String text = \"abc\";", withSemicolon.get(0).getExampleFix());

        List<Issue> withoutSemicolon = issues(analyze(inMethod("        String text = \"abc")), "SYN-02");
        assertEquals(1, withoutSemicolon.size());
        assertEquals("String text = \"abc\"", withoutSemicolon.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-SYN-FIX-2: missing parenthesis fix puts every missing ')' before the semicolon and ignores brackets in strings")
    void closeParenthesesFix() {
        List<Issue> found = issues(analyze(inMethod("        System.out.println(\"(\" + (1 + 2;")), "SYN-02");
        assertEquals(1, found.size());
        assertEquals("System.out.println(\"(\" + (1 + 2));", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-SYN-FIX-3: missing ')' before an opening brace is added before the brace")
    void closeParenthesisBeforeBrace() {
        List<Issue> found = issues(analyze(inMethod("        if (input > 1 {\n            input = 0;\n        }")), "SYN-02");
        assertEquals(1, found.size(), TestSupport.describe(analyze(inMethod("        if (input > 1 {\n            input = 0;\n        }"))));
        assertEquals("if (input > 1) {", found.get(0).getExampleFix());
    }

    @Test
    @DisplayName("TC-SYN-FIX-4: a '//' inside a string is not mistaken for a comment when the semicolon fix is built")
    void semicolonFixKeepsUrlInString() {
        List<Issue> found = issues(analyze(inMethod("        String url = \"http://example.com\"\n        System.out.println(url);")), "SYN-01");
        assertEquals(1, found.size());
        assertEquals("String url = \"http://example.com\";", found.get(0).getExampleFix());
    }

    // ----------------------------------------------------------------- other compiler messages

    @Test
    @DisplayName("TC-SYN-03-P4: an expression that is not a statement is reported as an invalid statement")
    void invalidStatement() {
        List<Issue> found = issues(analyze(inMethod("        5 + 3;")), "SYN-03");
        assertEquals(1, found.size());
        assertEquals("Invalid statement", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-03-P5: a declaration without a name inside a class asks for a name")
    void nameExpected() {
        List<Issue> found = issues(analyze(inClass("    int ;")), "SYN-03");
        assertFalse(found.isEmpty());
        assertEquals("Invalid declaration: name expected", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-SYN-02-P6: a missing value after '=' is an incomplete expression")
    void incompleteExpression() {
        List<Issue> found = issues(analyze(inMethod("        int value = ;")), "SYN-02");
        assertEquals(1, found.size());
        assertEquals("Incomplete or invalid expression", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-SYN-01-P5: a class declared without its opening brace asks for an opening brace")
    void missingOpeningBrace() {
        AnalysisResult result = analyze("/** Test class. */\npublic class Test\n    int value;\n}\n");
        List<Issue> found = issues(result, "SYN-01");
        assertFalse(found.isEmpty(), TestSupport.describe(result));
        assertEquals("Missing opening brace", found.get(0).getTitle(), TestSupport.describe(result));
        assertTrue(found.get(0).getSuggestion().contains("{"));
    }

    @Test
    @DisplayName("TC-SYN-DIAG-1: a compiler diagnostic keeps only the first message line as its short message and tolerates nulls")
    void compilerDiagnostic() {
        CompilerDiagnostic diagnostic = new CompilerDiagnostic("compiler.err.cant.resolve", "cannot find symbol\n  symbol: variable x", 3, 9);
        assertEquals("cannot find symbol", diagnostic.getShortMessage());
        assertEquals("compiler.err.cant.resolve at 3:9 cannot find symbol", diagnostic.toString());

        CompilerDiagnostic empty = new CompilerDiagnostic(null, null, 1, 1);
        assertEquals("", empty.getCode());
        assertEquals("", empty.getMessage());
        assertEquals("", empty.getShortMessage());
    }

    // ----------------------------------------------------------------- limits and fallback

    @Test
    @DisplayName("TC-SYN-CAP-1: at most 15 syntax findings are reported")
    void syntaxFindingsAreCapped() {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            body.append("        int value").append(i).append(" = ").append(i).append("\n");
        }
        AnalysisResult result = analyze(inMethod(body.toString().stripTrailing()));
        long syntaxIssues = result.getIssues().stream().filter(i -> i.getRuleId().startsWith("SYN")).count();
        assertEquals(15, syntaxIssues, TestSupport.describe(result));
    }

    /** Parses with JavaParser only (what the engine does when no compiler is available). */
    private static List<Issue> fallbackIssues(String source) {
        ParseResult<CompilationUnit> parsed = new JavaParser().parse(source);
        assertFalse(parsed.isSuccessful());
        return new SyntaxAnalyzer().analyzeParserProblems(parsed.getProblems());
    }

    @Test
    @DisplayName("TC-SYN-PARSER-1: the JavaParser fallback reports a missing semicolon as SYN-01")
    void parserFallbackSemicolon() {
        List<Issue> found = fallbackIssues(inMethod("        int number = 10\n        System.out.println(number);"));
        assertEquals("SYN-01", found.get(0).getRuleId());
        assertEquals("Missing semicolon", found.get(0).getTitle());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-PARSER-2: the JavaParser fallback reports an unclosed parenthesis as SYN-02")
    void parserFallbackParenthesis() {
        List<Issue> found = fallbackIssues(inMethod("        System.out.println((1 + 2);"));
        assertEquals("SYN-02", found.get(0).getRuleId());
        assertEquals(FIRST_BODY_LINE, found.get(0).getLine());
    }

    @Test
    @DisplayName("TC-SYN-PARSER-3: the JavaParser fallback reports a missing closing brace as SYN-01")
    void parserFallbackBrace() {
        List<Issue> found = fallbackIssues("public class Test {\n    void run() {\n        if (true) {\n        }\n}\n");
        assertEquals("SYN-01", found.get(0).getRuleId());
        assertEquals("Missing brace", found.get(0).getTitle());
    }

    @Test
    @DisplayName("TC-SYN-PARSER-4: the JavaParser fallback reports an unclosed string as SYN-02 and other errors as SYN-03")
    void parserFallbackStringAndDeclaration() {
        assertEquals("SYN-02", fallbackIssues(inMethod("        String text = \"abc;")).get(0).getRuleId());
        assertEquals("SYN-03", fallbackIssues(inMethod("        int = 5;")).get(0).getRuleId());
    }
}
