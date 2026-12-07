package com.codeguard.model;

/**
 * A simplified copy of one javac diagnostic (an error reported by the Java compiler).
 * Example: code "compiler.err.expected", message "';' expected", line 3, column 24.
 */
public class CompilerDiagnostic {

    private final String code;
    private final String message;
    private final int line;
    private final int column;

    public CompilerDiagnostic(String code, String message, int line, int column) {
        this.code = code == null ? "" : code;
        this.message = message == null ? "" : message;
        this.line = line;
        this.column = column;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    public int getLine() { return line; }
    public int getColumn() { return column; }

    /** The first line of the message, without the "symbol:" and "location:" details. */
    public String getShortMessage() {
        int newline = message.indexOf('\n');
        return newline < 0 ? message : message.substring(0, newline);
    }

    @Override
    public String toString() {
        return code + " at " + line + ":" + column + " " + getShortMessage();
    }
}
