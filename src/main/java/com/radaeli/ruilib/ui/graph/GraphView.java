package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The graph a {@link NodeCanvas} shows, owned by whoever uses it. The canvas never changes it: it asks for
 * a {@link GraphEdit} and shows what this returns afterwards.
 */
public interface GraphView {
    /** From back to front. */
    List<GraphNode> nodes();

    /** A wire whose pin is gone needs a {@link GraphPin#missing} pin in the node, or it is not drawn. */
    List<GraphWire> wires();

    default List<GraphFrame> frames() {
        return List.of();
    }

    default List<GraphNote> notes() {
        return List.of();
    }

    /** Changes whenever nodes, wires, frames or notes do. The lists are only read again then. */
    long revision();

    /** What a pin carries now, asked every frame for the rows in sight. */
    default GraphValue value(PinRef pin) {
        return GraphValue.NONE;
    }

    /** Asked every frame for the wires in sight. */
    default GraphWire.Look look(GraphWire wire) {
        return GraphWire.Look.LIT;
    }

    /** Why these two may not be connected, or null when they may. The first is an output, the second an input. */
    Component refusal(PinRef from, PinRef to);

    /** While true nothing can be changed, only looked at. */
    default boolean readOnly() {
        return false;
    }
}
