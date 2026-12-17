package org.example.stageflowdsl.model;

/**
 * A problem found in a script.
 *
 * @param line    line number (1-based)
 * @param column  column number (1-based), or 0 when unknown (semantic errors)
 * @param message readable message for the user
 * @param kind    SYNTAX = found by ANTLR (grammar), SEMANTIC = found by our own checks
 */
public record ScriptError(int line, int column, String message, Kind kind) {

    public enum Kind { SYNTAX, SEMANTIC }

    public static ScriptError syntax(int line, int column, String message) {
        return new ScriptError(line, column, message, Kind.SYNTAX);
    }

    public static ScriptError semantic(int line, String message) {
        return new ScriptError(line, 0, message, Kind.SEMANTIC);
    }

    @Override
    public String toString() {
        String where = column > 0 ? "Line " + line + ":" + column : "Line " + line;
        String type = kind == Kind.SYNTAX ? "Syntax" : "Scene";
        return where + "  [" + type + "]  " + message;
    }
}
