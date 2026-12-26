package com.radaeli.ruilib.ui;

/** What every toolkit screen offers, whichever vanilla screen it extends. */
public interface UiView {
    UiComponent root();

    /** The dialog above the root, or null. While one is open the root takes no input. */
    Modal modal();

    void showModal(Modal modal);

    void closeModal();

    UiTheme theme();

    ToastHost toastHost();

    /** True while an inventory picker stack follows the pointer, waiting to be dropped on an ItemSlot. */
    boolean isCarryingItem();

    /** What a {@link DragSource} is handing over right now, or null while nothing is being dragged. */
    Object draggedPayload();
}
