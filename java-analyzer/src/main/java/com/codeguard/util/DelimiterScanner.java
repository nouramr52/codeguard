package com.codeguard.util;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Counts the opening and closing braces of a source file and, when they do not match,
 * guesses which "{" is probably missing its "}". Parentheses and brackets are paired with a
 * stack as well, so that a "}" is only matched with the "{" it really closes.
 * It skips comments, string literals, text blocks and character literals,
 * so a "{" inside "a string" or a comment is not counted.
 *
 * The guess uses indentation: a closing brace normally has the same indentation as the line that opened the block.
 */
public class DelimiterScanner {

    /** An opening delimiter that is waiting for its closing partner. */
    private static class OpenDelimiter {
        final char symbol;
        final int line;
        final int indentation;

        OpenDelimiter(char symbol, int line, int indentation) {
            this.symbol = symbol;
            this.line = line;
            this.indentation = indentation;
        }
    }

    private final Deque<OpenDelimiter> stack = new ArrayDeque<>();
    private boolean inBlockComment;
    private boolean inTextBlock;
    private int openBraces;
    private int closeBraces;
    private int suspiciousBraceLine;

    public DelimiterScanner(String source) {
        scan(source);
    }

    private void scan(String source) {
        String[] lines = source.split("\n", -1);
        for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
            scanLine(lines[lineIndex], lineIndex + 1);
        }
    }

    /** Returned by {@link #skipNonCode} when the rest of the line is a comment. */
    private static final int LINE_COMMENT = -1;

    /** Counts the delimiters of one line; block comments and text blocks may continue on the next line. */
    private void scanLine(String text, int lineNumber) {
        int indentation = indentationOf(text);
        boolean firstCodeCharacter = true;
        int i = 0;

        while (i < text.length()) {
            int after = skipNonCode(text, i);
            if (after == LINE_COMMENT) break;
            if (after != i) {
                i = after;
                continue;
            }
            char current = text.charAt(i);
            handleDelimiter(current, lineNumber, indentation, firstCodeCharacter);
            if (!Character.isWhitespace(current)) firstCodeCharacter = false;
            i++;
        }
    }

    /**
     * If the text at index i is inside or starts a comment, a text block, a string or a character literal,
     * returns the index after it (or LINE_COMMENT for a line comment). Returns i itself for code.
     */
    private int skipNonCode(String text, int i) {
        char current = text.charAt(i);
        char next = i + 1 < text.length() ? text.charAt(i + 1) : '\0';
        if (inBlockComment) {
            if (current == '*' && next == '/') {
                inBlockComment = false;
                return i + 2;
            }
            return i + 1;
        }
        if (inTextBlock) {
            if (text.startsWith("\"\"\"", i)) {
                inTextBlock = false;
                return i + 3;
            }
            return i + 1;
        }
        if (current == '/' && next == '/') return LINE_COMMENT;
        if (current == '/' && next == '*') {
            inBlockComment = true;
            return i + 2;
        }
        if (text.startsWith("\"\"\"", i)) {
            inTextBlock = true;
            return i + 3;
        }
        if (current == '"' || current == '\'') return skipLiteral(text, i, current);
        return i;
    }

    private void handleDelimiter(char current, int lineNumber, int indentation, boolean firstCodeCharacter) {
        if (current == '{' || current == '(' || current == '[') {
            stack.push(new OpenDelimiter(current, lineNumber, indentation));
            if (current == '{') openBraces++;
        } else if (current == '}' || current == ')' || current == ']') {
            if (current == '}') closeBraces++;
            handleCloser(stack, current, indentation, firstCodeCharacter);
        }
    }

    private void handleCloser(Deque<OpenDelimiter> stack, char closer, int indentation, boolean startsLine) {
        if (stack.isEmpty()) {
            return; // a closer without an opener: counted by extraClosingBraces()
        }
        OpenDelimiter opener = stack.pop();
        // A "}" that starts a line but is indented less than its "{" probably closes an outer block,
        // which means the inner block was never closed.
        if (closer == '}' && opener.symbol == '{' && startsLine
                && indentation < opener.indentation && suspiciousBraceLine == 0) {
            suspiciousBraceLine = opener.line;
        }
    }

    /** Skips a string or character literal and returns the index after it (or the line end if unclosed). */
    private static int skipLiteral(String text, int start, char quote) {
        int i = start + 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\\') { i += 2; continue; }
            if (c == quote) return i + 1;
            i++;
        }
        return text.length();
    }

    private static int indentationOf(String line) {
        int count = 0;
        for (char c : line.toCharArray()) {
            if (c == ' ') count++;
            else if (c == '\t') count += 4;
            else break;
        }
        return count;
    }

    /** Number of "{" that are never closed. */
    public int missingClosingBraces() { return Math.max(0, openBraces - closeBraces); }
    /** Number of "}" that have no matching "{". */
    public int extraClosingBraces() { return Math.max(0, closeBraces - openBraces); }
    public int getOpenBraces() { return openBraces; }
    public int getCloseBraces() { return closeBraces; }

    /** Line of a "{" that is probably never closed, or 0 when indentation gives no hint. */
    public int getSuspiciousBraceLine() { return suspiciousBraceLine; }
}
