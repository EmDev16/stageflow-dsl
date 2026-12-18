package org.example.stageflowdsl.parser;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.example.stageflowdsl.model.ScriptError;

import java.util.ArrayList;
import java.util.List;

/**
 * ANTLR error listener that collects syntax errors instead of printing them to the console.
 * <p>
 * ANTLR's default listener ({@code ConsoleErrorListener}) prints "line 1:5 missing ';'" to System.err.
 * We remove it and add this one, so errors become {@link ScriptError} objects the UI can show.
 * The same listener is added to the lexer (unknown characters) and the parser (wrong word order).
 */
public class CollectingErrorListener extends BaseErrorListener {

    private final List<ScriptError> errors = new ArrayList<>();

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                            int line, int charPositionInLine, String msg, RecognitionException e) {
        // ANTLR columns start at 0, people count from 1.
        errors.add(ScriptError.syntax(line, charPositionInLine + 1, friendly(msg)));
    }

    public List<ScriptError> errors() {
        return List.copyOf(errors);
    }

    /** Rewrites ANTLR's technical messages into something a director can read. */
    static String friendly(String msg) {
        if (msg.startsWith("token recognition error at: ")) {
            return "Unknown character " + msg.substring("token recognition error at: ".length());
        }
        return msg
                .replace("extraneous input", "Unexpected")
                .replace("mismatched input", "Unexpected")
                .replace("no viable alternative at input", "Cannot understand")
                .replace("missing", "Missing")
                .replace("expecting", "expected")
                .replace("<EOF>", "end of script")
                .replaceAll("\\bDURATION\\b", "a duration like 2s")
                .replaceAll("\\bNUMBER\\b", "a number")
                .replaceAll("\\bID\\b", "a name")
                .replaceAll("\\bSEMI\\b", "';'");
    }
}
