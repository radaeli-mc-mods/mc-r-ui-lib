package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiTransform;

/** Where a whole graph goes in a corner of its canvas, and which part of it is in sight. */
final class Minimap {
    static final int WIDTH = 112;
    static final int HEIGHT = 70;
    private static final int MARGIN = 6;

    /** The frame of the map on the screen. */
    final Bounds area;
    /** From positions of the canvas to the screen. */
    final UiTransform map;
    /** What the player sees of the canvas, in canvas positions. */
    final double left;
    final double top;
    final double right;
    final double bottom;

    private Minimap(Bounds area, UiTransform map, double left, double top, double right, double bottom) {
        this.area = area;
        this.map = map;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    /**
     * Null when everything is in sight already, or the canvas is too small to give a corner away.
     *
     * @param content what the nodes take, in canvas positions
     * @param canvas  where the canvas is on the screen
     * @param view    from canvas positions to the screen
     */
    static Minimap of(Bounds content, Bounds canvas, UiTransform view) {
        if (content == null || canvas.width() < 3 * WIDTH || canvas.height() < 2 * HEIGHT) return null;
        double left = view.toInnerX(canvas.x()), top = view.toInnerY(canvas.y());
        double right = view.toInnerX(canvas.right()), bottom = view.toInnerY(canvas.bottom());
        if (content.x() >= left && content.y() >= top && content.right() <= right && content.bottom() <= bottom) return null;
        return new Minimap(new Bounds(canvas.right() - WIDTH - MARGIN, canvas.bottom() - HEIGHT - MARGIN, WIDTH, HEIGHT),
                null, left, top, right, bottom).mapped(content);
    }

    private Minimap mapped(Bounds content) {
        double x0 = Math.min(content.x(), left), y0 = Math.min(content.y(), top);
        double x1 = Math.max(content.right(), right), y1 = Math.max(content.bottom(), bottom);
        double scale = Math.min((WIDTH - 4) / (x1 - x0), (HEIGHT - 4) / (y1 - y0));
        return new Minimap(area, new UiTransform(area.x() + WIDTH / 2.0 - (x0 + x1) / 2 * scale, area.y() + HEIGHT / 2.0 - (y0 + y1) / 2 * scale, scale),
                left, top, right, bottom);
    }
}
