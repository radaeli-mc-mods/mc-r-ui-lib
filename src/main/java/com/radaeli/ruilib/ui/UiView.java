package com.radaeli.ruilib.ui;

import java.util.List;

/** What every toolkit screen offers, whichever vanilla screen it extends. */
public interface UiView {
    UiComponent root();

    /** The dialog above the root, or null. While one is open the root takes no input. */
    Modal modal();

    void showModal(Modal modal);

    void closeModal();

    /** Opens something above the root and the dialog; see {@link UiOverlay}. */
    default void showOverlay(UiOverlay overlay) {
        throw new UnsupportedOperationException("This view has no overlays");
    }

    /** Closes every open overlay. */
    default void closeOverlays() {
    }

    /** The open overlays, the topmost last. While one is open nothing under it takes input. */
    default List<UiOverlay> overlays() {
        return List.of();
    }

    /** Where an area of the component tree is in the game's GUI units, which other mods such as JEI use. */
    default Bounds toGui(Bounds bounds) {
        return bounds;
    }

    UiTheme theme();

    ToastHost toastHost();

    /** True while an inventory picker stack follows the pointer, waiting to be dropped on an ItemSlot. */
    boolean isCarryingItem();

    /** What a {@link DragSource} is handing over right now, or null while nothing is being dragged. */
    Object draggedPayload();
}
