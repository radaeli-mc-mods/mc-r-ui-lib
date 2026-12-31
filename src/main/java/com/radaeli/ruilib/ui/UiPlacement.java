package com.radaeli.ruilib.ui;

import java.util.List;

/** Where something that floats goes: beside its anchor, on the screen, on another side when it does not fit. */
public final class UiPlacement {
    public enum Side {
        TOP, BOTTOM, LEFT, RIGHT;

        Side opposite() {
            return switch (this) {
                case TOP -> BOTTOM;
                case BOTTOM -> TOP;
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
            };
        }

        boolean vertical() {
            return this == TOP || this == BOTTOM;
        }
    }

    /** Free space kept between what floats and the edge of the screen. */
    static final int MARGIN = 4;
    /** With less room than this on every side, covering the anchor is better than a sliver. */
    private static final int LEAST_ROOM = 24;

    private UiPlacement() {
    }

    /**
     * Tries the wanted side, then the opposite one, then the other two. When none has room, it takes the
     * roomier of the first two and shrinks to it, so the anchor stays visible.
     */
    public static Bounds beside(Bounds anchor, UiSize size, Side side, Alignment alignment, int gap,
                                int screenWidth, int screenHeight) {
        int width = Math.min(size.width(), Math.max(0, screenWidth - MARGIN * 2));
        int height = Math.min(size.height(), Math.max(0, screenHeight - MARGIN * 2));
        List<Side> tries = side.vertical() ? List.of(side, side.opposite(), Side.RIGHT, Side.LEFT)
                : List.of(side, side.opposite(), Side.BOTTOM, Side.TOP);
        for (Side candidate : tries) {
            if (room(anchor, candidate, gap, screenWidth, screenHeight) >= (candidate.vertical() ? height : width)) {
                return at(anchor, width, height, candidate, alignment, gap, screenWidth, screenHeight);
            }
        }
        int wanted = room(anchor, side, gap, screenWidth, screenHeight);
        int opposite = room(anchor, side.opposite(), gap, screenWidth, screenHeight);
        Side best = opposite > wanted ? side.opposite() : side;
        int most = Math.max(wanted, opposite);
        if (most >= LEAST_ROOM) {
            if (best.vertical()) height = most;
            else width = most;
        }
        return at(anchor, width, height, best, alignment, gap, screenWidth, screenHeight);
    }

    /** Opens down and to the right of a point, and towards the other side of it where the screen ends. */
    public static Bounds atPoint(double x, double y, UiSize size, int screenWidth, int screenHeight) {
        int width = Math.min(size.width(), Math.max(0, screenWidth - MARGIN * 2));
        int height = Math.min(size.height(), Math.max(0, screenHeight - MARGIN * 2));
        int left = (int) x;
        int top = (int) y;
        if (left + width > screenWidth - MARGIN) left -= width;
        if (top + height > screenHeight - MARGIN) top -= height;
        return new Bounds(clamp(left, width, screenWidth), clamp(top, height, screenHeight), width, height);
    }

    private static int room(Bounds anchor, Side side, int gap, int screenWidth, int screenHeight) {
        return switch (side) {
            case TOP -> anchor.y() - gap - MARGIN;
            case BOTTOM -> screenHeight - MARGIN - anchor.bottom() - gap;
            case LEFT -> anchor.x() - gap - MARGIN;
            case RIGHT -> screenWidth - MARGIN - anchor.right() - gap;
        };
    }

    private static Bounds at(Bounds anchor, int width, int height, Side side, Alignment alignment, int gap,
                             int screenWidth, int screenHeight) {
        int x = switch (side) {
            case LEFT -> anchor.x() - gap - width;
            case RIGHT -> anchor.right() + gap;
            default -> aligned(anchor.x(), anchor.width(), width, alignment);
        };
        int y = switch (side) {
            case TOP -> anchor.y() - gap - height;
            case BOTTOM -> anchor.bottom() + gap;
            default -> aligned(anchor.y(), anchor.height(), height, alignment);
        };
        return new Bounds(clamp(x, width, screenWidth), clamp(y, height, screenHeight), width, height);
    }

    private static int aligned(int start, int length, int size, Alignment alignment) {
        return switch (alignment) {
            case START, STRETCH -> start;
            case CENTER -> start + (length - size) / 2;
            case END -> start + length - size;
        };
    }

    private static int clamp(int start, int size, int screen) {
        return Math.max(MARGIN, Math.min(start, screen - MARGIN - size));
    }
}
