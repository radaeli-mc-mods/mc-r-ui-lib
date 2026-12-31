package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The text field that takes the place of a number of a node, a title or a note. Enter or a click outside keeps it, Escape does not. */
final class FieldEditor extends UiOverlay {
    private static final int HEIGHT = 15;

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
    private boolean dropped;

    FieldEditor(String text, int maxLength, Bounds over, Predicate<String> accepts, Consumer<String> chosen) {
        this.accepts = accepts;
        this.over = over;
        input.setMaxLength(maxLength);
        input.setValue(text);
        input.setResponder(value -> input.setInvalid(!accepts.test(value)));
        setOnClose(() -> {
            if (!dropped && accepts.test(input.value()) && !input.value().equals(text)) chosen.accept(input.value());
        });
    }

    static FieldEditor number(GraphField field, Bounds over, Consumer<Double> chosen) {
        String text = field.number() == null ? "" : BigDecimal.valueOf(field.number()).stripTrailingZeros().toPlainString();
        return new FieldEditor(text, 16, over, typed -> typed.isBlank() ? field.clearable() : field.parse(typed) != null, typed -> {
            Double value = typed.isBlank() ? null : field.parse(typed);
            if (!Objects.equals(value, field.number())) chosen.accept(value);
        });
    }

    @Override protected void escaped() { dropped = true; }

    /** The click that ends the editing also does what it was aimed at. */
    @Override protected boolean passesOutsideClick(int button) { return true; }

    @Override
    protected Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        int width = Math.min(screenWidth, Math.max(48, over.width() + 4));
        int height = Math.max(HEIGHT, over.height());
        return new Bounds(Math.max(0, Math.min(over.centerX() - width / 2, screenWidth - width)),
                Math.max(0, Math.min(over.centerY() - height / 2, screenHeight - height)), width, height);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        boolean first = input.bounds().width() == 0;
        input.layout(font, theme, bounds());
        if (first) input.selectAll();
    }

    @Override protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) { return new UiSize(48, HEIGHT); }

    @Override public void render(UiContext context) { input.render(context); }

    @Override public UiComponent hitTest(double x, double y) { return input.hitTest(x, y); }

    @Override public UiComponent inspectionHitTest(double x, double y) { return input.inspectionHitTest(x, y); }

    @Override public void visitFocusable(Consumer<UiComponent> visitor) { input.visitFocusable(visitor); }

    @Override
    public void visitComponents(Consumer<UiComponent> visitor) {
        super.visitComponents(visitor);
        input.visitComponents(visitor);
    }
}
