package com.radaeli.ruilib.ui;

import java.util.ArrayList;
import java.util.List;

/** The open overlays, the last one on top, and which of them a pointer position concerns. */
final class OverlayStack {
    private final List<UiOverlay> open = new ArrayList<>();

    boolean isEmpty() { return open.isEmpty(); }

    /** A copy: overlays open and close others while they are being drawn or clicked. */
    List<UiOverlay> all() { return List.copyOf(open); }

    UiOverlay top() { return open.isEmpty() ? null : open.get(open.size() - 1); }

    boolean contains(UiOverlay overlay) { return open.contains(overlay); }

    void push(UiOverlay overlay) { open.add(overlay); }

    /** The topmost overlay under a point, or null. */
    UiOverlay at(double x, double y) {
        for (int index = open.size() - 1; index >= 0; index--) {
            if (open.get(index).bounds().contains(x, y)) return open.get(index);
        }
        return null;
    }

    /** Takes out an overlay and everything above it, topmost first. */
    List<UiOverlay> removeFrom(UiOverlay overlay) {
        List<UiOverlay> removed = new ArrayList<>();
        int from = open.indexOf(overlay);
        if (from < 0) return removed;
        while (open.size() > from) removed.add(open.remove(open.size() - 1));
        return removed;
    }

    /** The lowest overlay an outside click closes, with all above it: it stops at one that stays open. */
    UiOverlay lowestDismissable() {
        UiOverlay lowest = null;
        for (int index = open.size() - 1; index >= 0 && open.get(index).closeOnOutsideClick(); index--) {
            lowest = open.get(index);
        }
        return lowest;
    }
}
