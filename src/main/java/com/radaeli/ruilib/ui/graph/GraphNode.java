package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.UiIcon;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Everything a node shows, except the live values. Two equal nodes look the same, which is how the canvas
 * knows it need not measure again.
 *
 * @param flowIn  pin on the left of the header, or null
 * @param flowOut pin on the right of the header, or null
 * @param status  or null
 * @param footer  or null
 */
public record GraphNode(int id, int x, int y, int width, UiIcon icon, int iconColor, Component title, Component subtitle,
                        GraphPin flowIn, GraphPin flowOut, List<GraphRow> rows, Status status, Footer footer, State state) {
    public enum State {
        NORMAL,
        /** What it stands for is not there: dashed border. */
        MISSING,
        ERROR
    }

    /** The light in the header; hollow when off. */
    public record Status(int color, boolean hollow, Component tip) {
    }

    /** A last line, only when there is something to say. A draft footer is striped. An action makes it a link. */
    public record Footer(Component text, GraphValue.Tone tone, boolean draft, String action) {
        public Footer {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(tone, "tone");
        }

        public static Footer warning(Component text) {
            return new Footer(text, GraphValue.Tone.WARNING, false, null);
        }

        public static Footer draft(Component text) {
            return new Footer(text, GraphValue.Tone.MUTED, true, null);
        }
    }

    public GraphNode {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(subtitle, "subtitle");
        Objects.requireNonNull(state, "state");
        if (width < 48) throw new IllegalArgumentException("A node is at least 48 wide");
        rows = List.copyOf(rows);
    }

    /** The pin with this id on that side, or null. */
    public GraphPin pin(String pin, boolean output) {
        for (GraphPin each : pins(output)) if (each.id().equals(pin)) return each;
        return null;
    }

    /** The pins of a side from top to bottom, the one in the header first. */
    public List<GraphPin> pins(boolean output) {
        List<GraphPin> pins = new ArrayList<>();
        GraphPin header = output ? flowOut : flowIn;
        if (header != null) pins.add(header);
        for (GraphRow row : rows) {
            GraphPin pin = output ? row.output() : row.input();
            if (pin != null) pins.add(pin);
        }
        return pins;
    }

    public static Builder at(int id, int x, int y, int width) {
        return new Builder(id, x, y, width);
    }

    public static final class Builder {
        private final int id;
        private final int x;
        private final int y;
        private final int width;
        private final List<GraphRow> rows = new ArrayList<>();
        private UiIcon icon;
        private int iconColor;
        private Component title = Component.empty();
        private Component subtitle = Component.empty();
        private GraphPin flowIn;
        private GraphPin flowOut;
        private Status status;
        private Footer footer;
        private State state = State.NORMAL;

        private Builder(int id, int x, int y, int width) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
        }

        public Builder title(Component title, Component subtitle) {
            this.title = title;
            this.subtitle = subtitle;
            return this;
        }

        /** Reuse the same icon object, so that equal nodes stay equal. */
        public Builder icon(UiIcon icon, int color) {
            this.icon = icon;
            this.iconColor = color;
            return this;
        }

        public Builder flowIn(GraphPin pin) {
            flowIn = pin;
            return this;
        }

        public Builder flowOut(GraphPin pin) {
            flowOut = pin;
            return this;
        }

        public Builder row(GraphRow row) {
            rows.add(row);
            return this;
        }

        public Builder status(Status status) {
            this.status = status;
            return this;
        }

        public Builder footer(Footer footer) {
            this.footer = footer;
            return this;
        }

        public Builder state(State state) {
            this.state = state;
            return this;
        }

        public GraphNode build() {
            return new GraphNode(id, x, y, width, icon, iconColor, title, subtitle, flowIn, flowOut, rows, status, footer, state);
        }
    }
}
