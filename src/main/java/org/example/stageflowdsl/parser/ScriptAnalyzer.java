package org.example.stageflowdsl.parser;

import org.example.stageflowdsl.model.ScriptError;
import org.example.stageflowdsl.model.Timeline;
import org.example.stageflowdsl.model.TimelineBuilder;

import java.util.List;

/**
 * Runs the full pipeline on a script: parse (syntax) and then build the timeline (semantics).
 * Has no JavaFX code, so the UI can run it on a background thread and tests can call it directly.
 */
public final class ScriptAnalyzer {

    /**
     * @param timeline the scene, or null when there were syntax errors
     * @param errors   syntax errors, or else semantic errors; empty when the script is valid
     */
    public record Analysis(Timeline timeline, List<ScriptError> errors) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    private ScriptAnalyzer() {
    }

    public static Analysis analyze(String source) {
        ScriptParser.ParseResult parsed = ScriptParser.parse(source);
        if (!parsed.ok()) {
            return new Analysis(null, parsed.errors());
        }
        TimelineBuilder.BuildResult built = TimelineBuilder.build(parsed.commands());
        return new Analysis(built.timeline(), built.errors());
    }
}
