package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;

/** The curve of a wire: it leaves to the right, arrives from the left, and goes around when it has to go back. */
public final class WireGeometry {
    private static final int MEASURE_SEGMENTS = 24;

    private final double x0;
    private final double y0;
    private final double x1;
    private final double y1;
    private final double bend;
    private double[] measured;
    private double[] drawn;

    private WireGeometry(double x0, double y0, double x1, double y1) {
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        bend = x1 >= x0 ? Math.max(16, Math.min(90, (x1 - x0) / 2)) : Math.max(40, Math.min(140, (x0 - x1) / 2));
    }

    public static WireGeometry between(double fromX, double fromY, double toX, double toY) {
        return new WireGeometry(fromX, fromY, toX, toY);
    }

    boolean joins(double fromX, double fromY, double toX, double toY) {
        return x0 == fromX && y0 == fromY && x1 == toX && y1 == toY;
    }

    public double x(double t) {
        double s = 1 - t;
        return s * s * s * x0 + 3 * s * s * t * (x0 + bend) + 3 * s * t * t * (x1 - bend) + t * t * t * x1;
    }

    public double y(double t) {
        double s = 1 - t;
        return s * s * (s + 3 * t) * y0 + t * t * (t + 3 * s) * y1;
    }

    /** How many straight pieces look like a curve when a unit covers this many pixels. */
    public int segments(double pixelsPerUnit) {
        if (y0 == y1 && x1 - x0 >= 2 * bend) return 1;
        double length = Math.abs(x1 - x0) + Math.abs(y1 - y0) + bend;
        return (int) Math.max(8, Math.min(64, Math.ceil(length * pixelsPerUnit / 10)));
    }

    /** The points of the pieces, x and y in turn. The array is reused; do not change it. */
    double[] points(double pixelsPerUnit) {
        int segments = segments(pixelsPerUnit);
        if (drawn == null || drawn.length != segments * 2 + 2) drawn = split(segments);
        return drawn;
    }

    private double[] split(int segments) {
        double[] points = new double[segments * 2 + 2];
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments;
            points[i * 2] = x(t);
            points[i * 2 + 1] = y(t);
        }
        return points;
    }

    /** From a point to the nearest place on the wire. */
    public double distance(double x, double y) {
        if (measured == null) measured = split(MEASURE_SEGMENTS);
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i + 3 < measured.length; i += 2) {
            double dx = measured[i + 2] - measured[i];
            double dy = measured[i + 3] - measured[i + 1];
            double length = dx * dx + dy * dy;
            double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - measured[i]) * dx + (y - measured[i + 1]) * dy) / length));
            best = Math.min(best, Math.hypot(measured[i] + dx * t - x, measured[i + 1] + dy * t - y));
        }
        return best;
    }

    /** Holds the whole curve, with some room around it. */
    public Bounds bounds(int margin) {
        // Going forward the curve never leaves the span of its ends; going back it reaches past them.
        double past = x1 - x0 >= 2 * bend ? 0 : bend;
        int left = (int) Math.floor(Math.min(x0, x1) - past) - margin;
        int top = (int) Math.floor(Math.min(y0, y1)) - margin;
        return new Bounds(left, top, (int) Math.ceil(Math.max(x0, x1) + past) + margin - left,
                (int) Math.ceil(Math.max(y0, y1)) + margin - top);
    }
}
