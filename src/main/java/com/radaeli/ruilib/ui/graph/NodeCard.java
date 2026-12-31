package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiQuads;
import com.radaeli.ruilib.ui.UiText;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Measures and paints one node. Texts are cut again only when the node or one of its live values changes. */
final class NodeCard {
    static final int HEADER = 26;
    static final int ROW = 13;
    private static final int BOTTOM = 4;
    private static final int PADDING = 9;
    private static final int GAP = 4;
    private static final int ARROW = 8;
    private static final int LIGHT = 7;

    /** How a pin looks while a wire is being pulled. */
    enum PinLook { NORMAL, OFFERED, REFUSED, CAUGHT }

    interface PinLooks {
        PinLook of(PinRef pin);
    }

    /** What the pointer finds inside the card. */
    enum Kind { TEXT, FIELD, LESS, MORE, ACTION }

    /** A cell in its place, in coordinates of the card. The tip tells what does not fit, or explains the value. */
    record Slot(Kind kind, Bounds bounds, FormattedCharSequence text, int color, GraphField field, String action, Component tip) {
    }

    GraphNode node;
    /** Where the card is shown, which differs from its node while it is dragged. */
    int x;
    int y;
    private int height;
    private Font font;
    private UiTheme theme;
    private FormattedCharSequence title;
    private FormattedCharSequence subtitle;
    private boolean titleCut;
    private final List<List<Slot>> slots = new ArrayList<>();
    private final List<List<GraphValue>> values = new ArrayList<>();
    private Slot footer;

    NodeCard(GraphNode node) {
        show(node);
    }

    void show(GraphNode node) {
        x = node.x();
        y = node.y();
        if (node.equals(this.node)) return;
        this.node = node;
        height = HEADER + node.rows().size() * ROW + BOTTOM + (node.footer() == null ? 0 : ROW);
        font = null;
    }

    int width() { return node.width(); }

    int height() { return height; }

    Bounds bounds() { return new Bounds(x, y, node.width(), height); }

    /** Center of a pin on the canvas, or null when the node has none with that id. */
    double[] pinCenter(PinRef pin) {
        double centerX = x + (pin.output() ? node.width() - 0.5 : 0.5);
        GraphPin header = pin.output() ? node.flowOut() : node.flowIn();
        if (header != null && header.id().equals(pin.pin())) return new double[]{centerX, y + HEADER / 2.0 - 0.5};
        for (int row = 0; row < node.rows().size(); row++) {
            GraphPin each = pin.output() ? node.rows().get(row).output() : node.rows().get(row).input();
            if (each != null && each.id().equals(pin.pin())) {
                return new double[]{centerX, y + HEADER + row * ROW + ROW / 2.0};
            }
        }
        return null;
    }

    /** Where to press for the next step, beside a free pin that says what runs next; null without one. */
    Bounds nextButton(java.util.Set<PinRef> linked) {
        PinRef pin = freeFlow(linked);
        if (pin == null) return null;
        double[] center = pinCenter(pin);
        return new Bounds(x + node.width() + 14, (int) Math.floor(center[1]) - 5, 11, 11);
    }

    PinRef freeFlow(java.util.Set<PinRef> linked) {
        for (GraphPin pin : node.pins(true)) {
            PinRef ref = PinRef.output(node.id(), pin.id());
            if (pin.type().flow() && !pin.missing() && !linked.contains(ref)) return ref;
        }
        return null;
    }

    Slot slotAt(double canvasX, double canvasY) {
        double localX = canvasX - x;
        double localY = canvasY - y;
        if (footer != null && footer.bounds().contains(localX, localY)) return footer;
        for (List<Slot> row : slots) for (Slot slot : row) if (slot.bounds().contains(localX, localY)) return slot;
        return null;
    }

    Slot field(String id) {
        for (List<Slot> row : slots) {
            for (Slot slot : row) if (slot.kind() == Kind.FIELD && slot.field().id().equals(id)) return slot;
        }
        return null;
    }

