package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;

import java.util.Objects;

/**
 * Something that floats above the screen and its dialog, opened with {@link UiView#showOverlay}. Overlays
 * stack: the last one opened has the keyboard, Escape closes it, and a click outside all of them closes
 * them all. What is under an open overlay takes no input.
 */
public abstract class UiOverlay extends UiComponent {
    private Runnable onClose = () -> { };
    private boolean closeOnOutsideClick = true;
    private boolean layoutPending;
    /** The stack this overlay is open in, or null. */
    UiHost host;
    /** What had the keyboard before, which gets it back. */
    UiComponent focusBefore;

    /** Where the overlay goes on a screen of this size. */
    protected abstract Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight);

    /** True when the overlay must move or resize, asked before each frame. */
    protected boolean needsLayout() {
        return false;
    }

    /**
     * Whether a click outside that closed the overlay also reaches what is under it. A context menu lets
     * the right button through, so the next menu opens with one click.
     */
    protected boolean passesOutsideClick(int button) {
        return false;
    }

    /** Places the overlay again before the next frame, after its content changed size. */
    public final void requestLayout() {
        layoutPending = true;
    }

    final boolean takeLayoutRequest() {
        boolean wanted = layoutPending || needsLayout();
        layoutPending = false;
        return wanted;
    }

    final void layoutInScreen(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        layout(font, theme, place(font, theme, screenWidth, screenHeight));
    }

    public final boolean isOpen() {
        return host != null;
    }

    /** Closes this overlay and the ones above it. */
    public final void close() {
        if (host != null) host.closeOverlay(this);
    }

    public final boolean closeOnOutsideClick() {
        return closeOnOutsideClick;
    }

    public UiOverlay setCloseOnOutsideClick(boolean close) {
        closeOnOutsideClick = close;
        return this;
    }

    /** Hides what is behind: the colors of a theme may be translucent, and two texts on top of each other are unreadable. */
    static void paintBacking(UiContext context, Bounds bounds, int color, int radius) {
        if (!context.theme().skin().pixelated()) UiPaint.roundedRect(context, bounds, color | 0xFF000000, radius);
    }

    /** Runs once each time the overlay closes, whatever closed it. */
    public UiOverlay setOnClose(Runnable onClose) {
        this.onClose = Objects.requireNonNull(onClose, "onClose");
        return this;
    }

    /** Escape was pressed: called before the overlay closes, so an editor can drop what was typed. */
    protected void escaped() {
    }

    void closed() {
        onClose.run();
    }
}
