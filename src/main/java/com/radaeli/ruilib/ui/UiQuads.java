package com.radaeli.ruilib.ui;

import com.radaeli.ruilib.platform.UiPlatform;

import java.util.Arrays;

/**
 * Collects solid quadrilaterals and draws them in one call, for shapes made of many pieces such as wires
 * and grids. Unlike {@link UiPaint#rect}, corners may sit between units and in any position. Keep the
 * object and {@link #clear} it when the shape changes; drawing does not empty it.
 */
public final class UiQuads {
    private float[] corners = new float[8 * 16];
    private int[] colors = new int[16];
    private int size;

    public int size() {
        return size;
    }

    public UiQuads clear() {
        size = 0;
        return this;
    }

    public UiQuads rect(double left, double top, double right, double bottom, int color) {
        if (right <= left || bottom <= top) return this;
        return quad(left, top, left, bottom, right, bottom, right, top, color);
    }

    /** A band of the given thickness between two points, with square ends. */
    public UiQuads line(double x0, double y0, double x1, double y1, double thickness, int color) {
        double length = Math.hypot(x1 - x0, y1 - y0);
        if (length == 0 || thickness <= 0) return this;
        double acrossX = -(y1 - y0) / length * thickness / 2;
        double acrossY = (x1 - x0) / length * thickness / 2;
        return quad(x0 - acrossX, y0 - acrossY, x0 + acrossX, y0 + acrossY,
                x1 + acrossX, y1 + acrossY, x1 - acrossX, y1 - acrossY, color);
    }

    /** Corners in order around the shape, in either direction. */
    public UiQuads quad(double x0, double y0, double x1, double y1, double x2, double y2, double x3, double y3,
                        int color) {
        if (size == colors.length) {
            colors = Arrays.copyOf(colors, size * 2);
            corners = Arrays.copyOf(corners, size * 16);
        }
        // The game skips faces seen from behind, so both directions are stored as the visible one.
        double area = x0 * y1 - x1 * y0 + x1 * y2 - x2 * y1 + x2 * y3 - x3 * y2 + x3 * y0 - x0 * y3;
        boolean flip = area > 0;
        int at = size * 8;
        corners[at] = (float) x0;
        corners[at + 1] = (float) y0;
        corners[at + 2] = (float) (flip ? x3 : x1);
        corners[at + 3] = (float) (flip ? y3 : y1);
        corners[at + 4] = (float) x2;
        corners[at + 5] = (float) y2;
        corners[at + 6] = (float) (flip ? x1 : x3);
        corners[at + 7] = (float) (flip ? y1 : y3);
        colors[size++] = color;
        return this;
    }

    float corner(int quad, int index) {
        return corners[quad * 8 + index];
    }

    public void draw(UiContext context) {
        if (size == 0 || context.opacity() <= 0) return;
        int[] shown = colors;
        if (context.opacity() < 1) {
            shown = new int[size];
            for (int i = 0; i < size; i++) shown[i] = UiPaint.withAlpha(colors[i], context.opacity());
        }
        UiPlatform.quads(context.graphics(), corners, shown, size);
    }
}