    Slot action(String id) {
        for (List<Slot> row : slots) for (Slot slot : row) if (id.equals(slot.action())) return slot;
        return footer != null && id.equals(footer.action()) ? footer : null;
    }

    Component headerTip(double canvasX, double canvasY) {
        GraphNode.Status status = node.status();
        if (status != null && status.tip() != null && lightBounds().contains(canvasX - x, canvasY - y)) return status.tip();
        return titleCut && canvasY - y < HEADER ? node.title() : null;
    }

    private Bounds lightBounds() { return new Bounds(node.width() - PADDING - LIGHT, HEADER / 2 - 4, LIGHT, LIGHT); }

    // Texts

    void update(UiContext context, GraphStyle style, GraphView graph) {
        boolean fresh = font != context.font() || theme != context.theme();
        if (fresh) {
            font = context.font();
            theme = context.theme();
            int room = node.width() - 2 * PADDING - (node.icon() == null ? 0 : 14) - (node.status() == null ? 0 : LIGHT + GAP);
            title = UiText.ellipsize(font, node.title(), room);
            subtitle = UiText.ellipsize(font, node.subtitle(), room);
            titleCut = font.width(node.title()) > room;
            slots.clear();
            values.clear();
            GraphNode.Footer foot = node.footer();
            footer = foot == null ? null : new Slot(foot.action() == null ? Kind.TEXT : Kind.ACTION,
                    new Bounds(1, height - ROW, node.width() - 2, ROW - 1),
                    UiText.ellipsize(font, foot.text(), node.width() - 12), tone(style, foot.tone()), null, foot.action(),
                    font.width(foot.text()) > node.width() - 12 ? foot.text() : null);
        }
        for (int row = 0; row < node.rows().size(); row++) {
            List<GraphValue> now = new ArrayList<>();
            GraphRow content = node.rows().get(row);
            read(content.left(), graph, now);
            read(content.right(), graph, now);
            if (fresh) {
                values.add(now);
                slots.add(place(content, row, now, style));
            } else if (!now.equals(values.get(row))) {
                values.set(row, now);
                slots.set(row, place(content, row, now, style));
            }
        }
    }

    private void read(List<GraphCell> cells, GraphView graph, List<GraphValue> values) {
        for (GraphCell cell : cells) {
            if (cell instanceof GraphCell.Value value) values.add(graph.value(new PinRef(node.id(), value.pin(), value.output())));
        }
    }

    private static int tone(GraphStyle style, GraphValue.Tone tone) {
        return switch (tone) {
            case NORMAL -> style.text();
            case MUTED -> style.quiet();
            case WARNING -> style.warning();
            case ERROR -> style.error();
        };
    }

    private List<Slot> place(GraphRow content, int row, List<GraphValue> now, GraphStyle style) {
        List<Slot> placed = new ArrayList<>();
        int top = HEADER + row * ROW;
        int leftValues = (int) content.left().stream().filter(cell -> cell instanceof GraphCell.Value).count();
        int end = node.width() - PADDING;
        int nextValue = now.size();
        for (int i = content.right().size() - 1; i >= 0; i--) {
            GraphCell cell = content.right().get(i);
            GraphValue value = cell instanceof GraphCell.Value ? now.get(--nextValue) : null;
            int width = Math.min(natural(cell, value), Math.max(0, end - PADDING));
            add(placed, content, cell, value, end - width, width, top, style);
            end -= width + GAP;
        }
        int start = PADDING;
        nextValue = 0;
        for (GraphCell cell : content.left()) {
            GraphValue value = cell instanceof GraphCell.Value && nextValue < leftValues ? now.get(nextValue++) : null;
            int width = Math.min(natural(cell, value), Math.max(0, end - start));
            add(placed, content, cell, value, start, width, top, style);
            start += width + GAP;
        }
        return placed;
    }

