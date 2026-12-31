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
import java.util.function.Consumer;

/** The text field that takes the place of a number of a node. Enter or a click outside keeps it, Escape does not. */
final class FieldEditor extends UiOverlay {
    private static final int HEIGHT = 15;

    private final GraphField field;
    private final Bounds over;
    private final TextField input = new TextField() {
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode != GLFW.GLFW_KEY_ENTER && keyCode != GLFW.GLFW_KEY_KP_ENTER) return super.keyPressed(keyCode, scanCode, modifiers);
            if (accepted()) FieldEditor.this.close();
            else setInvalid(true);
            return true;
        }
    };
    private boolean dropped;

    FieldEditor(GraphField field, Bounds over, Consumer<Double> chosen) {
        this.field = field;
        this.over = over;
        input.setMaxLength(16);
        input.setValue(field.number() == null ? "" : BigDecimal.valueOf(field.number()).stripTrailingZeros().toPlainString());
        input.setResponder(value -> input.setInvalid(!accepted()));
        setOnClose(() -> {
            if (dropped || !accepted()) return;
            Double value = input.value().isBlank() ? null : field.parse(input.value());
            if (!java.util.Objects.equals(value, field.number())) chosen.accept(value);
        });
    }

    private boolean accepted() {
        return input.value().isBlank() ? field.clearable() : field.parse(input.value()) != null;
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
