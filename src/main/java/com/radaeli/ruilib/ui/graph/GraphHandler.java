package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** Receives what the player does on a {@link NodeCanvas}. Nothing but {@link #copy} is asked for while the graph is read only. */
public interface GraphHandler {
    void edit(GraphEdit edit);

    /** What can be added there: everything in the open, only what fits after a pin or on a wire. */
    default List<NodeChoice> choices(GraphPlace place) { return List.of(); }

    /** Adds what was chosen, connected to the pin or put on the wire of the place. Returns its id, which gets selected. */
    default OptionalInt add(NodeChoice choice, GraphPlace place) { return OptionalInt.empty(); }

    /**
     * A wire was dropped on a pin that does not take it. Return true after offering something else there, such as a node
     * that turns one into the other; otherwise the canvas says why it was refused.
     */
    default boolean refused(PinRef output, PinRef input, double screenX, double screenY) { return false; }

    /** More items for the menu of the right button, above those of the canvas. */
    default List<ContextMenu.Item> menu(Set<Integer> ids) { return List.of(); }

    default void undo() {
    }

    default void redo() {
    }

    /** Remembers these; {@link GraphWires#inside} gives the wires that go along. */
    default void copy(Set<Integer> ids) {
    }

    /** Adds what was copied, its top left corner there. Returns the new ids, which get selected. */
    default Set<Integer> paste(int x, int y) { return Set.of(); }

    /** Adds a copy of these beside them, without touching what was copied. Returns the new ids, which get selected. */
    default Set<Integer> duplicate(Set<Integer> ids) { return Set.of(); }

    /** Adds a frame with these bounds, which are around the selection. Returns its id. */
    default OptionalInt frame(Bounds area) { return OptionalInt.empty(); }

    /** Something else is selected, or nothing. */
    default void selectionChanged() {
    }
}