    private int natural(GraphCell cell, GraphValue value) {
        if (cell instanceof GraphCell.Text text) return font.width(text.text());
        if (value != null) return font.width(value.text());
        GraphField field = ((GraphCell.Field) cell).field();
        return Math.max(20, font.width(field.shown()) + 7) + (field.stepper() ? 2 * ARROW : 0);
    }

    private void add(List<Slot> placed, GraphRow content, GraphCell cell, GraphValue value, int left, int width, int top, GraphStyle style) {
        if (cell instanceof GraphCell.Field each) {
            GraphField field = each.field();
            int inset = field.stepper() ? ARROW : 0;
            if (field.stepper()) {
                placed.add(new Slot(Kind.LESS, new Bounds(left, top, ARROW, ROW), null, 0, field, null, null));
                placed.add(new Slot(Kind.MORE, new Bounds(left + width - ARROW, top, ARROW, ROW), null, 0, field, null, null));
            }
            int box = Math.max(0, width - 2 * inset);
            placed.add(new Slot(Kind.FIELD, new Bounds(left + inset, top + 1, box, ROW - 2),
                    UiText.ellipsize(font, field.shown(), Math.max(0, box - 5)), style.text(), field, null, null));
            return;
        }
        Component text = value == null ? ((GraphCell.Text) cell).text() : value.text();
        Component tip = value != null && value.tip() != null ? value.tip() : font.width(text) > width ? text : null;
        int color = value != null ? tone(style, value.tone()) : content.action() != null ? style.quiet() : style.label();
        placed.add(new Slot(content.action() == null ? Kind.TEXT : Kind.ACTION, new Bounds(left, top, width, ROW),
                UiText.ellipsize(font, text, width), color, null, content.action(), tip));
    }

    // Painting

    void paint(UiContext context, GraphStyle style, UiQuads quads, boolean selected, java.util.Set<PinRef> linked,
               PinLooks looks, Slot hovered, boolean editable) {
        int right = x + node.width();
        int bottom = y + height;
        quads.clear();
        body(quads, style, selected);
        quads.rect(x + 1, y + 1, right - 1, y + HEADER - 1, style.header());
        quads.rect(x + 1, y + HEADER - 1, right - 1, y + HEADER, style.border());
        GraphNode.Status status = node.status();
        if (status != null) {
            Bounds light = lightBounds();
            quads.rect(x + light.x(), y + light.y(), x + light.right(), y + light.bottom(), status.hollow() ? style.label() : style.background());
            quads.rect(x + light.x() + 1, y + light.y() + 1, x + light.right() - 1, y + light.bottom() - 1, status.hollow() ? style.header() : status.color());
        }
        if (node.footer() != null) {
            int top = bottom - ROW;
            if (node.footer().draft()) stripes(quads, x + 1, top, right - 1, bottom - 1, style);
            quads.rect(x + 1, top, right - 1, top + 1, style.border());
        }
        for (int row = 0; row < slots.size(); row++) for (Slot slot : slots.get(row)) box(quads, style, slot, hovered, editable);
        pins(quads, style, linked, looks);
        if (editable) {
            PinRef free = freeFlow(linked);
            if (free != null) {
                Bounds next = nextButton(linked);
                boolean over = next.contains(context.mouseX(), context.mouseY());
                int color = node.pin(free.pin(), true).type().color();
                quads.rect(right + 5, next.y() + 4, next.x(), next.y() + 7, UiPaint.withAlpha(color, 0.35));
                quads.rect(next.x(), next.y(), next.right(), next.bottom(), over ? style.selected() : style.link());
                quads.rect(next.x() + 1, next.y() + 1, next.right() - 1, next.bottom() - 1, style.card());
                plus(quads, next, over ? style.selected() : style.link());
            }
        }
        quads.draw(context);
        if (node.icon() != null) node.icon().render(context, x + PADDING, y + (HEADER - node.icon().height(font, theme)) / 2, node.iconColor());
        int textX = x + PADDING + (node.icon() == null ? 0 : 14);
        boolean two = !node.subtitle().getString().isEmpty();
        text(context, title, textX, y + (two ? 4 : 9), style.text());
        if (two) text(context, subtitle, textX, y + 14, style.quiet());
        for (int row = 0; row < slots.size(); row++) {
            GraphRow content = node.rows().get(row);
            boolean gone = content.input() != null && content.input().missing() || content.output() != null && content.output().missing();
            for (Slot slot : slots.get(row)) {
                if (slot.text() == null) continue;
                boolean lit = slot == hovered && slot.kind() == Kind.ACTION;
                int left = x + slot.bounds().x();
                if (slot.kind() == Kind.FIELD) left += (slot.bounds().width() - font.width(slot.text()) + 1) / 2;
                text(context, slot.text(), left, y + HEADER + row * ROW + 3, lit ? style.selected() : slot.color());
                if (gone && slot.kind() == Kind.TEXT) {
                    UiPaint.rect(context, new Bounds(left, y + HEADER + row * ROW + 6, font.width(slot.text()), 1), slot.color());
                }
            }
        }
        if (footer != null) {
            text(context, footer.text(), x + 6, bottom - ROW + 3, footer == hovered && footer.kind() == Kind.ACTION ? style.selected() : footer.color());
        }
    }

