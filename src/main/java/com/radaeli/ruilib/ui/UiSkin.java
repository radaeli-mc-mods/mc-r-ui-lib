package com.radaeli.ruilib.ui;
/** Optional semantic painters. Returning false preserves the original R-ui painter. */
public interface UiSkin {
    UiSkin DEFAULT = new UiSkin() { };
    default boolean pixelated() { return false; }
    default UiSkinMetrics metrics() { return UiSkinMetrics.DEFAULT; }
    default boolean surface(UiContext c, Bounds b, SurfaceVariant variant, Integer fill) { return false; }
    default boolean button(UiContext c, Bounds b, UiVisualState state) { return false; }

    /** Variant-aware button hook; defaults to delegating {@link ButtonVariant#DEFAULT} to {@link #button(UiContext, Bounds, UiVisualState)}. */
    default boolean button(UiContext c, Bounds b, UiVisualState state, ButtonVariant variant) {
        return variant == ButtonVariant.DEFAULT && button(c, b, state);
    }

    default int buttonText(UiTheme theme, boolean enabled, boolean selected) {
        return !enabled ? theme.palette().mutedText()
                : (selected ? theme.palette().accentText() : theme.palette().text());
    }

    /** Returns the foreground color for a button label/icon of the given {@link ButtonVariant}. */
    default int buttonText(UiTheme theme, boolean enabled, boolean selected, ButtonVariant variant) {
        if (!enabled) return theme.palette().mutedText();
        if (variant == ButtonVariant.PRIMARY || variant == ButtonVariant.SUCCESS) {
            return theme.palette().accentText();
        }
        if (variant == ButtonVariant.DANGER) {
            return theme.palette().error();
        }
        return buttonText(theme, enabled, selected);
    }

    /** Optional card painter hook. Returning {@code false} uses the default card renderer. */
    default boolean card(UiContext c, Bounds b, UiVisualState state) { return false; }

    /** Optional tab segment painter hook. Returning {@code false} uses the default tab renderer. */
    default boolean tab(UiContext c, Bounds b, UiVisualState state, boolean roundLeft, boolean roundRight) { return false; }
    default int inputText(UiTheme theme, boolean enabled) {
        return enabled ? theme.palette().text() : theme.palette().mutedText();
    }
}
