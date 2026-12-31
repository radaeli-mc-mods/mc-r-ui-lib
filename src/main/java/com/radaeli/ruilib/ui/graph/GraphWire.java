package com.radaeli.ruilib.ui.graph;

/** A connection, always from an output to an input. */
public record GraphWire(PinRef from, PinRef to) {
    /** How a wire is drawn right now. */
    public enum Look {
        /** In use: full color. */
        LIT,
        /** Part of the graph, but nothing used it lately. */
        DIM,
        /** Ran this moment. */
        FIRED,
        /** Not running yet: dashed. */
        DRAFT,
        /** Cannot work: dotted, in the error color. */
        ERROR
    }

    public GraphWire {
        if (!from.output() || to.output()) throw new IllegalArgumentException("A wire goes from an output to an input");
    }
}
