package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTransform;
import net.minecraft.client.gui.Font;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The text field that takes the place of a number of a node, a title or a note. Enter or a click outside keeps it, Escape does not. */
final class FieldEditor extends UiOverlay {
    private static final int HEIGHT = 13;
    private static final int MIN_WIDTH = 36;

    private final Predicate<String> accepts;
    private final Bounds over;
    private final TextField input = new TextField() {
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode != GLFW.GLFW_KEY_ENTER && keyCode != GLFW.GLFW_KEY_KP_ENTER) return super.keyPressed(keyCode, scanCode, modifiers);
            if (accepts.test(input.value())) FieldEditor.this.close();
            else setInvalid(true);
            return true;
        }
    };
    private final double zoom;
    private double scale = 1;
    private UiTransform placed = UiTransform.IDENTITY;
    private boolean dropped;

    /** At a zoom above 1 it is as large as the node; below, it stays readable. */
    FieldEditor(String text, int maxLength, Bounds over, double zoom, Predicate<String> accepts, Consumer<String> chosen) {
        this.accepts = accepts;
        this.over = over;
        this.zoom = zoom;
        input.setMaxLength(maxLength);
        input.setValue(text);
        input.setResponder(value -> input.setInvalid(!accepts.test(value)));
        setOnClose(() -> {
            if (!dropped && accepts.test(input.value()) && !input.value().equals(text)) chosen.accept(input.value());
        });
    }

    static FieldEditor number(GraphField field, Bounds over, double zoom, Consumer<Double> chosen) {
        String text = field.number() == null ? "" : BigDecimal.valueOf(field.number()).stripTrailingZeros().toPlainString();
        return new FieldEditor(text, 16, over, zoom, typed -> typed.isBlank() ? field.clearable() : field.parse(typed) != null, typed -> {
            Double value = typed.isBlank() ? null : field.parse(typed);
            if (!Objects.equals(value, field.number())) chosen.accept(value);
        });
    }

    @Override protected void escaped() { dropped = true; }

    /** The click that ends the editing also does what it was aimed at. */
    @Override protected boolean passesOutsideClick(int button) { return true; }

    @Override
    protected Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        // A theme may scale its text and a node does not: made up for, so what is typed looks like what it replaces.
        scale = Math.max(1, zoom / theme.tokens().typography().bodyScale());
        int width = Math.min(screenWidth, Math.max((int) Math.ceil(MIN_WIDTH * scale), over.width() + 4));
        int height = Math.min(screenHeight, Math.max((int) Math.ceil(HEIGHT * scale), over.height()));
        return new Bounds(Math.max(0, Math.min(over.centerX() - width / 2, screenWidth - width)),
                Math.max(0, Math.min(over.centerY() - height / 2, screenHeight - height)), width, height);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        boolean first = input.bounds().width() == 0;
        placed = new UiTransform(bounds().x(), bounds().y(), scale);
        int height = (int) Math.ceil(bounds().height() / scale);
        // Over a note it takes one line, and the rest only hides the old text.
        input.layout(font, theme, new Bounds(0, 0, (int) Math.ceil(bounds().width() / scale), height > HEIGHT * 2 ? HEIGHT : height));
        if (first) input.selectAll();
    }

    @Override protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) { return new UiSize(MIN_WIDTH, HEIGHT); }

    @Override
    public void render(UiContext context) {
        // A field may be translucent, and what it replaces is still drawn under it.
        UiPaint.rect(context, bounds(), context.theme().palette().panel() | 0xFF000000);
        UiPaint.outline(context, bounds(), context.theme().palette().border() | 0xFF000000);
        var pose = context.graphics().pose();
        pose.pushPose();
        placed.applyTo(pose);
        input.render(context.withPointer(placed.toInnerX(context.mouseX()), placed.toInnerY(context.mouseY())));
        pose.popPose();
    }

    // One control as a whole: the field inside has coordinates of its own.

    @Override public boolean isFocusable() { return true; }

    @Override public boolean capturesTyping() { return true; }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        input.setFocused(focused);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return input.mouseClicked(placed.toInnerX(mouseX), placed.toInnerY(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return input.mouseDragged(placed.toInnerX(mouseX), placed.toInnerY(mouseY), button, dragX / scale, dragY / scale);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return input.mouseReleased(placed.toInnerX(mouseX), placed.toInnerY(mouseY), button);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return input.keyPressed(keyCode, scanCode, modifiers); }

    @Override public boolean charTyped(char codePoint, int modifiers) { return input.charTyped(codePoint, modifiers); }
}
