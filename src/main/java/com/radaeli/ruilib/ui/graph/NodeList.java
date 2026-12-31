package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Tooltip;
import com.radaeli.ruilib.ui.UiClip;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiIcons;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiText;
import com.radaeli.ruilib.ui.UiTextStyle;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Choices under headings that fold, or in order of relevance while searching. Scrolls. */
final class NodeList extends UiComponent {
    private static final int HEADING = 13;
    private static final int ROW = 15;
    private static final int LEFT = 5;
    private static final int RECENT = 3;

    /** A heading, or a choice. */
    private record Line(String heading, Component title, NodeChoice choice) {
        int height() { return choice == null ? HEADING : ROW; }
    }

    private final Consumer<NodeChoice> chosen;
    private final Set<String> folded = new HashSet<>();
    private final List<Line> lines = new ArrayList<>();
    private List<NodeChoice> choices = List.of();
    private List<String> recent = List.of();
    private String query = "";
    private int highlighted = -1;
    private int pressed = -1;
    private int scroll;
    private double lastX = Double.NaN;
    private double lastY = Double.NaN;
    /** Whether Enter chooses the highlighted one, which then shows also without the pointer. */
    boolean keyboard = true;

    NodeList(Consumer<NodeChoice> chosen) { this.chosen = chosen; }

    void setChoices(List<NodeChoice> choices, List<String> recent) {
        boolean first = !this.recent.equals(recent);
        this.choices = List.copyOf(choices);
        this.recent = List.copyOf(recent);
        rebuild(first);
    }

    void setQuery(String query) {
        this.query = query;
        rebuild(true);
    }

    private void rebuild(boolean first) {
        NodeChoice before = highlighted();
        lines.clear();
        if (!query.isBlank()) {
            for (NodeChoice choice : ChoiceSearch.find(choices, query)) lines.add(new Line(null, null, choice));
        } else {
            Map<String, List<NodeChoice>> groups = new LinkedHashMap<>();
            Map<String, Component> titles = new LinkedHashMap<>();
            List<NodeChoice> last = new ArrayList<>();
            for (String id : recent) for (NodeChoice choice : choices) if (last.size() < RECENT && choice.id().equals(id)) last.add(choice);
            if (!last.isEmpty()) {
                groups.put("\0recent", last);
                titles.put("\0recent", Component.translatable("r_ui_lib.graph.recent"));
            }
            for (NodeChoice choice : choices) {
                String name = choice.category().getString();
                titles.putIfAbsent(name, choice.category());
                groups.computeIfAbsent(name, key -> new ArrayList<>()).add(choice);
            }
            groups.forEach((name, group) -> {
                lines.add(new Line(name, titles.get(name), null));
                if (!folded.contains(name)) for (NodeChoice choice : group) lines.add(new Line(name, null, choice));
            });
        }
        highlighted = -1;
        for (int i = 0; i < lines.size(); i++) {
            NodeChoice choice = lines.get(i).choice();
            if (choice == null) continue;
            if (highlighted < 0) highlighted = i;
            if (first || before == null) break;
            if (choice.id().equals(before.id())) {
                highlighted = i;
                break;
            }
        }
        scroll = first ? 0 : clamp(scroll);
    }

    NodeChoice highlighted() { return highlighted < 0 ? null : lines.get(highlighted).choice(); }

    void choose() { if (highlighted() != null) chosen.accept(highlighted()); }

    /** Goes to the next choice, around the ends. */
    void move(int step) {
        if (highlighted < 0) return;
        do highlighted = Math.floorMod(highlighted + step, lines.size()); while (lines.get(highlighted).choice() == null);
        int top = offset(highlighted);
        // The heading above the first choice comes along.
        int show = highlighted > 0 && lines.get(highlighted - 1).choice() == null ? top - HEADING : top;
        if (show < scroll) scroll = show;
        else if (top + ROW > scroll + bounds().height()) scroll = clamp(top + ROW - bounds().height());
    }

    private int offset(int index) {
        int offset = 0;
        for (int i = 0; i < index; i++) offset += lines.get(i).height();
        return offset;
    }

    int contentHeight() { return Math.max(ROW, offset(lines.size())); }

    private int clamp(int value) { return Math.max(0, Math.min(value, contentHeight() - bounds().height())); }

    private Bounds lineBounds(int index) {
        return new Bounds(bounds().x(), bounds().y() + offset(index) - scroll, bounds().width(), lines.get(index).height());
    }

    private int lineAt(double x, double y) {
        if (!bounds().contains(x, y)) return -1;
        for (int i = 0; i < lines.size(); i++) if (lineBounds(i).contains(x, y)) return i;
        return -1;
    }

    NodeChoice choiceAt(double x, double y) {
        int line = lineAt(x, y);
        return line < 0 ? null : lines.get(line).choice();
    }

