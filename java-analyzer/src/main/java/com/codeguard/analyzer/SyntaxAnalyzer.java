package com.codeguard.analyzer;

import com.codeguard.model.CompilerDiagnostic;
import com.codeguard.model.Issue;
import com.codeguard.util.DelimiterScanner;
import com.github.javaparser.Problem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns syntax errors into checklist findings:
 * SYN-01 missing semicolons or braces, SYN-02 unclosed parentheses, brackets or quotes,
 * SYN-03 invalid variable or method declarations.
 *
 * The exact error positions come from the Java compiler. A {@link DelimiterScanner}
 * adds extra information, such as which "{" is probably never closed.
 */
public class SyntaxAnalyzer {

    /** Reporting dozens of follow-up errors is not useful; the first ones matter most. */
    private static final int MAX_SYNTAX_ISSUES = 15;

    /** Matches a line such as "int = 10;" where the variable name is missing. */
    private static final Pattern DECLARATION_WITHOUT_NAME =
            Pattern.compile("^\\s*(final\\s+)?(int|long|double|float|boolean|char|byte|short|String|var)\\s*=.*");

    private static final Pattern MEMBER_DECLARATION =
            Pattern.compile("^\\s*(public|private|protected|static)\\b.*");

    /**
     * Maps the compiler's syntax errors to issues. Only the first error on each line is kept,
     * because the others on the same line are usually consequences of the first one.
     */
    public List<Issue> analyze(String source, String[] lines, List<CompilerDiagnostic> syntaxErrors) {
        List<Issue> issues = new ArrayList<>();
        Set<Integer> linesWithIssues = new HashSet<>();
        DelimiterScanner scanner = new DelimiterScanner(source);

        for (CompilerDiagnostic error : syntaxErrors) {
            if (issues.size() >= MAX_SYNTAX_ISSUES) break;
            if (!linesWithIssues.add(error.getLine())) continue;

            Issue issue = mapSyntaxError(error, lineAt(lines, error.getLine()), scanner);
            // Later errors may be caused by the first one (the parser loses track after an error)
            if (!issues.isEmpty() && isLikelyFollowUpError(error)) {
                issue.setConfidence(Issue.POTENTIAL);
            }
            issues.add(issue.fromCompiler());
        }
        return issues;
    }

    private boolean isLikelyFollowUpError(CompilerDiagnostic error) {
        return error.getCode().equals("compiler.err.premature.eof")
                || error.getShortMessage().contains("class, interface, enum, or record expected");
    }

