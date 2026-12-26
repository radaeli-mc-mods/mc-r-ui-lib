package com.radaeli.ruilib.ui;

/**
 * A component that can be dragged onto a {@link DropTarget} of the same screen. The press still
 * reaches whatever is under the pointer; the drag starts, and cancels that press, once the pointer
 * moves away from it. Escape gives up the drag.
 */
public interface DragSource {
    /** What a drag started at this point hands over, or null when there is nothing to drag there. */
    Object dragPayload(double mouseX, double mouseY);

    /** Draws what follows the pointer, above everything else on the screen. */
    void renderDragged(UiContext context, double mouseX, double mouseY);
}
