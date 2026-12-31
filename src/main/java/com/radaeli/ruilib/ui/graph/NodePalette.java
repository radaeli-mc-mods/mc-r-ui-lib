package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.DragSource;
import com.radaeli.ruilib.ui.SearchField;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiView;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;

/** Everything that can be added to a {@link NodeCanvas}, to drag onto it or to click. Goes well in a side panel. */
public final class NodePalette extends UiContainer implements DragSource {
    private static final int SEARCH = 18;
    private static final int GAP = 3;

    private final NodeCanvas canvas;
    private final NodeList list;
    private final SearchField search;

    public NodePalette(NodeCanvas canvas) {
        this.canvas = Objects.requireNonNull(canvas, "canvas");
        list = new NodeList(canvas::add);
        search = new SearchField(Component.translatable("r_ui_lib.graph.search")) {
            @Override
            public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
                switch (keyCode) {
                    case GLFW.GLFW_KEY_DOWN -> list.move(1);
                    case GLFW.GLFW_KEY_UP -> list.move(-1);
                    case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> list.choose();
                    default -> { return super.keyPressed(keyCode, scanCode, modifiers); }
                }
                return true;
            }
        };
        search.setMaxLength(64);
        search.setResponder(list::setQuery);
        add(search);
        add(list);
    }

    /** What is listed now; the search, the folded headings and the place in the list stay. */
    public NodePalette setChoices(List<NodeChoice> choices) {
        list.setChoices(choices, List.of());
        return this;
    }

    /** Where a choice is on the screen, scrolled into sight, or null while it is not listed. */
    public Bounds choiceArea(String id) { return list.reveal(id); }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(130, SEARCH + GAP + list.contentHeight()).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds at = bounds();
        search.layout(font, theme, new Bounds(at.x(), at.y(), at.width(), SEARCH));
        list.layout(font, theme, new Bounds(at.x(), at.y() + SEARCH + GAP, at.width(), Math.max(0, at.height() - SEARCH - GAP)));
    }

    @Override
    public void render(UiContext context) {
        list.keyboard = search.isFocused();
        super.render(context);
    }

    @Override
    public Object dragPayload(double mouseX, double mouseY) { return canvas.isReadOnly() ? null : list.choiceAt(mouseX, mouseY); }

    @Override
    public void renderDragged(UiContext context, double mouseX, double mouseY) {
        UiView screen = canvas.view();
        if (screen == null || !(screen.draggedPayload() instanceof NodeChoice choice)) return;
        int width = 24 + context.font().width(choice.label());
        Bounds at = new Bounds((int) mouseX - 9, (int) mouseY - 8, width, 15);
        UiPaint.rect(context, at, context.theme().palette().button() | 0xFF000000);
        // Only the name: the width is made for it.
        NodeList.renderChoice(context, choice.withStatus(null).withDetail(Component.empty()), at, false);
        UiPaint.outline(context, at, context.theme().palette().focus());
    }
}
