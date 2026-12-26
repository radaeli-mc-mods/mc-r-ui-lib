package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;

/**
 * Vertically stacks children in a clipped viewport with mouse-wheel scrolling. While the content is
 * taller than the viewport, the scrollbar has a lane of its own on the right: no child is laid out
 * under it, so the bar never covers a control or takes its clicks.
 */
public final class ScrollView extends UiContainer implements DropTarget {
    /** Distance from the top and bottom edges in which a drag scrolls the content, and its speed at the edge. */
    private static final int DRAG_EDGE = 16;
    private static final double DRAG_PIXELS_PER_SECOND = 160;
    private final Integer gapOverride;
    private int scrollOffset;
    private double visualScrollOffset;
    private int contentHeight;
    private Font lastFont;
    private UiTheme lastTheme;
    private boolean draggingScrollbar;
    private long dragScrolledAt;
    private double dragScrollRest;
    private SurfaceVariant surface=SurfaceVariant.DEFAULT;
    public ScrollView setSurface(SurfaceVariant surface){this.surface=java.util.Objects.requireNonNull(surface);return this;}

    public ScrollView() {
        this((Integer) null);
    }

    public ScrollView(int gap) {
        if (gap < 0) throw new IllegalArgumentException("gap cannot be negative");
        this.gapOverride = gap;
    }

    private ScrollView(Integer gap) {
        this.gapOverride = gap;
    }

    public int scrollOffset() {
        return scrollOffset;
    }

    public void setScrollOffset(int scrollOffset) {
        this.scrollOffset = Math.max(0, Math.min(scrollOffset, maxScrollOffset()));
        relayout();
    }

    /** Scrolls without the animation, for code that needs the final layout right away. */
    void jumpTo(int offset) {
        scrollOffset = Math.max(0, Math.min(offset, maxScrollOffset()));
        visualScrollOffset = scrollOffset;
        clearAnimation("scroll-offset");
        relayout();
    }

    public int maxScrollOffset() {
        return Math.max(0, contentHeight - bounds().height());
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        int gap = gap(theme);
        int width = 0;
        int height = 0;
        for (UiComponent child : children()) {
            UiSize size = contentSize(child, font, theme, maxWidth, maxHeight);
            width = Math.max(width, size.width());
            height += size.height();
        }
        if (children().size() > 1) height += gap * (children().size() - 1);
        return new UiSize(width, height).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        int gap = gap(theme);
        int inset=theme.skin().pixelated()?theme.skin().metrics().frameInset():0;
        int lane = theme.skin().metrics().scrollbarHitWidth();
        int full = Math.max(0, bounds().width() - inset * 2);
        lastFont = font;
        lastTheme = theme;
        // The pixelated skin keeps the lane at all times; the others only give up the width when they scroll.
        int available = theme.skin().pixelated() ? Math.max(0, full - lane) : full;
        UiSize[] sizes = measureContent(font, theme, gap, inset, available);
        if (available == full && maxScrollOffset() > 0) {
            available = Math.max(0, full - lane);
            sizes = measureContent(font, theme, gap, inset, available);
        }
        scrollOffset = Math.min(scrollOffset, maxScrollOffset());
        if(theme.skin().pixelated())visualScrollOffset=scrollOffset;

        int y = (int) Math.round(bounds().y() + inset - visualScrollOffset);
        for (int i = 0; i < children().size(); i++) {
            UiComponent child = children().get(i);
            UiSize size = sizes[i];
            int childWidth = child.preferredWidth() == null
                    ? available : Math.min(size.width(), available);
            int x = Column.alignedStart(bounds().x()+inset, available, childWidth,
                    child.preferredWidth() == null ? Alignment.STRETCH : Alignment.START);
            child.layout(font, theme, new Bounds(x, y, childWidth, size.height()));
            y += size.height() + gap;
        }
    }

