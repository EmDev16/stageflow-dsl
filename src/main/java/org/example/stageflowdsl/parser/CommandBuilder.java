package org.example.stageflowdsl.parser;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.example.stageflowdsl.model.Command;

import java.util.ArrayList;
import java.util.List;

/**
 * The visitor: walks the ANTLR parse tree and builds a {@code List<Command>}.
 * <p>
 * ANTLR generated {@code StageFlowBaseVisitor<T>} from the grammar, with one {@code visitXxx}
 * method per parser rule (visitEnterCmd, visitMoveCmd, ...). We extend it with {@code T = Command}
 * and override the methods we need: each one reads the tokens of its rule and returns a record.
 * <p>
 * Why a visitor and not a listener? A listener walks the whole tree by itself and its methods
 * return nothing. A visitor lets us decide what to visit and RETURN a value, which is exactly
 * what we need: "this subtree becomes this Command".
 */
public class CommandBuilder extends StageFlowBaseVisitor<Command> {

    /** Entry point: the whole script becomes a list of commands, in order. */
    public List<Command> build(StageFlowParser.ScriptContext script) {
        List<Command> commands = new ArrayList<>();
        if (script.stageDecl() != null) {               // stageDecl? -> may be null
            commands.add(visit(script.stageDecl()));
        }
        for (StageFlowParser.CommandContext command : script.command()) {   // command* -> a list
            // visit() calls visitCommand, whose default visits its only child (enterCmd, moveCmd, ...)
            commands.add(visit(command));
        }
        return commands;
    }

    @Override
    public Command visitStageDecl(StageFlowParser.StageDeclContext ctx) {
        // STAGE NUMBER X NUMBER SEMI -> two NUMBER tokens, read by index
        double width = Double.parseDouble(ctx.NUMBER(0).getText());
        double depth = Double.parseDouble(ctx.NUMBER(1).getText());
        return new Command.StageSize(width, depth, line(ctx));
    }

    @Override
    public Command visitEnterCmd(StageFlowParser.EnterCmdContext ctx) {
        // ACTOR ID ENTERS ID (IN DURATION)? SEMI -> ID(0) = actor, ID(1) = position
        TerminalNode duration = ctx.DURATION();          // null when "in 2s" is left out
        return new Command.Enter(
                ctx.ID(0).getText(),
                ctx.ID(1).getText(),
                duration != null,
                duration != null ? seconds(duration) : 0,
                line(ctx));
    }

    @Override
    public Command visitMoveCmd(StageFlowParser.MoveCmdContext ctx) {
        // ID MOVES TO ID IN DURATION SEMI
        return new Command.Move(ctx.ID(0).getText(), ctx.ID(1).getText(), seconds(ctx.DURATION()), line(ctx));
    }

    @Override
    public Command visitWaitCmd(StageFlowParser.WaitCmdContext ctx) {
        return new Command.Wait(seconds(ctx.DURATION()), line(ctx));
    }

    @Override
    public Command visitTurnCmd(StageFlowParser.TurnCmdContext ctx) {
        return new Command.Turn(ctx.ID(0).getText(), ctx.ID(1).getText(), line(ctx));
    }

    @Override
    public Command visitLookCmd(StageFlowParser.LookCmdContext ctx) {
        return new Command.LookAt(ctx.ID(0).getText(), ctx.ID(1).getText(), line(ctx));
    }

    @Override
    public Command visitSitCmd(StageFlowParser.SitCmdContext ctx) {
        // Only one ID in this rule, so ANTLR generates ID() without an index.
        return new Command.Sit(ctx.ID().getText(), line(ctx));
    }

    @Override
    public Command visitStandCmd(StageFlowParser.StandCmdContext ctx) {
        return new Command.Stand(ctx.ID().getText(), line(ctx));
    }

    @Override
    public Command visitStepBackCmd(StageFlowParser.StepBackCmdContext ctx) {
        return new Command.StepBack(ctx.ID().getText(), line(ctx));
    }

    @Override
    public Command visitFeelCmd(StageFlowParser.FeelCmdContext ctx) {
        return new Command.Feel(ctx.ID(0).getText(), ctx.ID(1).getText(), line(ctx));
    }

    // ----- helpers -----

    /** "2s" -> 2.0, "1.5m" -> 90.0. The lexer guarantees the text ends with s or m. */
    static double seconds(TerminalNode duration) {
        return parseDuration(duration.getText());
    }

    static double parseDuration(String text) {
        double value = Double.parseDouble(text.substring(0, text.length() - 1));
        return text.endsWith("m") ? value * 60 : value;
    }

    private static int line(ParserRuleContext ctx) {
        return ctx.getStart().getLine();
    }
}
