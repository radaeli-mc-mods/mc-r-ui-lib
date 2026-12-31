package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks a laid out component tree for the mistakes a player notices first: a control that something
 * else covers, content outside the screen or its container, and text cut without a tooltip that shows
 * the rest. Meant for automated runs over every screen, window size and language, not for each frame.
 */
public final class UiLayoutAudit {
    public enum Kind { OUTSIDE_SCREEN, OUTSIDE_PARENT, COVERED, TEXT_CUT }

    public record Problem(Kind kind, String component, Bounds bounds, String detail) {
        @Override
        public String toString() {
            return kind.name().toLowerCase(Locale.ROOT) + ": " + component + " at " + bounds.x() + "," + bounds.y()
                    + " " + bounds.width() + "x" + bounds.height() + (detail.isEmpty() ? "" : " (" + detail + ")");
        }
    }

    private final UiComponent root;
    private final Font font;
    private final UiTheme theme;
    private final Bounds screen;
    private final List<Bounds> reserved;
    private final List<Problem> problems = new ArrayList<>();

    private UiLayoutAudit(UiComponent root, Font font, UiTheme theme, Bounds screen, List<Bounds> reserved) {
        this.root = root;
        this.font = font;
        this.theme = theme;
        this.screen = screen;
        this.reserved = reserved;
    }

    /**
     * Audits a tree after layout. {@code reserved} are areas drawn over the tree that no control may
     * use, such as the slots of a {@link UiContainerScreen}. Scroll views are scrolled through all of
     * their content and left where they were.
     */
    public static List<Problem> audit(UiComponent root, Font font, UiTheme theme, int screenWidth, int screenHeight,
                                      List<Bounds> reserved) {
        UiLayoutAudit audit = new UiLayoutAudit(root, font, theme, new Bounds(0, 0, screenWidth, screenHeight), reserved);
        audit.visit(root, null, null);
        return List.copyOf(audit.problems);
    }

    /**
     * Audits what a screen shows now: its topmost overlay or its dialog when one is open, else its root and
     * its slots. A screen with a scale of its own is measured in its units, {@link UiScreen#uiWidth()}.
     */
    public static List<Problem> audit(UiView view, Font font, int screenWidth, int screenHeight) {
        List<UiOverlay> overlays = view.overlays();
        if (!overlays.isEmpty()) {
            return audit(overlays.get(overlays.size() - 1), font, view.theme(), screenWidth, screenHeight, List.of());
        }
        if (view.modal() != null) return audit(view.modal(), font, view.theme(), screenWidth, screenHeight, List.of());
        List<Bounds> slots = new ArrayList<>();
        if (view instanceof UiContainerScreen<?> screen) {
            screen.getMenu().slots.forEach(slot -> { if (slot.isActive()) slots.add(screen.slotBounds(slot)); });
        }
        List<Problem> problems = new ArrayList<>(audit(view.root(), font, view.theme(), screenWidth, screenHeight, slots));
        Bounds window = new Bounds(0, 0, screenWidth, screenHeight);
        for (Bounds slot : slots) {
            if (!inside(slot, window)) problems.add(new Problem(Kind.OUTSIDE_SCREEN, "slot", slot, ""));
        }
        return problems;
    }