    /** Measures every child at the given width and updates the content height. */
    private UiSize[] measureContent(Font font, UiTheme theme, int gap, int inset, int available) {
        UiSize[] sizes = new UiSize[children().size()];
        contentHeight = inset * 2 + gap * Math.max(0, sizes.length - 1);
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = contentSize(children().get(i), font, theme, available, 8192);
            contentHeight += sizes[i].height();
        }
        return sizes;
    }

    /** Left edge of the scrollbar's lane, or the right edge of the viewport while nothing scrolls. */
    private int laneStart() {
        UiTheme theme = lastTheme == null ? UiThemes.globalTheme() : lastTheme;
        return bounds().right() - (maxScrollOffset() > 0 ? theme.skin().metrics().scrollbarHitWidth() : 0);
    }

    private static UiSize contentSize(UiComponent child, Font font, UiTheme theme,
                                     int maxWidth, int maxHeight) {
        // A container's preferred height describes its usual viewport; scrolling needs its full content height.
        if (child instanceof UiContainer) return child.measureNatural(font, theme, maxWidth, maxHeight);
        return child.measure(font, theme, maxWidth, maxHeight);
    }

    private void relayout() {
        if (lastFont != null && lastTheme != null) layoutChildren(lastFont, lastTheme);
    }

    private int gap(UiTheme theme) {
        return gapOverride == null ? theme.tokens().smallGap() : gapOverride;
    }

    @Override
    public void render(UiContext context) {
        double previousOffset = visualScrollOffset;
        visualScrollOffset = animate(context, "scroll-offset", scrollOffset);
        if (Math.abs(previousOffset - visualScrollOffset) >= 0.01
                && lastFont != null && lastTheme != null) layoutChildren(lastFont, lastTheme);
        if(surface!=SurfaceVariant.PLAIN){if(!context.theme().skin().surface(context,bounds(),surface==SurfaceVariant.DEFAULT?SurfaceVariant.INSET:surface,WorkshopSkin.WELL))UiPaint.panel(context,bounds());}
        Bounds viewport=context.theme().skin().pixelated()?bounds().inset(Insets.all(context.theme().skin().metrics().frameInset())):bounds();
        context.graphics().enableScissor(viewport.x(),viewport.y(),viewport.right(),viewport.bottom());
        try {
            super.render(context);
        } finally {
            context.graphics().disableScissor();
        }
        if (maxScrollOffset() > 0 && bounds().height() > 0) {
            int trackX = bounds().right() - 4;
            UiPaint.rect(context, new Bounds(trackX, bounds().y(), 2, bounds().height()),
                    context.theme().palette().divider());
            int thumbHeight = scrollbarThumbHeight();
            int travel = bounds().height() - thumbHeight;
            int thumbY = bounds().y() + (travel == 0 ? 0
                    : (int) Math.round(travel * visualScrollOffset / maxScrollOffset()));
            boolean pointerOnScrollbar = bounds().contains(context.mouseX(), context.mouseY())
                    && context.mouseX() >= laneStart();
            double shown = animate(context, "scrollbar-visible", pointerOnScrollbar || draggingScrollbar ? 1 : 0);
            int thumbColor = UiPaint.withAlpha(context.theme().palette().accent(), 0.35 + shown * 0.65);
            Bounds thumb=new Bounds(trackX-1,thumbY,4,thumbHeight);
            if(!context.theme().skin().surface(context,thumb,SurfaceVariant.RAISED,context.theme().palette().button()))UiPaint.roundedRect(context,thumb,thumbColor,context.theme().tokens().radii().pill());
        }
    }

    @Override
    public UiComponent hitTest(double mouseX, double mouseY) {
        if (!isEnabled() || !bounds().contains(mouseX, mouseY)) return null;
        if (maxScrollOffset() > 0 && mouseX >= laneStart()) return this;
        for (int index = children().size() - 1; index >= 0; index--) {
            UiComponent hit = children().get(index).hitTest(mouseX, mouseY);
            if (hit != null) return hit;
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        if (!isEnabled() || !bounds().contains(mouseX, mouseY) || maxScrollOffset() == 0) return false;
        UiTheme theme = lastTheme == null ? UiThemes.globalTheme() : lastTheme;
        int nextOffset = Math.max(0, Math.min(maxScrollOffset(),
                scrollOffset - (int) Math.round(scrollY * Math.max(8, theme.tokens().largeGap()))));
        if (nextOffset == scrollOffset) return true;
        scrollOffset = nextOffset;
        relayout();
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isEnabled() || button != 0 || !bounds().contains(mouseX, mouseY) || maxScrollOffset() == 0
                || mouseX < laneStart()) return false;
        draggingScrollbar = true;
        scrollToMouse(mouseY);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!draggingScrollbar || button != 0) return false;
        scrollToMouse(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!draggingScrollbar || button != 0) return false;
        draggingScrollbar = false;
        return true;
    }

    private int scrollbarThumbHeight() {
        return Math.min(bounds().height(), Math.max(8,
                bounds().height() * bounds().height() / Math.max(1, contentHeight)));
    }

    private void scrollToMouse(double mouseY) {
        int travel = bounds().height() - scrollbarThumbHeight();
        int relative = (int) Math.round(mouseY - bounds().y() - scrollbarThumbHeight() / 2.0);
        scrollOffset = travel <= 0 ? 0
                : (int) ((long) Math.max(0, Math.min(travel, relative)) * maxScrollOffset() / travel);
        relayout();
    }

    /** Dragging near an edge brings the hidden rows in, so that any of them can be the destination. */
    @Override
    public void dragMoved(Object payload, boolean over, double mouseX, double mouseY) {
        long now = System.nanoTime();
        double seconds = dragScrolledAt == 0 ? 0 : Math.min(0.1, (now - dragScrolledAt) / 1.0e9);
        double up = bounds().y() + DRAG_EDGE - mouseY;
        double down = mouseY - (bounds().bottom() - DRAG_EDGE);
        if (payload == null || !over || maxScrollOffset() == 0 || up <= 0 && down <= 0) {
            dragScrolledAt = 0;
            dragScrollRest = 0;
            return;
        }
        dragScrolledAt = now;
        double depth = Math.min(1, Math.max(up, down) / DRAG_EDGE);
        dragScrollRest += (up > 0 ? -1 : 1) * depth * DRAG_PIXELS_PER_SECOND * seconds;
        int pixels = (int) dragScrollRest;
        dragScrollRest -= pixels;
        if (pixels != 0) jumpTo(scrollOffset + pixels);
    }

    @Override
    public boolean drop(Object payload, double mouseX, double mouseY) {
        return false;
    }

    @Override
    public void visitFocusable(java.util.function.Consumer<UiComponent> visitor) {
        if (!isEnabled()) return;
        for (UiComponent child : children()) {
            if (child.bounds().bottom() > bounds().y() && child.bounds().y() < bounds().bottom()) {
                child.visitFocusable(visitor);
            }
        }
    }
}