    /** From far away only the icon and the title, big enough to read. */
    void paintFar(UiContext context, GraphStyle style, UiQuads quads, boolean selected, int scale) {
        quads.clear();
        body(quads, style, selected);
        quads.draw(context);
        int iconWidth = node.icon() == null ? 0 : node.icon().width(font, theme) * scale;
        int room = Math.max(1, (node.width() - 14 - (iconWidth == 0 ? 0 : iconWidth + 6)) / scale);
        int lineHeight = 9 * scale + 2;
        int lines = Math.max(1, Math.min(2, (height - 4) / lineHeight));
        List<FormattedCharSequence> shown = font.split(node.title(), room);
        if (shown.size() > lines) {
            List<FormattedCharSequence> cut = new ArrayList<>(shown.subList(0, lines - 1));
            String rest = node.title().getString();
            for (int i = 0; i < lines - 1; i++) rest = rest.substring(Math.min(rest.length(), length(shown.get(i)))).stripLeading();
            cut.add(UiText.ellipsize(font, Component.literal(rest), room));
            shown = cut;
        }
        int top = y + (height - shown.size() * lineHeight + 2) / 2;
        if (node.icon() != null) {
            scaled(context, x + 6, y + (height - node.icon().height(font, theme) * scale) / 2, scale,
                    () -> node.icon().render(context, 0, 0, node.iconColor()));
        }
        int left = x + 7 + (iconWidth == 0 ? 0 : iconWidth + 6);
        for (FormattedCharSequence line : shown) {
            scaled(context, left, top, scale, () -> text(context, line, 0, 0, style.text()));
            top += lineHeight;
        }
    }

    private static int length(FormattedCharSequence line) {
        int[] count = {0};
        line.accept((index, format, codePoint) -> {
            count[0] += Character.charCount(codePoint);
            return true;
        });
        return count[0];
    }

    static void scaled(UiContext context, int x, int y, int scale, Runnable drawing) {
        var pose = context.graphics().pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
        drawing.run();
        pose.popPose();
    }

    static void text(UiContext context, FormattedCharSequence text, int x, int y, int color) {
        context.graphics().drawString(context.font(), text, x, y, UiPaint.withAlpha(color, context.opacity()), false);
    }

