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

    private int openBraces;
    private int closeBraces;
    private int suspiciousBraceLine;

    public DelimiterScanner(String source) {
        scan(source);
    }

    private void scan(String source) {
        String[] lines = source.split("\n", -1);
        Deque<OpenDelimiter> stack = new ArrayDeque<>();
        boolean inBlockComment = false;
        boolean inTextBlock = false;

        for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
            String text = lines[lineIndex];
            int lineNumber = lineIndex + 1;
            int indentation = indentationOf(text);
            boolean firstCodeCharacter = true;
            int i = 0;

            while (i < text.length()) {
                char current = text.charAt(i);
                char next = i + 1 < text.length() ? text.charAt(i + 1) : '\0';

                if (inBlockComment) {
                    if (current == '*' && next == '/') { inBlockComment = false; i += 2; } else { i++; }
                    continue;
                }
                if (inTextBlock) {
                    if (text.startsWith("\"\"\"", i)) { inTextBlock = false; i += 3; } else { i++; }
                    continue;
                }
                if (current == '/' && next == '/') break;                 // line comment
                if (current == '/' && next == '*') { inBlockComment = true; i += 2; continue; }
                if (text.startsWith("\"\"\"", i)) { inTextBlock = true; i += 3; continue; }
                if (current == '"' || current == '\'') { i = skipLiteral(text, i, current); continue; }

                if (current == '{' || current == '(' || current == '[') {
                    stack.push(new OpenDelimiter(current, lineNumber, indentation));
                    if (current == '{') openBraces++;
                } else if (current == '}' || current == ')' || current == ']') {
                    if (current == '}') closeBraces++;
                    handleCloser(stack, current, indentation, firstCodeCharacter);
                }
                if (!Character.isWhitespace(current)) firstCodeCharacter = false;
                i++;
            }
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

    public int missingClosingBraces() { return Math.max(0, openBraces - closeBraces); }
    public int extraClosingBraces() { return Math.max(0, closeBraces - openBraces); }
    public int getOpenBraces() { return openBraces; }
    public int getCloseBraces() { return closeBraces; }

    /** Line of a "{" that is probably never closed, or 0 when indentation gives no hint. */
    public int getSuspiciousBraceLine() { return suspiciousBraceLine; }
}
