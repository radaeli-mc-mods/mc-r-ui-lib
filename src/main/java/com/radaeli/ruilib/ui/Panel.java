package com.radaeli.ruilib.ui;

import java.util.Objects;

/** Theme-aware framed content region. Put an explicit Row/Column/Grid inside for child layout. */
public final class Panel extends UiFrame {
    private Integer background;
    private SurfaceVariant surface = SurfaceVariant.DEFAULT;
    private AccentEdge accentEdge = AccentEdge.NONE;
    private int accentColor;
    private int accentThickness = 2;

    public Panel setSurface(SurfaceVariant variant) { surface = Objects.requireNonNull(variant); return this; }
    /** Null restores the theme panel; an ARGB value supplies a flat local background. */
    public Panel setBackground(Integer background) { this.background = background; return this; }

    /** Configures an optional inner-edge accent stripe using the default 2px thickness. */
    public Panel setAccentStripe(AccentEdge edge, int color) {
        return setAccentStripe(edge, color, 2);
    }

    /** Configures an optional inner-edge accent stripe with explicit thickness. */
    public Panel setAccentStripe(AccentEdge edge, int color, int thickness) {
        if (thickness < 0) throw new IllegalArgumentException("thickness must not be negative");
        this.accentEdge = Objects.requireNonNull(edge, "edge");
        this.accentColor = color;
        this.accentThickness = thickness;
        return this;
    }

    public AccentEdge accentEdge() { return accentEdge; }
    public int accentColor() { return accentColor; }
    public int accentThickness() { return accentThickness; }

    public Panel(UiComponent content) {
        this(content, null);
    }

    public Panel(UiComponent content, Insets padding) {
        super(content, padding);
    }

    public UiComponent contentComponent() {
        return content();
    }

    @Override
    public void render(UiContext context) {
        if (surface==SurfaceVariant.PLAIN) UiPaint.rect(context,bounds(),background==null?context.theme().palette().panel():background);
        else if(context.theme().skin().surface(context,bounds(),surface,background)) { }
        else if (background == null) UiPaint.panel(context, bounds());
        else UiPaint.rect(context, bounds(), background);
        UiPaint.accentStripe(context, bounds(), accentEdge, accentColor, accentThickness,
                context.theme().tokens().radii().large());
        content().render(context);
    }
}
