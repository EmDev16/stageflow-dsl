package org.example.stageflowdsl.parser;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.example.stageflowdsl.model.Command;
import org.example.stageflowdsl.model.ScriptError;

import java.util.List;

/**
 * The one place where the ANTLR pipeline is set up:
 * <pre>
 *   script text -> StageFlowLexer -> tokens -> StageFlowParser -> parse tree -> CommandBuilder -> List&lt;Command&gt;
 * </pre>
 * The rest of the app only calls {@link #parse(String)} and never touches ANTLR classes.
 */
public final class ScriptParser {

    /** Either a list of commands, or the syntax errors that stopped us from building them. */
    public record ParseResult(List<Command> commands, List<ScriptError> errors) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    private ScriptParser() {
    }

    public static ParseResult parse(String source) {
        CollectingErrorListener listener = new CollectingErrorListener();

        // 1. Lexer: characters -> tokens (ACTOR, ID, DURATION, SEMI, ...)
        StageFlowLexer lexer = new StageFlowLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();          // remove the default console printer
        lexer.addErrorListener(listener);

        // 2. Parser: tokens -> parse tree, following the parser rules
        StageFlowParser parser = new StageFlowParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(listener);
        StageFlowParser.ScriptContext tree = parser.script();   // start at the 'script' rule

        // 3. With syntax errors the tree can have holes, so we stop here.
        if (!listener.errors().isEmpty()) {
            return new ParseResult(List.of(), listener.errors());
        }

        // 4. Visitor: parse tree -> our own Command records
        return new ParseResult(new CommandBuilder().build(tree), List.of());
    }
}
