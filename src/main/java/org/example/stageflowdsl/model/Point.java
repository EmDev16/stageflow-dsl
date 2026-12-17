package org.example.stageflowdsl.model;

/**
 * A point on the stage in metres. x goes from the audience's left to right,
 * y goes from the back of the stage (0) to the audience (depth).
 */
public record Point(double x, double y) {

    /** The point a fraction {@code f} (0..1) of the way from this point to {@code other}. */
    public Point lerp(Point other, double f) {
        return new Point(x + (other.x - x) * f, y + (other.y - y) * f);
    }

    /** Angle in radians from this point towards {@code other} (0 = to the right of the picture). */
    public double angleTo(Point other) {
        return Math.atan2(other.y - y, other.x - x);
    }

    public double distanceTo(Point other) {
        return Math.hypot(other.x - x, other.y - y);
    }

    /** The point {@code distance} metres from here in direction {@code angle}. */
    public Point move(double angle, double distance) {
        return new Point(x + Math.cos(angle) * distance, y + Math.sin(angle) * distance);
    }
}