    /** {@code viewport} is the visible part of the scroll view around the component, or null outside of one. */
    private void visit(UiComponent component, Bounds parent, Bounds viewport) {
        Bounds bounds = component.bounds();
        // Pages of a Tabs that are not selected, and content left out on purpose, are laid out empty.
        if (bounds.width() == 0 || bounds.height() == 0) return;
        boolean scrolled = viewport != null;
        if (!scrolled && !inside(bounds, screen)) report(Kind.OUTSIDE_SCREEN, component, "");
        else if (parent != null && !(scrolled ? fitsAcross(bounds, parent) : inside(bounds, parent))) {
            report(Kind.OUTSIDE_PARENT, component, "parent " + parent.x() + "," + parent.y() + " "
                    + parent.width() + "x" + parent.height());
        }
        if (component.isFocusable() && component.isEnabled()) checkReachable(component, viewport);
        if (!component.contentFits(font, theme) && component.tooltip() == null) report(Kind.TEXT_CUT, component, "");

        if (component instanceof ScrollView scroll) {
            int before = scroll.scrollOffset();
            for (UiComponent child : List.copyOf(scroll.children())) {
                scroll.jumpTo(before);
                scroll.jumpTo(before + child.bounds().y() - scroll.bounds().y());
                visit(child, scroll.bounds(), viewport == null ? scroll.bounds() : overlap(viewport, scroll.bounds()));
            }
            scroll.jumpTo(before);
        } else {
            for (UiComponent child : childrenOf(component)) visit(child, bounds, viewport);
        }
    }

    /** A control answers in the middle and next to each of its edges, where a neighbour would overlap it. */
    private void checkReachable(UiComponent component, Bounds viewport) {
        Bounds b = component.bounds();
        int insetX = Math.min(2, (b.width() - 1) / 2);
        int insetY = Math.min(2, (b.height() - 1) / 2);
        int[][] points = {{b.centerX(), b.centerY()}, {b.x() + insetX, b.centerY()}, {b.right() - 1 - insetX, b.centerY()},
                {b.centerX(), b.y() + insetY}, {b.centerX(), b.bottom() - 1 - insetY}};
        for (int[] point : points) {
            // A row taller than its viewport is reached by scrolling.
            if (viewport != null && !viewport.contains(point[0], point[1])) continue;
            if (reserved.stream().anyMatch(area -> area.contains(point[0], point[1]))) {
                report(Kind.COVERED, component, "by a slot at " + point[0] + "," + point[1]);
                return;
            }
            UiComponent hit = root.hitTest(point[0], point[1]);
            if (hit != null && contains(component, hit)) continue;
            // Some controls leave parts of their own area alone, like the page under a tab strip.
            if (component.hitTest(point[0], point[1]) == null) continue;
            report(Kind.COVERED, component, (hit == null ? "out of reach" : "by " + name(hit))
                    + " at " + point[0] + "," + point[1]);
            return;
        }
    }

    private void report(Kind kind, UiComponent component, String detail) {
        problems.add(new Problem(kind, name(component), component.bounds(), detail));
    }

    private static String name(UiComponent component) {
        String name = component.getClass().getSimpleName();
        return name.isEmpty() ? component.getClass().getName() : name;
    }

    private static Bounds overlap(Bounds a, Bounds b) {
        int x = Math.max(a.x(), b.x());
        int y = Math.max(a.y(), b.y());
        return new Bounds(x, y, Math.max(0, Math.min(a.right(), b.right()) - x),
                Math.max(0, Math.min(a.bottom(), b.bottom()) - y));
    }

    private static boolean inside(Bounds inner, Bounds outer) {
        return fitsAcross(inner, outer) && inner.y() >= outer.y() && inner.bottom() <= outer.bottom();
    }

    private static boolean fitsAcross(Bounds inner, Bounds outer) {
        return inner.x() >= outer.x() && inner.right() <= outer.right();
    }

    private static boolean contains(UiComponent container, UiComponent sought) {
        boolean[] found = {false};
        container.visitComponents(component -> { if (component == sought) found[0] = true; });
        return found[0];
    }

    /** Direct children, for any component that exposes its contents through {@link UiComponent#visitComponents}. */
    private static List<UiComponent> childrenOf(UiComponent component) {
        List<UiComponent> descendants = new ArrayList<>();
        component.visitComponents(found -> { if (found != component) descendants.add(found); });
        List<UiComponent> children = new ArrayList<>();
        while (!descendants.isEmpty()) {
            UiComponent child = descendants.get(0);
            children.add(child);
            child.visitComponents(descendants::remove);
        }
        return children;
    }
}
