package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiClip;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiQuads;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTransform;
import com.radaeli.ruilib.ui.ItemRenderer;
import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Scaled content inside a clip: the wheel zooms around the pointer, dragging moves, a click marks a card. */
final class ZoomDemo extends UiComponent {
    private static final double[] ZOOMS = {0.5, 1, 1.5, 2};
    private static final Bounds[] CARDS = {new Bounds(16, 16, 80, 40), new Bounds(136, 48, 80, 40)};
    private final UiQuads quads = new UiQuads();
    private final Label note = new Label(Component.literal("Clipped at any zoom")).setOverflow(UiText.Overflow.CLIP, 1);
    private UiTransform view = UiTransform.IDENTITY;
    private int zoom = 1;
    private int marked = -1;

    void setZoom(int step) {
        zoom = Math.max(0, Math.min(ZOOMS.length - 1, step));
        view = UiTransform.scaled(ZOOMS[zoom]);
    }

    int marked() { return marked; }

    /** Where a card is on the screen right now. */
    Bounds cardBounds(int index) { return placed().toOuter(CARDS[index]); }

    private UiTransform placed() {
        return view.within(UiTransform.translated(bounds().x(), bounds().y()));
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(240, 110).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        note.layout(font, theme, new Bounds(CARDS[0].x() + 6, CARDS[0].y() + 6, CARDS[0].width() - 12, 10));
    }

    @Override
    public void render(UiContext context) {
        UiPalette palette = context.theme().palette();
        UiPaint.card(context, bounds());
        UiTransform placed = placed();
        var pose = context.graphics().pose();
        try (UiClip ignored = UiClip.push(context, new Bounds(bounds().x() + 1, bounds().y() + 1,
                Math.max(0, bounds().width() - 2), Math.max(0, bounds().height() - 2)))) {
            pose.pushPose();
            try {
                placed.applyTo(pose);
                UiContext inner = context.withPointer(placed.toInnerX(context.mouseX()), placed.toInnerY(context.mouseY()));
                quads.clear();
                Bounds seen = placed.toInner(bounds());
                int line = UiPaint.withAlpha(palette.border(), 0.35);
                for (int x = Math.floorDiv(seen.x(), 16) * 16; x < seen.right(); x += 16) quads.rect(x, seen.y(), x + 1, seen.bottom(), line);
                for (int y = Math.floorDiv(seen.y(), 16) * 16; y < seen.bottom(); y += 16) quads.rect(seen.x(), y, seen.right(), y + 1, line);
                wire(CARDS[0].right(), CARDS[0].centerY(), CARDS[1].x(), CARDS[1].centerY(), palette.accent());
                quads.draw(inner);
                for (int i = 0; i < CARDS.length; i++) {
                    UiPaint.card(inner, CARDS[i], CARDS[i].contains(inner.mouseX(), inner.mouseY()), i == marked, false);
                }
                note.render(inner);
                ItemRenderer.render(inner, new ItemStack(Items.OBSERVER, 15), CARDS[1].x() + 8, CARDS[1].y() + 12);
            } finally {
                pose.popPose();
            }
        }
    }

    private void wire(double x0, double y0, double x1, double y1, int color) {
        double bend = Math.max(16, (x1 - x0) / 2);
        double lastX = x0;
        double lastY = y0;
        for (int i = 1; i <= 24; i++) {
            double t = i / 24.0;
            double s = 1 - t;
            double x = s * s * s * x0 + 3 * s * s * t * (x0 + bend) + 3 * s * t * t * (x1 - bend) + t * t * t * x1;
            double y = s * s * s * y0 + 3 * s * s * t * y0 + 3 * s * t * t * y1 + t * t * t * y1;
            quads.line(lastX, lastY, x, y, 2, color);
            lastX = x;
            lastY = y;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        marked = -1;
        for (int i = 0; i < CARDS.length; i++) {
            if (CARDS[i].contains(placed().toInnerX(mouseX), placed().toInnerY(mouseY))) marked = i;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        view = new UiTransform(view.x() + dragX, view.y() + dragY, view.scale());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!bounds().contains(mouseX, mouseY)) return false;
        zoom = Math.max(0, Math.min(ZOOMS.length - 1, zoom + (int) Math.signum(scrollY)));
        view = view.zoomedTo(ZOOMS[zoom], mouseX - bounds().x(), mouseY - bounds().y());
        return true;
    }
}
