package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A small panel beside the control it belongs to. It follows the anchor, turns to another side when the
 * screen ends and never covers the anchor while there is room anywhere.
 */
public final class Popover extends UiOverlay {
    private final UiComponent content;
    private final Supplier<Bounds> anchor;
    private UiPlacement.Side side = UiPlacement.Side.BOTTOM;
    private Alignment alignment = Alignment.START;
    private int gap = 2;
    private Insets paddingOverride;
    private Bounds placedFor = Bounds.EMPTY;

    /** Anchored to a component, wherever it is at the moment. */
    public Popover(UiComponent anchor, UiComponent content) {
        this(Objects.requireNonNull(anchor, "anchor")::bounds, content);
    }

    /** Anchored to an area that is not a component, in screen units. */
    public Popover(Supplier<Bounds> anchor, UiComponent content) {
        this.anchor = Objects.requireNonNull(anchor, "anchor");
        this.content = Objects.requireNonNull(content, "content");
    }

    public UiComponent content() { return content; }

    /** The side it opens to while there is room there; below by default. */
    public Popover setSide(UiPlacement.Side side) {
        this.side = Objects.requireNonNull(side, "side");
        requestLayout();
        return this;
    }

    /** How it lines up with the anchor; {@link Alignment#STRETCH} makes it at least as wide as the anchor. */
    public Popover setAlignment(Alignment alignment) {
        this.alignment = Objects.requireNonNull(alignment, "alignment");
        requestLayout();
        return this;
    }

    public Popover setGap(int gap) {
        if (gap < 0) throw new IllegalArgumentException("gap cannot be negative");
        this.gap = gap;
        requestLayout();
        return this;
    }

    /** Space around the content; null uses the theme's card padding. */
    public Popover setPadding(Insets padding) {
        this.paddingOverride = padding;
        requestLayout();
        return this;
    }

    private Insets padding(UiTheme theme) {
        return paddingOverride == null ? theme.tokens().cardPadding() : paddingOverride;
    }

    @Override
    protected boolean needsLayout() {
        return !anchor.get().equals(placedFor);
    }

    @Override
    protected Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        placedFor = anchor.get();
        UiSize size = measure(font, theme, Math.max(0, screenWidth - UiPlacement.MARGIN * 2),
                Math.max(0, screenHeight - UiPlacement.MARGIN * 2));
        if (alignment == Alignment.STRETCH && side.vertical()) {
            size = new UiSize(Math.max(size.width(), placedFor.width()), size.height());
        }
        return UiPlacement.beside(placedFor, size, side, alignment, gap, screenWidth, screenHeight);
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        Insets padding = padding(theme);
        int across = padding.left() + padding.right();
        int down = padding.top() + padding.bottom();
        UiSize inner = content.measure(font, theme, Math.max(0, maxWidth - across), Math.max(0, maxHeight - down));
        return new UiSize(inner.width() + across, inner.height() + down).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        content.layout(font, theme, bounds().inset(padding(theme)));
    }

    @Override
    public void render(UiContext context) {
        paintBacking(context, bounds(), context.theme().palette().panel(), context.theme().tokens().radii().large());
        UiPaint.panel(context, bounds());
        content.render(context);
    }

    @Override
    public void visitComponents(Consumer<UiComponent> visitor) {
        visitor.accept(this);
        content.visitComponents(visitor);
    }

    @Override
    public void visitFocusable(Consumer<UiComponent> visitor) {
        if (isEnabled()) content.visitFocusable(visitor);
    }

    @Override
    public UiComponent inspectionHitTest(double x, double y) {
        if (!bounds().contains(x, y)) return null;
        UiComponent hit = content.inspectionHitTest(x, y);
        return hit == null ? this : hit;
    }

    @Override
    public UiComponent hitTest(double mouseX, double mouseY) {
        if (!bounds().contains(mouseX, mouseY)) return null;
        UiComponent hit = content.hitTest(mouseX, mouseY);
        return hit == null ? this : hit;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return bounds().contains(mouseX, mouseY) && content.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
