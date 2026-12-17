package org.example.stageflowdsl.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The stage: its size in metres and the 9 named acting areas.
 * Positions are stored as a fraction of the size, so they stay correct when the size changes.
 */
public record Stage(double width, double depth) {

    public static final Stage DEFAULT = new Stage(10, 6);

    /** Named position -> {fraction of width, fraction of depth}. */
    private static final Map<String, double[]> AREAS = createAreas();

    private static Map<String, double[]> createAreas() {
        Map<String, double[]> areas = new LinkedHashMap<>();
        // Stage right = the actor's right = the audience's LEFT = left side of the picture.
        areas.put("upstage_right", new double[]{0.15, 0.20});
        areas.put("upstage", new double[]{0.50, 0.20});
        areas.put("upstage_left", new double[]{0.85, 0.20});
        areas.put("stage_right", new double[]{0.15, 0.50});
        areas.put("center", new double[]{0.50, 0.50});
        areas.put("stage_left", new double[]{0.85, 0.50});
        areas.put("downstage_right", new double[]{0.15, 0.80});
        areas.put("downstage", new double[]{0.50, 0.80});
        areas.put("downstage_left", new double[]{0.85, 0.80});
        return Collections.unmodifiableMap(areas);
    }

    /** The point for a named position, or empty when the name is unknown (a semantic error). */
    public Optional<Point> position(String name) {
        double[] f = AREAS.get(name);
        return f == null ? Optional.empty() : Optional.of(new Point(f[0] * width, f[1] * depth));
    }

    public static Set<String> positionNames() {
        return AREAS.keySet();
    }

    /** Is the point on the stage floor (edges included)? */
    public boolean contains(Point p) {
        return p.x() >= 0 && p.x() <= width && p.y() >= 0 && p.y() <= depth;
    }
}
