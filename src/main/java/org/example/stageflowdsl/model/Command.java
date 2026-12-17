package org.example.stageflowdsl.model;

/**
 * One command from a StageFlow script.
 * <p>
 * This is the "command model": plain Java objects with no ANTLR types in them.
 * The visitor ({@code CommandBuilder}) turns the ANTLR parse tree into these records,
 * so the rest of the app (timeline, canvas, database) never depends on ANTLR.
 * <p>
 * {@code sealed} means only the records below can be a Command. That lets a
 * {@code switch} over a Command be checked for completeness by the compiler.
 */
public sealed interface Command {

    /** Line in the script where the command starts (used in error messages). */
    int line();

    /** {@code STAGE 12 x 8;} */
    record StageSize(double width, double depth, int line) implements Command { }

    /** {@code ACTOR Sam enters stage_left;} or {@code ACTOR Sam enters stage_left in 2s;} */
    record Enter(String actor, String position, boolean timed, double duration, int line) implements Command { }

    /** {@code Sam moves to center in 2.0s;} */
    record Move(String actor, String position, double duration, int line) implements Command { }

    /** {@code wait 1.5s;} */
    record Wait(double duration, int line) implements Command { }

    /** {@code Sam turns to audience;} */
    record Turn(String actor, String direction, int line) implements Command { }

    /** {@code Sam looks at Anna;} or {@code Sam looks at center;} */
    record LookAt(String actor, String target, int line) implements Command { }

    /** {@code Sam sits;} */
    record Sit(String actor, int line) implements Command { }

    /** {@code Sam stands;} */
    record Stand(String actor, int line) implements Command { }

    /** {@code Sam steps back;} (1 m away from where the actor faces, takes 1 s) */
    record StepBack(String actor, int line) implements Command { }

    /** {@code Sam feels nervous;} */
    record Feel(String actor, String emotion, int line) implements Command { }
}
