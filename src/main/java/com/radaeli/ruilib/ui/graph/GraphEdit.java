package com.radaeli.ruilib.ui.graph;

import java.util.List;
import java.util.Set;

/** A change the player asked for. Each one is a whole gesture, so it is also one step to undo. */
public sealed interface GraphEdit {
    /** For {@link com.radaeli.ruilib.ui.UndoStack#record(Object, Object)}: small changes in a row that are undone together. */
    default Object group() { return null; }

    /** New position of a node or a frame. */
    record Position(int id, int x, int y) {
    }

    /** A nudge was made with the arrow keys. */
    record Move(List<Position> positions, boolean nudge) implements GraphEdit {
        public Move {
            positions = List.copyOf(positions);
        }

        @Override
        public Object group() { return nudge ? List.of("nudge", positions.stream().map(Position::id).toList()) : null; }
    }

    /** New size of a frame or a note. */
    record Resize(int id, int width, int height) implements GraphEdit {
    }

    /** The graph, or part of it, was tidied up. Nodes, frames and notes move, and frames change size, all in one step. */
    record Arrange(List<Position> positions, List<Resize> sizes) implements GraphEdit {
        public Arrange {
            positions = List.copyOf(positions);
            sizes = List.copyOf(sizes);
        }

        public boolean isEmpty() { return positions.isEmpty() && sizes.isEmpty(); }
    }

    /** New title of a frame, or text of a note. */
    record SetText(int id, String text) implements GraphEdit {
    }

    /**
     * Nodes, frames and notes to take away, with the wires of the nodes. Deleting a frame leaves what is inside.
     * {@link GraphWires#bridges} keeps the order of execution around the nodes that go.
     */
    record Delete(Set<Integer> ids) implements GraphEdit {
        public Delete {
            ids = Set.copyOf(ids);
        }
    }

    record Connect(GraphWire wire) implements GraphEdit {
    }

    record Disconnect(GraphWire wire) implements GraphEdit {
    }

    /** The end of a wire was taken to another input. */
    record Reconnect(GraphWire old, GraphWire wire) implements GraphEdit {
    }

    /** A null value clears the field. */
    record SetNumber(int node, String field, Double value) implements GraphEdit {
        @Override
        public Object group() { return List.of("number", node, field); }
    }

    /** A null value clears the field. */
    record SetChoice(int node, String field, String value) implements GraphEdit {
    }

    /** The new text of a {@link GraphField#text} field. */
    record SetFieldText(int node, String field, String text) implements GraphEdit {
    }

    /** A link of the node was clicked, in a row or in the footer. */
    record RowAction(int node, String action) implements GraphEdit {
    }
}
