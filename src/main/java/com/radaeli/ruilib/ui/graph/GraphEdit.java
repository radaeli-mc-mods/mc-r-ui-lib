package com.radaeli.ruilib.ui.graph;

import java.util.List;

/** A change the player asked for. Each one is a whole gesture, so it is also one step to undo. */
public sealed interface GraphEdit {
    /** New position of a node or a frame. */
    record Position(int id, int x, int y) {
    }

    record Move(List<Position> positions) implements GraphEdit {
        public Move {
            positions = List.copyOf(positions);
        }
    }

    record ResizeFrame(int frame, int width, int height) implements GraphEdit {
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
    }

    /** A null value clears the field. */
    record SetChoice(int node, String field, String value) implements GraphEdit {
    }

    /** A link of the node was clicked, in a row or in the footer. */
    record RowAction(int node, String action) implements GraphEdit {
    }
}
