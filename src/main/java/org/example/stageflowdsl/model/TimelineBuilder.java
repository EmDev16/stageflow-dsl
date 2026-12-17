package org.example.stageflowdsl.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns a list of commands into a {@link Timeline} and finds the semantic errors.
 * <p>
 * ANTLR only checks that the words are in the right order (syntax). Whether a scene makes
 * sense (does this position exist? has this actor entered? is he sitting?) is checked here,
 * by simulating the scene command by command, in order (sequential timing).
 */
public final class TimelineBuilder {

    /** Result of building: the timeline (with all valid commands) and the problems found. */
    public record BuildResult(Timeline timeline, List<ScriptError> errors) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    /** Directions for "turns to", as angles in radians (y grows towards the audience). */
    private static final Map<String, Double> DIRECTIONS = Map.of(
            "audience", Math.PI / 2,
            "upstage", -Math.PI / 2,
            "stage_left", 0.0,        // actor's left = right side of the picture
            "stage_right", Math.PI);  // actor's right = left side of the picture

    private static final double FACING_AUDIENCE = Math.PI / 2;
    private static final double WING_OFFSET = 0.7;   // metres outside the stage where walk-on entrances start
    private static final double STEP_BACK_DISTANCE = 1.0;
    private static final double STEP_BACK_TIME = 1.0;

    /** What we know about one actor while simulating. */
    private static final class ActorSim {
        Point position;
        double facing = FACING_AUDIENCE;
        boolean sitting;
        String emotion;

        ActorSim(Point position) {
            this.position = position;
        }
    }

    private final List<Command> commands;
    private final List<ScriptError> errors = new ArrayList<>();
    private final Map<String, ActorSim> actors = new HashMap<>();
    private final List<Timeline.Appearance> appearances = new ArrayList<>();
    private final List<Timeline.MoveSegment> segments = new ArrayList<>();
    private final List<Timeline.PoseChange> poses = new ArrayList<>();
    private Stage stage = Stage.DEFAULT;
    private double time = 0;

    private TimelineBuilder(List<Command> commands) {
        this.commands = commands;
    }

    public static BuildResult build(List<Command> commands) {
        return new TimelineBuilder(commands).run();
    }

    private BuildResult run() {
        for (int i = 0; i < commands.size(); i++) {
            Command command = commands.get(i);
            // Pattern matching switch over the sealed interface: the compiler checks every case is handled.
            switch (command) {
                case Command.StageSize c -> stageSize(c, i);
                case Command.Enter c -> enter(c);
                case Command.Move c -> move(c);
                case Command.Wait c -> waitFor(c);
                case Command.Turn c -> turn(c);
                case Command.LookAt c -> lookAt(c);
                case Command.Sit c -> sit(c);
                case Command.Stand c -> stand(c);
                case Command.StepBack c -> stepBack(c);
                case Command.Feel c -> feel(c);
            }
        }
        Timeline timeline = new Timeline(stage, time, appearances, segments, poses);
        return new BuildResult(timeline, List.copyOf(errors));
    }

    // ----- one method per command -----

    private void stageSize(Command.StageSize c, int index) {
        if (index != 0) {
            error(c, "STAGE must be the first command");
        } else if (c.width() <= 0 || c.depth() <= 0) {
            error(c, "Stage size must be greater than 0");
        } else {
            stage = new Stage(c.width(), c.depth());
        }
    }

    private void enter(Command.Enter c) {
        if (actors.containsKey(c.actor())) {
            error(c, "Actor '" + c.actor() + "' has already entered");
            return;
        }
        Optional<Point> target = position(c, c.position());
        if (target.isEmpty()) {
            return;
        }
        if (c.timed() && !validDuration(c, c.duration())) {
            return;
        }
        Point to = target.get();
        ActorSim sim = new ActorSim(to);
        if (c.timed()) {
            // Walk on from the nearest wing. Center column comes from the stage_left wing.
            double wingX = to.x() >= stage.width() / 2 ? stage.width() + WING_OFFSET : -WING_OFFSET;
            Point wing = new Point(wingX, to.y());
            appearances.add(new Timeline.Appearance(c.actor(), time, wing));
            segments.add(new Timeline.MoveSegment(c.actor(), time, time + c.duration(), wing, to, true));
            time += c.duration();
        } else {
            appearances.add(new Timeline.Appearance(c.actor(), time, to));
        }
        actors.put(c.actor(), sim);
        pose(c.actor(), sim);   // after entering, the actor faces the audience
    }

