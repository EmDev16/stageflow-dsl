package org.example.stageflowdsl.model;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The finished scene: for every actor, when they appear, how they move and how they look.
 * <p>
 * The timeline can answer "where is everyone at time t?" for any t. That is what makes
 * playback, pausing and redrawing simple: the canvas just asks {@link #statesAt(double)}.
 */
public final class Timeline {

    /** Actor appears on stage (or in the wing) at {@code time}. */
    public record Appearance(String actor, double time, Point start) { }

    /** Actor moves from {@code from} to {@code to} between {@code start} and {@code end}. */
    public record MoveSegment(String actor, double start, double end, Point from, Point to, boolean facesMovement) { }

    /** From {@code time} on, the actor faces {@code facing}, sits or not, and feels {@code emotion}. */
    public record PoseChange(String actor, double time, double facing, boolean sitting, String emotion) { }

    private final Stage stage;
    private final double duration;
    private final Map<String, Appearance> appearances;            // insertion order = order of entering
    private final Map<String, List<MoveSegment>> segmentsByActor;
    private final Map<String, List<PoseChange>> posesByActor;
    private final List<MoveSegment> allSegments;

    public Timeline(Stage stage, double duration, List<Appearance> appearances,
                    List<MoveSegment> segments, List<PoseChange> poses) {
        this.stage = stage;
        this.duration = duration;
        this.allSegments = List.copyOf(segments);

        // Streams + collectors: index the lists per actor so lookups during playback are fast.
        this.appearances = appearances.stream()
                .collect(Collectors.toMap(Appearance::actor, a -> a, (a, b) -> a, LinkedHashMap::new));
        this.segmentsByActor = segments.stream()
                .sorted(Comparator.comparingDouble(MoveSegment::start))
                .collect(Collectors.groupingBy(MoveSegment::actor));
        this.posesByActor = poses.stream()
                .sorted(Comparator.comparingDouble(PoseChange::time))   // stable sort keeps command order on ties
                .collect(Collectors.groupingBy(PoseChange::actor));
    }

    public static Timeline empty(Stage stage) {
        return new Timeline(stage, 0, List.of(), List.of(), List.of());
    }

    public Stage stage() {
        return stage;
    }

    /** Total length of the scene in seconds. */
    public double duration() {
        return duration;
    }

    /** Actor names in the order they entered. */
    public List<String> actorNames() {
        return List.copyOf(appearances.keySet());
    }

    /** How many moves each actor makes (shown in the status bar). */
    public Map<String, Long> movesPerActor() {
        Map<String, Long> counts = allSegments.stream()
                .collect(Collectors.groupingBy(MoveSegment::actor, LinkedHashMap::new, Collectors.counting()));
        // Actors who never move still get a 0.
        return appearances.keySet().stream()
                .collect(Collectors.toMap(name -> name, name -> counts.getOrDefault(name, 0L),
                        (a, b) -> a, LinkedHashMap::new));
    }

    /** The state of every actor who is on stage at time {@code t}. */
    public List<ActorState> statesAt(double t) {
        return appearances.keySet().stream()
                .map(name -> stateAt(name, t))
                .flatMap(Optional::stream)
                .toList();
    }

    /** The state of one actor at time {@code t}, or empty if they have not appeared yet. */
    public Optional<ActorState> stateAt(String actor, double t) {
        Appearance appearance = appearances.get(actor);
        if (appearance == null || t < appearance.time()) {
            return Optional.empty();
        }

        // 1. Pose: the last pose change at or before t.
        PoseChange pose = null;
        for (PoseChange p : posesByActor.getOrDefault(actor, List.of())) {
            if (p.time() <= t) {
                pose = p;
            } else {
                break;
            }
        }
        double facing = pose != null ? pose.facing() : Math.PI / 2;
        boolean sitting = pose != null && pose.sitting();
        String emotion = pose != null ? pose.emotion() : null;

        // 2. Position: walk through the moves; interpolate inside the one that is running.
        Point position = appearance.start();
        for (MoveSegment s : segmentsByActor.getOrDefault(actor, List.of())) {
            if (t >= s.end()) {
                position = s.to();
            } else if (t >= s.start()) {
                double f = (t - s.start()) / (s.end() - s.start());
                position = s.from().lerp(s.to(), f);
                if (s.facesMovement() && s.from().distanceTo(s.to()) > 0) {
                    facing = s.from().angleTo(s.to());   // actors look where they walk
                }
                break;
            } else {
                break;
            }
        }
        return Optional.of(new ActorState(actor, position, facing, sitting, emotion));
    }
}
