package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.UiQuads;

/** Outline of a pin, so its type is never told by color alone. */
public enum PinShape {
    ARROW(1, 0, 8.5, 4.5, 1, 9),
    CIRCLE(round()),
    DIAMOND(4.5, 0, 9, 4.5, 4.5, 9, 0, 4.5),
    HEXAGON(2.25, 0, 6.75, 0, 9, 4.5, 6.75, 9, 2.25, 9, 0, 4.5),
    SQUARE(0.5, 0.5, 8.5, 0.5, 8.5, 8.5, 0.5, 8.5);

    /** Side of the square every shape fits in. */
    public static final int SIZE = 9;

    private final double[] corners;
    private final double middleX;
    private final double middleY;

    PinShape(double... corners) {
        this.corners = corners;
        double x = 0;
        double y = 0;
        for (int i = 0; i < corners.length; i += 2) {
            x += corners[i];
            y += corners[i + 1];
        }
        middleX = x * 2 / corners.length;
        middleY = y * 2 / corners.length;
    }

    private static double[] round() {
        double[] corners = new double[32];
        for (int i = 0; i < 16; i++) {
            corners[i * 2] = 4.5 + 4.4 * Math.cos(Math.PI * i / 8);
            corners[i * 2 + 1] = 4.5 + 4.4 * Math.sin(Math.PI * i / 8);
        }
        return corners;
    }

    /** Adds the shape centered on a point; 1 is its normal size. */
    public void add(UiQuads quads, double centerX, double centerY, double size, int color) {
        add(quads, centerX - 4.5 * size, centerY - 4.5 * size, size, 1, color);
    }

    /** Adds the hole that makes the shape hollow, in the color behind it. */
    public void addHole(UiQuads quads, double centerX, double centerY, double size, int color) {
        add(quads, centerX - 4.5 * size, centerY - 4.5 * size, size, this == ARROW ? 0.48 : 0.66, color);
    }

    private void add(UiQuads quads, double left, double top, double size, double shrink, int color) {
        int last = corners.length / 2 - 1;
        for (int i = 1; i < last; i += 2) {
            int end = Math.min(i + 2, last);
            quads.quad(x(0, left, size, shrink), y(0, top, size, shrink), x(i, left, size, shrink), y(i, top, size, shrink),
                    x(i + 1, left, size, shrink), y(i + 1, top, size, shrink),
                    x(end, left, size, shrink), y(end, top, size, shrink), color);
        }
    }

    private double x(int corner, double left, double size, double shrink) {
        return left + (middleX + (corners[corner * 2] - middleX) * shrink) * size;
    }

    private double y(int corner, double top, double size, double shrink) {
        return top + (middleY + (corners[corner * 2 + 1] - middleY) * shrink) * size;
    }
}
