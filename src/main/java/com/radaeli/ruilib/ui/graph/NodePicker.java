package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.SearchField;
import com.radaeli.ruilib.ui.Tooltip;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPlacement;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Chooses what to add, by typing or with the mouse. The keyboard is always in the search: arrows and Tab move
 * through the list, Enter chooses. A {@link NodeCanvas} opens it by itself.
 */
public final class NodePicker extends UiOverlay {
    private static final int WIDTH = 190;
    private static final int HEIGHT = 200;
    private static final int SEARCH = 18;
    private static final int EDGE = 3;

    private final double x;
    private final double y;
    private final List<NodeChoice> choices;
    private final SearchField search = new SearchField(Component.translatable("r_ui_lib.graph.search"));
    private final NodeList list;

    public NodePicker(double x, double y, List<NodeChoice> choices, Consumer<NodeChoice> chosen) {
        this.x = x;
        this.y = y;
        this.choices = List.copyOf(choices);
        Objects.requireNonNull(chosen, "chosen");
        list = new NodeList(choice -> {
            // Closed first, so what follows may open something else.
            close();
            chosen.accept(choice);
        });
        list.setChoices(choices, List.of());
        search.setMaxLength(64);
        search.setResponder(list::setQuery);
    }

    /** Ids of what was used last, the latest first. They get a heading of their own. */
    public NodePicker setRecent(List<String> ids) {
        list.setChoices(choices, ids);
        return this;
    }

    public List<NodeChoice> choices() { return choices; }

    /** The one Enter would choose, or null. */
    public NodeChoice highlighted() { return list.highlighted(); }

    /** Where a choice is on the screen, scrolled into sight, or null while it is not listed. */
    public Bounds choiceArea(String id) { return list.reveal(id); }

    @Override
    protected Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        return UiPlacement.atPoint(x, y, measure(font, theme, screenWidth, screenHeight), screenWidth, screenHeight);
    }

    /** The height stays while typing, so the search does not move away from the eyes. */
    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(WIDTH, Math.min(HEIGHT, EDGE * 3 + SEARCH + list.contentHeight())).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds at = bounds();
        search.layout(font, theme, new Bounds(at.x() + EDGE, at.y() + EDGE, at.width() - EDGE * 2, SEARCH));
        list.layout(font, theme, new Bounds(at.x() + EDGE, at.y() + EDGE * 2 + SEARCH, at.width() - EDGE * 2, Math.max(0, at.height() - EDGE * 3 - SEARCH)));
    }

    @Override
    public void render(UiContext context) {
        UiPaint.rect(context, bounds(), context.theme().palette().panel() | 0xFF000000);
        UiPaint.outline(context, bounds(), context.theme().palette().border() | 0xFF000000);
        search.render(context);
        list.render(context);
    }

    // One control as a whole, so that a click in the list leaves the keyboard in the search.

    @Override public boolean isFocusable() { return true; }

    @Override public boolean capturesTyping() { return true; }

    @Override public boolean capturesTab() { return true; }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        search.setFocused(focused);
    }

    @Override public Tooltip tooltipAt(double mouseX, double mouseY) { return list.tooltipAt(mouseX, mouseY); }

    /** The right button closes it and opens the next one there. */
    @Override protected boolean passesOutsideClick(int button) { return button == GLFW.GLFW_MOUSE_BUTTON_RIGHT; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return search.bounds().contains(mouseX, mouseY) ? search.mouseClicked(mouseX, mouseY, button) : list.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return search.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return list.mouseReleased(mouseX, mouseY, button) || search.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return list.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> list.move(1);
            case GLFW.GLFW_KEY_UP -> list.move(-1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> list.choose();
            default -> { return search.keyPressed(keyCode, scanCode, modifiers); }
        }
        return true;
    }

    @Override public boolean charTyped(char codePoint, int modifiers) { return search.charTyped(codePoint, modifiers); }

    @Override
    public void visitComponents(Consumer<UiComponent> visitor) {
        super.visitComponents(visitor);
        search.visitComponents(visitor);
        list.visitComponents(visitor);
    }
}
