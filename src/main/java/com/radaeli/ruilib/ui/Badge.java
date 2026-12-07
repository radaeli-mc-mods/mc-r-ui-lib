package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/** Compact non-clickable status pill rendered with a translucent semantic tint. */
public final class Badge extends UiComponent {
    private static final int HORIZONTAL_PADDING = 10;
    private static final int VERTICAL_PADDING = 4;

    private Component text;
    private int color;
    private UiTextStyle textStyle = UiTextStyle.SMALL;

    public Badge(Component text, int color) {
        this.text = Objects.requireNonNull(text, "text");
        this.color = color;
    }

    /** Updates the displayed badge text. */
    public Badge setText(Component text) {
        this.text = Objects.requireNonNull(text, "text");
        return this;
    }

    /** Updates the semantic ARGB tint used for the pill and its label. */
    public Badge setColor(int color) {
        this.color = color;
        return this;
    }

    /** Sets the typography scale used to measure and render the badge label. */
    public Badge setTextStyle(UiTextStyle textStyle) {
        this.textStyle = Objects.requireNonNull(textStyle, "textStyle");
        return this;
    }

    public Component text() {
        return text;
    }

    public int color() {
        return color;
    }

    public UiTextStyle textStyle() {
        return textStyle;
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        int width = UiText.width(font, text, theme, textStyle) + HORIZONTAL_PADDING;
        int height = UiText.height(font, theme, textStyle) + VERTICAL_PADDING;
        return new UiSize(width, height).constrain(maxWidth, maxHeight);
    }

    @Override
    public void render(UiContext context) {
        UiPaint.badge(context, bounds(), color);
        int textHeight = UiText.height(context.font(), context.theme(), textStyle);
        UiPaint.textCentered(context, text, bounds().centerX(),
                bounds().centerY() - textHeight / 2, color, textStyle);
    }
}
