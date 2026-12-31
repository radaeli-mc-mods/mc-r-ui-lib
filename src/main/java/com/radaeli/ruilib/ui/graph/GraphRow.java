package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * One line of a node: an optional pin on each side, cells from the left and cells from the right. A row
 * with an {@code action} is a link, reported as {@link GraphEdit.RowAction}.
 */
public record GraphRow(GraphPin input, GraphPin output, List<GraphCell> left, List<GraphCell> right, String action) {
    public GraphRow {
        left = List.copyOf(left);
        right = List.copyOf(right);
    }

    private static List<GraphCell> text(Component text) {
        return text.getString().isEmpty() ? List.of() : List.of(new GraphCell.Text(text));
    }

    /** An input with its name and live value. */
    public static GraphRow input(GraphPin pin) {
        return new GraphRow(pin, null, text(pin.label()),
                pin.type().flow() ? List.of() : List.of(new GraphCell.Value(pin.id(), false)), null);
    }

    /** A free input, whose fixed value is set on the node. */
    public static GraphRow input(GraphPin pin, GraphField field) {
        return new GraphRow(pin, null, text(pin.label()), List.of(new GraphCell.Field(field)), null);
    }

    /** An output with its name and live value; one that says what runs next has its name beside the pin. */
    public static GraphRow output(GraphPin pin) {
        if (pin.type().flow()) return new GraphRow(null, pin, List.of(), text(pin.label()), null);
        return new GraphRow(null, pin, text(pin.label()), List.of(new GraphCell.Value(pin.id(), true)), null);
    }

    public static GraphRow cells(List<GraphCell> left, List<GraphCell> right) {
        return new GraphRow(null, null, left, right, null);
    }

    public static GraphRow action(String action, Component label) {
        return new GraphRow(null, null, List.of(), text(label), action);
    }
}
