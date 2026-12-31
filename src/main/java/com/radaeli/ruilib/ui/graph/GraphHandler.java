package com.radaeli.ruilib.ui.graph;

/** Receives what the player does on a {@link NodeCanvas}. */
public interface GraphHandler {
    void edit(GraphEdit edit);

    /** The player wants a new node there. The wire that was dropped stays in sight while an overlay is open. */
    default void addRequested(GraphPlace place) {
    }

    /** Another node, frame or wire is selected, or none. */
    default void selectionChanged() {
    }
}