    /** Where a choice is on the screen, scrolled into sight, or null. The last one counts, below the recent ones. */
    Bounds reveal(String id) {
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (lines.get(i).choice() == null || !lines.get(i).choice().id().equals(id)) continue;
            int top = offset(i);
            if (top < scroll) scroll = top;
            else if (top + ROW > scroll + bounds().height()) scroll = clamp(top + ROW - bounds().height());
            return lineBounds(i);
        }
        return null;
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(120, contentHeight()).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) { scroll = clamp(scroll); }

    @Override
    public void render(UiContext context) {
        int under = lineAt(context.mouseX(), context.mouseY());
        boolean moved = context.mouseX() != lastX || context.mouseY() != lastY;
        // Where the pointer was when the list opened says nothing about what the player wants.
        if (moved && !Double.isNaN(lastX) && under >= 0 && lines.get(under).choice() != null) highlighted = under;
        lastX = context.mouseX();
        lastY = context.mouseY();
        UiPalette palette = context.theme().palette();
        Font font = context.font();
        try (UiClip ignored = UiClip.push(context, bounds())) {
            if (lines.isEmpty()) {
                UiPaint.text(context, UiText.ellipsize(font, Component.translatable(query.isBlank() ? "r_ui_lib.graph.none_fits" : "r_ui_lib.graph.none_found"),
                        bounds().width() - LEFT * 2), bounds().x() + LEFT, bounds().y() + 4, palette.mutedText(), UiTextStyle.BODY);
            }
            for (int i = 0; i < lines.size(); i++) {
                Bounds row = lineBounds(i);
                if (row.bottom() <= bounds().y() || row.y() >= bounds().bottom()) continue;
                Line line = lines.get(i);
                if (line.choice() == null) {
                    UiIcons arrow = folded.contains(line.heading()) ? UiIcons.RIGHT : UiIcons.DOWN;
                    arrow.render(context, row.x() + LEFT, row.y() + (arrow == UiIcons.RIGHT ? 4 : 5), palette.mutedText());
                    UiPaint.text(context, UiText.ellipsize(font, line.title(), row.width() - LEFT - 14), row.x() + LEFT + 9, row.y() + 3,
                            i == under ? palette.text() : palette.mutedText(), UiTextStyle.BODY);
                } else {
                    renderChoice(context, line.choice(), row, i == under || keyboard && i == highlighted);
                }
            }
        }
        int hidden = contentHeight() - bounds().height();
        if (hidden > 0) {
            int size = Math.max(8, bounds().height() * bounds().height() / contentHeight());
            int top = bounds().y() + (bounds().height() - size) * scroll / hidden;
            UiPaint.rect(context, new Bounds(bounds().right() - 2, top, 2, size), palette.divider() | 0xFF000000);
        }
    }

    static void renderChoice(UiContext context, NodeChoice choice, Bounds row, boolean lit) {
        UiPalette palette = context.theme().palette();
        Font font = context.font();
        if (lit) UiPaint.rect(context, row, palette.buttonHover());
        int left = row.x() + LEFT;
        int right = row.right() - LEFT;
        int textY = row.y() + 4;
        if (choice.icon() != null) choice.icon().render(context, left, row.centerY() - choice.icon().height(font, context.theme()) / 2, choice.color());
        left += 14;
        if (choice.status() != null) {
            Bounds light = new Bounds(right - 5, row.centerY() - 2, 5, 5);
            if (choice.status().hollow()) UiPaint.outline(context, light, palette.mutedText());
            else UiPaint.rect(context, light, choice.status().color());
            right -= 9;
        }
        int label = font.width(choice.label());
        int detail = font.width(choice.detail());
        // The name matters more; what is left goes to the detail, if it is enough to be read.
        int rest = right - left - label - 6;
        if (detail > 0 && rest >= Math.min(detail, 60)) {
            var shown = UiText.ellipsize(font, choice.detail(), rest);
            UiPaint.text(context, shown, right - Math.min(detail, font.width(shown)), textY, palette.mutedText(), UiTextStyle.BODY);
        }
        UiPaint.text(context, UiText.ellipsize(font, choice.label(), right - left), left, textY, palette.text(), UiTextStyle.BODY);
    }

    @Override
    public Tooltip tooltipAt(double mouseX, double mouseY) {
        NodeChoice choice = choiceAt(mouseX, mouseY);
        if (choice == null) return null;
        GraphNode.Status status = choice.status();
        return status == null || status.tip() == null ? null : Tooltip.of(status.tip());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int line = lineAt(mouseX, mouseY);
        if (button != 0 || line < 0) return false;
        if (lines.get(line).choice() == null) {
            String heading = lines.get(line).heading();
            if (!folded.remove(heading)) folded.add(heading);
            rebuild(false);
            return false;
        }
        pressed = line;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (pressed < 0 || button != 0) return false;
        int line = pressed;
        pressed = -1;
        if (line == lineAt(mouseX, mouseY)) chosen.accept(lines.get(line).choice());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!bounds().contains(mouseX, mouseY)) return false;
        scroll = clamp(scroll - (int) Math.round(scrollY * ROW * 2));
        return true;
    }
}