    private Issue mapSyntaxError(CompilerDiagnostic error, String lineText, DelimiterScanner scanner) {
        String code = error.getCode();
        String message = error.getShortMessage();
        int line = error.getLine();
        int column = error.getColumn();

        switch (code) {
            case "compiler.err.unclosed.str.lit":
                return new Issue("SYN-02", "Unclosed string literal", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("The string that starts at column " + column + " on line " + line
                                + " is never closed with a double quotation mark (\").")
                        .suggestion("Add the missing closing quotation mark at the end of the text.")
                        .exampleFix(closeStringLiteral(lineText));
            case "compiler.err.unclosed.char.lit":
            case "compiler.err.empty.char.lit":
            case "compiler.err.illegal.line.end.in.char.lit":
                return new Issue("SYN-02", "Invalid or unclosed character literal", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("The character literal on line " + line + " is not written correctly ("
                                + message + "). A char literal contains exactly one character between single quotes.")
                        .suggestion("Write the character as 'a', or use double quotes \"text\" for a String.");
            case "compiler.err.unclosed.comment":
                return new Issue("SYN-02", "Unclosed comment", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("A block comment that starts with /* on line " + line + " is never closed with */.")
                        .suggestion("Close the comment with */ so the code after it is compiled again.");
            case "compiler.err.unclosed.text.block":
                return new Issue("SYN-02", "Unclosed text block", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("A text block that starts with \"\"\" on line " + line + " is never closed.")
                        .suggestion("Close the text block with \"\"\".");
            case "compiler.err.premature.eof":
                return missingBraceIssue(line, column, scanner,
                        "The end of the file was reached while a block was still open.");
            case "compiler.err.not.stmt":
                if (DECLARATION_WITHOUT_NAME.matcher(lineText).matches()) {
                    return new Issue("SYN-03", "Invalid variable declaration", Issue.HIGH, Issue.DEFINITE, line, column)
                            .description("The declaration on line " + line + " has a type but no variable name: "
                                    + lineText.trim())
                            .suggestion("Write the variable name between the type and the equals sign.")
                            .exampleFix(lineText.trim().replaceFirst("\\s*=", " value ="));
                }
                return new Issue("SYN-03", "Invalid statement", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("Line " + line + " is not a valid Java statement: " + lineText.trim())
                        .suggestion("A statement must be a declaration, an assignment, a method call, "
                                + "an increment or a control structure. Check for a missing variable name or operator.");
            case "compiler.err.invalid.meth.decl.ret.type.req":
                return new Issue("SYN-03", "Invalid method declaration", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("The method declared on line " + line + " has no return type. "
                                + "Only constructors (with the same name as the class) may omit it.")
                        .suggestion("Add a return type such as void, int or String before the method name.")
                        .exampleFix(addVoidReturnType(lineText));
            case "compiler.err.else.without.if":
                return new Issue("SYN-01", "'else' without matching 'if'", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("The else on line " + line + " is not attached to an if statement. "
                                + "This is usually caused by a misplaced brace or a semicolon after the if condition.")
                        .suggestion("Check the braces of the preceding if statement and remove any ';' directly after its condition.");
            case "compiler.err.illegal.start.of.expr":
            case "compiler.err.illegal.start.of.stmt":
                if (MEMBER_DECLARATION.matcher(lineText).matches()) {
                    // A method declaration appears where a statement was expected
                    return missingBraceIssue(line, column, scanner,
                            "A declaration starts on line " + line + " while the previous method body is still open.");
                }
                return new Issue("SYN-02", "Incomplete or invalid expression", Issue.HIGH, Issue.DEFINITE, line, column)
                        .description("The expression on line " + line + " is incomplete (" + message
                                + "). A value, operand or closing delimiter is probably missing.")
                        .suggestion("Complete the expression, for example by adding the missing value after '=' "
                                + "or the missing closing parenthesis.");
            default:
                break;
        }

        if (code.startsWith("compiler.err.expected")) {
            return mapExpectedToken(message, line, column, lineText, scanner);
        }
        return new Issue("SYN-03", "Invalid declaration or statement", Issue.HIGH, Issue.DEFINITE, line, column)
                .description("The compiler reports: " + message + " (line " + line + ").")
                .suggestion("Check that the declaration follows Java syntax: modifiers, type, name and then the value or body.");
    }

    /** Handles messages such as "';' expected", "')' expected" and "<identifier> expected". */
    private Issue mapExpectedToken(String message, int line, int column, String lineText, DelimiterScanner scanner) {
        if (message.contains("';'")) {
            return new Issue("SYN-01", "Missing semicolon", Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("A semicolon (;) is missing at the end of the statement on line " + line + ".")
                    .suggestion("Add ';' at the end of the statement.")
                    .exampleFix(addSemicolon(lineText));
        }
        if (message.contains("')'") || message.contains("']'") || message.contains("'('") || message.contains("'['")) {
            return new Issue("SYN-02", "Unclosed parenthesis or bracket", Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("The compiler expected a parenthesis or bracket on line " + line + " (" + message
                            + "). Every '(' needs a matching ')' and every '[' a matching ']'.")
                    .suggestion("Add the missing closing parenthesis or bracket.")
                    .exampleFix(closeParentheses(lineText));
        }
        if (message.contains("'{'") || message.contains("'}'")) {
            return missingBraceIssue(line, column, scanner, "The compiler expected a brace on line " + line + ".");
        }
        if (message.contains("class, interface, enum, or record expected")) {
            return new Issue("SYN-01", "Code outside of a class or extra closing brace", Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("Line " + line + " is outside of any class. This usually means a '}' closed the class too early"
                            + (scanner.extraClosingBraces() > 0 ? " (the file has " + scanner.extraClosingBraces()
                            + " more '}' than '{')." : "."))
                    .suggestion("Remove the extra closing brace or move the code inside the class.");
        }
        if (message.contains("<identifier>")) {
            return new Issue("SYN-03", "Invalid declaration: name expected", Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("The compiler expected a name (identifier) on line " + line
                            + ". A declaration may be missing its variable or method name, or a statement is placed "
                            + "directly inside the class instead of inside a method.")
                    .suggestion("Check that every variable and method declaration has a valid name and that "
                            + "statements are written inside a method body.");
        }
        return new Issue("SYN-03", "Invalid syntax", Issue.HIGH, Issue.DEFINITE, line, column)
                .description("The compiler reports: " + message + " (line " + line + ").")
                .suggestion("Correct the statement so that it follows Java syntax.");
    }

    private Issue missingBraceIssue(int line, int column, DelimiterScanner scanner, String reason) {
        int openerLine = scanner.getSuspiciousBraceLine();
        StringBuilder description = new StringBuilder(reason);
        if (scanner.missingClosingBraces() > 0) {
            description.append(" The file contains ").append(scanner.getOpenBraces()).append(" '{' but only ")
                    .append(scanner.getCloseBraces()).append(" '}' (braces inside strings and comments are ignored).");
        }
        if (openerLine > 0) {
            description.append(" Judging by the indentation, the block opened on line ").append(openerLine)
                    .append(" is probably the one that is not closed.");
        }
        Issue issue = new Issue("SYN-01", "Missing closing brace", Issue.HIGH, Issue.DEFINITE, line, column)
                .description(description.toString())
                .suggestion("Add the missing '}' so that every opened block is closed"
                        + (openerLine > 0 ? " (check the block that starts on line " + openerLine + ")." : "."));
        if (openerLine > 0) {
            issue.relatedLine(openerLine);
        }
        return issue;
    }

    /**
     * Fallback used only when the Java compiler is not available:
     * converts JavaParser's own parse problems into syntax issues.
     */
    public List<Issue> analyzeParserProblems(List<Problem> problems) {
        List<Issue> issues = new ArrayList<>();
        Set<Integer> linesWithIssues = new HashSet<>();
        for (Problem problem : problems) {
            if (issues.size() >= MAX_SYNTAX_ISSUES) break;
            int line = problem.getLocation()
                    .flatMap(tokens -> tokens.getBegin().getRange())
                    .map(range -> range.begin.line).orElse(1);
            int column = problem.getLocation()
                    .flatMap(tokens -> tokens.getBegin().getRange())
                    .map(range -> range.begin.column).orElse(1);
            if (!linesWithIssues.add(line)) continue;

            String message = problem.getMessage();
            String firstLine = message.split("\n")[0];
            String ruleId = "SYN-03";
            String title = "Syntax error";
            if (message.contains("expected \";\"") || message.contains("expected one of \";\"")) {
                ruleId = "SYN-01";
                title = "Missing semicolon";
            } else if (message.contains("\")\"") || message.contains("\"]\"") || message.toLowerCase().contains("lexical error")) {
                ruleId = "SYN-02";
                title = "Unclosed delimiter or literal";
            } else if (message.contains("\"}\"") || message.contains("<EOF>")) {
                ruleId = "SYN-01";
                title = "Missing brace";
            }
            issues.add(new Issue(ruleId, title, Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("The parser reports: " + firstLine)
                    .suggestion("Correct the syntax at this position and analyze the code again."));
        }
        return issues;
    }

    // ----- Helpers that build a corrected version of a single line -----

    private static String lineAt(String[] lines, int line) {
        return line >= 1 && line <= lines.length ? lines[line - 1].replace("\r", "") : "";
    }

    static String addSemicolon(String lineText) {
        String trimmed = stripLineComment(lineText).stripTrailing();
        return trimmed.endsWith(";") ? null : trimmed.trim() + ";";
    }

    static String closeStringLiteral(String lineText) {
        String trimmed = lineText.trim();
        if (trimmed.endsWith(");")) {
            return trimmed.substring(0, trimmed.length() - 2) + "\");";
        }
        if (trimmed.endsWith(";")) {
            return trimmed.substring(0, trimmed.length() - 1) + "\";";
        }
        return trimmed + "\"";
    }

    /** Adds missing ')' characters before the final semicolon, ignoring parentheses inside strings. */
    static String closeParentheses(String lineText) {
        String trimmed = stripLineComment(lineText).trim();
        int balance = 0;
        boolean inString = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '\\' && inString) { i++; continue; }
            if (c == '"') inString = !inString;
            if (!inString && c == '(') balance++;
            if (!inString && c == ')') balance--;
        }
        if (balance <= 0) return null;
        String missing = ")".repeat(balance);
        if (trimmed.endsWith(";")) {
            return trimmed.substring(0, trimmed.length() - 1) + missing + ";";
        }
        if (trimmed.endsWith("{")) {
            return trimmed.substring(0, trimmed.length() - 1).stripTrailing() + missing + " {";
        }
        return trimmed + missing;
    }

    static String addVoidReturnType(String lineText) {
        String trimmed = lineText.trim();
        return trimmed.replaceFirst("^((?:public|private|protected|static|final|\\s)*)(\\w+\\s*\\()", "$1void $2");
    }

    private static String stripLineComment(String lineText) {
        boolean inString = false;
        for (int i = 0; i < lineText.length() - 1; i++) {
            char c = lineText.charAt(i);
            if (c == '\\' && inString) { i++; continue; }
            if (c == '"') inString = !inString;
            if (!inString && c == '/' && lineText.charAt(i + 1) == '/') return lineText.substring(0, i);
        }
        return lineText;
    }
}