    private void move(Command.Move c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        if (sim.sitting) {
            error(c, "'" + c.actor() + "' is sitting; add '" + c.actor() + " stands;' first");
            return;
        }
        Optional<Point> target = position(c, c.position());
        if (target.isEmpty() || !validDuration(c, c.duration())) {
            return;
        }
        Point to = target.get();
        if (sim.position.distanceTo(to) > 0) {
            segments.add(new Timeline.MoveSegment(c.actor(), time, time + c.duration(), sim.position, to, true));
            sim.facing = sim.position.angleTo(to);   // after walking, the actor faces the way they walked
            sim.position = to;
        }
        time += c.duration();
        pose(c.actor(), sim);
    }

    private void waitFor(Command.Wait c) {
        if (validDuration(c, c.duration())) {
            time += c.duration();
        }
    }

    private void turn(Command.Turn c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        Double angle = DIRECTIONS.get(c.direction());
        if (angle == null) {
            error(c, "Unknown direction '" + c.direction() + "' (use audience, upstage, stage_left or stage_right)");
            return;
        }
        sim.facing = angle;
        pose(c.actor(), sim);
    }

    private void lookAt(Command.LookAt c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        if (c.target().equals(c.actor())) {
            error(c, "'" + c.actor() + "' cannot look at themselves");
            return;
        }
        Point target;
        ActorSim other = actors.get(c.target());
        if (other != null) {
            target = other.position;
        } else {
            Optional<Point> p = stage.position(c.target());
            if (p.isEmpty()) {
                error(c, "'" + c.target() + "' is not an actor on stage or a known position");
                return;
            }
            target = p.get();
        }
        if (sim.position.distanceTo(target) > 0) {
            sim.facing = sim.position.angleTo(target);
        }
        pose(c.actor(), sim);
    }

    private void sit(Command.Sit c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        if (sim.sitting) {
            error(c, "'" + c.actor() + "' is already sitting");
            return;
        }
        sim.sitting = true;
        pose(c.actor(), sim);
    }

    private void stand(Command.Stand c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        if (!sim.sitting) {
            error(c, "'" + c.actor() + "' is not sitting");
            return;
        }
        sim.sitting = false;
        pose(c.actor(), sim);
    }

    private void stepBack(Command.StepBack c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        if (sim.sitting) {
            error(c, "'" + c.actor() + "' is sitting; add '" + c.actor() + " stands;' first");
            return;
        }
        Point back = sim.position.move(sim.facing + Math.PI, STEP_BACK_DISTANCE);
        if (!stage.contains(back)) {
            error(c, "'" + c.actor() + "' would step off the stage");
            return;
        }
        // facesMovement = false: you keep facing forward while stepping back.
        segments.add(new Timeline.MoveSegment(c.actor(), time, time + STEP_BACK_TIME, sim.position, back, false));
        sim.position = back;
        time += STEP_BACK_TIME;
    }

    private void feel(Command.Feel c) {
        ActorSim sim = actor(c, c.actor());
        if (sim == null) {
            return;
        }
        sim.emotion = c.emotion();
        pose(c.actor(), sim);
    }

    // ----- helpers -----

    /** The simulated actor, or null (and an error) when they have not entered. */
    private ActorSim actor(Command c, String name) {
        ActorSim sim = actors.get(name);
        if (sim == null) {
            error(c, "Actor '" + name + "' has not entered");
        }
        return sim;
    }

    private Optional<Point> position(Command c, String name) {
        Optional<Point> p = stage.position(name);
        if (p.isEmpty()) {
            error(c, "Unknown position '" + name + "'");
        }
        return p;
    }

    private boolean validDuration(Command c, double seconds) {
        if (seconds <= 0) {
            error(c, "Duration must be greater than 0");
            return false;
        }
        return true;
    }

    private void pose(String actor, ActorSim sim) {
        poses.add(new Timeline.PoseChange(actor, time, sim.facing, sim.sitting, sim.emotion));
    }

    private void error(Command c, String message) {
        errors.add(ScriptError.semantic(c.line(), message));
    }
}
