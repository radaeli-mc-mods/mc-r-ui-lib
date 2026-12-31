package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.UiQuads;

/** Turns wires into bands of quads. Neighbouring pieces share their corners, so a wire has no gaps or overlaps. */
final class WirePainter {
    static final double FLOW = 3;
    static final double DATA = 1.5;
    static final double FIRED = 4;

    private WirePainter() {
    }

    /** Thickness in units that covers whole pixels. */
    static double thickness(double units, double pixelsPerUnit) {
        return Math.max(1, Math.round(units * pixelsPerUnit)) / pixelsPerUnit;
    }

    static void solid(UiQuads quads, WireGeometry wire, double thickness, double pixelsPerUnit, int color) {
        band(quads, wire.points(pixelsPerUnit), thickness, 0, 0, color);
    }

    static void dashed(UiQuads quads, WireGeometry wire, double thickness, double pixelsPerUnit, double dash, double gap, int color) {
        band(quads, wire.points(pixelsPerUnit), thickness, dash, gap, color);
    }

    private static void band(UiQuads quads, double[] points, double thickness, double dash, double gap, int color) {
        int last = points.length / 2 - 1;
        double half = thickness / 2;
        double walked = 0;
        double[] before = new double[2];
        double[] after = new double[2];
        across(points, 0, last, half, before);
        for (int i = 0; i < last; i++) {
            across(points, i + 1, last, half, after);
            double x0 = points[i * 2], y0 = points[i * 2 + 1], x1 = points[i * 2 + 2], y1 = points[i * 2 + 3];
            double length = Math.hypot(x1 - x0, y1 - y0);
            if (dash <= 0) {
                piece(quads, x0, y0, x1, y1, before, after, 0, 1, color);
            } else if (length > 0) {
                double period = dash + gap;
                for (double start = Math.floor(walked / period) * period; start < walked + length; start += period) {
                    double from = Math.max(0, (start - walked) / length);
                    double to = Math.min(1, (start + dash - walked) / length);
                    if (to > from) piece(quads, x0, y0, x1, y1, before, after, from, to, color);
                }
            }
            walked += length;
            before[0] = after[0];
            before[1] = after[1];
        }
    }

    /** Half the thickness, perpendicular to the wire at a point. */
    private static void across(double[] points, int at, int last, double half, double[] result) {
        int from = Math.max(0, at - 1) * 2;
        int to = Math.min(last, at + 1) * 2;
        double dx = points[to] - points[from];
        double dy = points[to + 1] - points[from + 1];
        double length = Math.hypot(dx, dy);
        // Both ends of a wire are horizontal, where it meets its pin.
        boolean end = at == 0 || at == last;
        result[0] = length == 0 || end ? 0 : -dy / length * half;
        result[1] = length == 0 || end ? half : dx / length * half;
    }

    private static void piece(UiQuads quads, double x0, double y0, double x1, double y1, double[] before, double[] after,
                              double from, double to, int color) {
        double ax = x0 + (x1 - x0) * from, ay = y0 + (y1 - y0) * from;
        double bx = x0 + (x1 - x0) * to, by = y0 + (y1 - y0) * to;
        double anx = before[0] + (after[0] - before[0]) * from, any = before[1] + (after[1] - before[1]) * from;
        double bnx = before[0] + (after[0] - before[0]) * to, bny = before[1] + (after[1] - before[1]) * to;
        quads.quad(ax - anx, ay - any, ax + anx, ay + any, bx + bnx, by + bny, bx - bnx, by - bny, color);
    }
}