    private void body(UiQuads quads, GraphStyle style, boolean selected) {
        int right = x + node.width();
        int bottom = y + height;
        quads.rect(x + 2, bottom, right + 2, bottom + 2, style.shadow());
        quads.rect(right, y + 2, right + 2, bottom, style.shadow());
        boolean missing = node.state() == GraphNode.State.MISSING;
        int border = selected || missing ? style.selected() : node.state() == GraphNode.State.ERROR ? style.error() : style.border();
        if (selected) quads.rect(x - 1, y - 1, right + 1, bottom + 1, border);
        quads.rect(x, y, right, bottom, missing && !selected ? style.background() : border);
        if (missing && !selected) {
            for (int at = 0; at < node.width(); at += 7) {
                quads.rect(x + at, y, Math.min(right, x + at + 4), y + 1, border);
                quads.rect(x + at, bottom - 1, Math.min(right, x + at + 4), bottom, border);
            }
            for (int at = 0; at < height; at += 7) {
                quads.rect(x, y + at, x + 1, Math.min(bottom, y + at + 4), border);
                quads.rect(right - 1, y + at, right, Math.min(bottom, y + at + 4), border);
            }
        }
        quads.rect(x + 1, y + 1, right - 1, bottom - 1, style.card());
    }

    private static void stripes(UiQuads quads, int left, int top, int right, int bottom, GraphStyle style) {
        quads.rect(left, top, right, bottom, style.stripeDark());
        for (int line = top; line < bottom; line++) {
            for (int at = left - 8 + (bottom - line) % 8; at < right; at += 8) {
                quads.rect(Math.max(left, at), line, Math.min(right, at + 4), line + 1, style.stripeLight());
            }
        }
    }

    private void box(UiQuads quads, GraphStyle style, Slot slot, Slot hovered, boolean editable) {
        boolean lit = editable && slot == hovered;
        int left = x + slot.bounds().x();
        int top = y + slot.bounds().y();
        switch (slot.kind()) {
            case FIELD -> {
                quads.rect(left, top, x + slot.bounds().right(), y + slot.bounds().bottom(), lit ? style.link() : style.fieldBorder());
                quads.rect(left + 1, top + 1, x + slot.bounds().right() - 1, y + slot.bounds().bottom() - 1, style.field());
            }
            case LESS, MORE -> {
                if (!editable) return;
                int color = lit ? style.selected() : style.link();
                for (int i = 0; i < 5; i++) {
                    int step = Math.abs(i - 2);
                    int at = slot.kind() == Kind.LESS ? left + 2 + step : left + 5 - step;
                    quads.rect(at, top + 4 + i, at + 1, top + 5 + i, color);
                }
            }
            default -> { }
        }
    }

    static void plus(UiQuads quads, Bounds box, int color) {
        int middleX = box.x() + box.width() / 2;
        int middleY = box.y() + box.height() / 2;
        quads.rect(middleX - 2, middleY, middleX + 3, middleY + 1, color);
        quads.rect(middleX, middleY - 2, middleX + 1, middleY + 3, color);
    }

    private void pins(UiQuads quads, GraphStyle style, java.util.Set<PinRef> linked, PinLooks looks) {
        for (int side = 0; side < 2; side++) {
            for (GraphPin pin : node.pins(side == 1)) {
                PinRef ref = new PinRef(node.id(), pin.id(), side == 1);
                double[] center = pinCenter(ref);
                PinLook look = looks.of(ref);
                double size = look == PinLook.CAUGHT ? 1.5 : 1;
                if (look == PinLook.OFFERED || look == PinLook.CAUGHT) pin.type().shape().add(quads, center[0], center[1], size * 1.35, 0x66FFFFFF);
                int color = look == PinLook.REFUSED ? UiPaint.mixColor(style.card(), pin.type().color(), 0.2) : pin.type().color();
                pin.type().shape().add(quads, center[0], center[1], size, color);
                if (pin.missing() || !linked.contains(ref)) pin.type().shape().addHole(quads, center[0], center[1], size, style.background());
            }
        }
    }

    /** The wires a pull may end on, by the state of each pin; used by the canvas to keep one map. */
    static PinLooks looks(Map<PinRef, PinLook> looks) {
        return pin -> looks.getOrDefault(pin, PinLook.NORMAL);
    }
}
