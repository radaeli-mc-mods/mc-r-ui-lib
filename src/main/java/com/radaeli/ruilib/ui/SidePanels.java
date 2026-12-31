package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;

import java.util.Objects;

/** A main area with a {@link SidePanel} at one side or both, which gets the room they leave. */
public final class SidePanels extends UiContainer {
    private final SidePanel left;
    private final UiComponent main;
    private final SidePanel right;
    private Font lastFont;
    private UiTheme lastTheme;

    /** Either panel may be null. */
    public SidePanels(SidePanel left, UiComponent main, SidePanel right) {
        this.left = left;
        this.main = Objects.requireNonNull(main, "main");
        this.right = right;
        add(main);
        if (left != null) add(left).setRight(false);
        if (right != null) add(right).setRight(true);
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        UiSize size = main.measure(font, theme, maxWidth, maxHeight);
        return new UiSize(size.width() + shown(left, maxWidth) + shown(right, maxWidth), size.height()).constrain(maxWidth, maxHeight);
    }

    /** The panel at the left, or null. */
    public SidePanel left() { return left; }

    public UiComponent main() { return main; }

    /** The panel at the right, or null. */
    public SidePanel right() { return right; }

    private static int shown(SidePanel panel, int room) { return panel == null ? 0 : panel.shownWidth(room / 3); }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        lastFont = font;
        lastTheme = theme;
        Bounds at = bounds();
        int leftWidth = shown(left, at.width());
        int rightWidth = shown(right, at.width());
        if (left != null) left.layout(font, theme, new Bounds(at.x(), at.y(), leftWidth, at.height()));
        if (right != null) right.layout(font, theme, new Bounds(at.right() - rightWidth, at.y(), rightWidth, at.height()));
        main.layout(font, theme, new Bounds(at.x() + leftWidth, at.y(), Math.max(0, at.width() - leftWidth - rightWidth), at.height()));
    }

    @Override
    public void render(UiContext context) {
        boolean changed = left != null && left.bounds().width() != shown(left, bounds().width())
                || right != null && right.bounds().width() != shown(right, bounds().width());
        if (changed && lastFont != null) layoutChildren(lastFont, lastTheme);
        super.render(context);
    }
}
