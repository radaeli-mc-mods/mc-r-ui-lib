package com.radaeli.ruilib.ui;

/** A component that takes, or reacts to, what a {@link DragSource} hands over. */
public interface DropTarget {
    /**
     * Called on every frame of a drag, and once with a null payload when the drag ends. {@code over}
     * is true while the pointer is on this component or on anything inside it.
     */
    default void dragMoved(Object payload, boolean over, double mouseX, double mouseY) { }

    /** Takes the payload. False leaves it to the next target outwards, and a drag nobody takes ends without effect. */
    boolean drop(Object payload, double mouseX, double mouseY);
}
