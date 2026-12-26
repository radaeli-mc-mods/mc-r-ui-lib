package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/** Mouse and keyboard activatable button primitive. */
public final class Button extends UiComponent {
    private Component label;
    private final Runnable action;
    private boolean pressed;
    private ButtonVariant variant = ButtonVariant.DEFAULT;
    private UiIcon icon;

    public Button(Component label, Runnable action) {
        this.label = Objects.requireNonNull(label, "label");
        this.action = Objects.requireNonNull(action, "action");
    }

    /** Sets the semantic emphasis variant used to style this button. */
    public Button setVariant(ButtonVariant variant) {
        this.variant = Objects.requireNonNull(variant, "variant");
        return this;
    }

    public ButtonVariant variant() {
        return variant;
    }

    /** Sets an optional leading icon rendered 4px left of the label; pass {@code null} to clear it. */
    public Button setIcon(UiIcon icon) {
        this.icon = icon;
        return this;
    }

    public UiIcon icon() {
        return icon;
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        Insets padding = theme.tokens().buttonPadding();
        int iconWidth = icon == null ? 0 : icon.width(font, theme) + 4;
        int iconHeight = icon == null ? 0 : icon.height(font, theme);
        int width = Math.max(theme.tokens().buttonMinimumWidth(),
                iconWidth + UiText.width(font, label, theme) + padding.left() + padding.right());
        int height = Math.max(theme.tokens().buttonMinimumHeight(),
                Math.max(UiText.height(font, theme), iconHeight) + padding.top() + padding.bottom());
        return new UiSize(width, height).constrain(maxWidth, maxHeight);
    }

    @Override
    public boolean contentFits(Font font, UiTheme theme) {
        int iconWidth = icon == null ? 0 : icon.width(font, theme) + 4;
        return iconWidth + UiText.width(font, label, theme) <= bounds().width() - 4;
    }

    @Override
    public void render(UiContext context) {
        boolean hovered = isEnabled() && bounds().contains(context.mouseX(), context.mouseY());
        UiPaint.button(context, bounds(), animate(context, "hover", hovered ? 1 : 0),
                animate(context, "press", pressed ? 1 : 0), isEnabled(),
                animate(context, "focus", isFocused() ? 1 : 0), variant);
        int textColor = context.theme().skin().buttonText(context.theme(), isEnabled(), false, variant);
        int offset = context.theme().skin().pixelated() && pressed && isEnabled() ? 1 : 0;
        if (icon == null) {
            UiPaint.controlLabel(context, label, bounds(), offset, textColor);
            return;
        }
        int iconWidth = icon.width(context.font(), context.theme());
        int iconHeight = icon.height(context.font(), context.theme());
        int labelHeight = UiText.height(context);
        if (!context.theme().skin().pixelated()) {
            int labelWidth = UiText.width(context.font(), label, context.theme());
            int startX = bounds().centerX() - (iconWidth + 4 + labelWidth) / 2 + offset;
            icon.render(context, startX, bounds().centerY() - iconHeight / 2 + offset, textColor);
            UiPaint.text(context, label, startX + iconWidth + 4,
                    bounds().centerY() - labelHeight / 2 + offset, textColor);
            return;
        }
        if (bounds().width() < 5 || bounds().height() < 5) return;
        var shown = UiText.ellipsize(context.font(), label, Math.max(0, bounds().width() - 8 - iconWidth - 4));
        int shownWidth = context.font().width(shown);
        int startX = bounds().centerX() - (iconWidth + 4 + shownWidth) / 2 + offset;
        context.graphics().enableScissor(bounds().x() + 2, bounds().y() + 2, bounds().right() - 2, bounds().bottom() - 2);
        try {
            icon.render(context, startX, bounds().centerY() - iconHeight / 2 + offset, textColor);
            UiPaint.text(context, shown, startX + iconWidth + 4,
                    bounds().centerY() - labelHeight / 2 + offset, textColor, UiTextStyle.BODY);
        } finally {
            context.graphics().disableScissor();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isEnabled() || button != 0 || !bounds().contains(mouseX, mouseY)) {
            return false;
        }
        pressed = true;
        setFocused(true);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!pressed || button != 0) {
            return false;
        }
        pressed = false;
        if (isEnabled() && bounds().contains(mouseX, mouseY)) {
            activate();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isEnabled() || !isFocused() || (keyCode != 257 && keyCode != 335 && keyCode != 32)) {
            return false;
        }
        activate();
        return true;
    }

    public void activate() {
        if (isEnabled()) {
            action.run();
        }
    }

    /** Replaces the displayed label while preserving the button's action and interaction state. */
    public Button setLabel(Component label) {
        this.label = Objects.requireNonNull(label, "label");
        return this;
    }

    /** Current accessible/display label, also useful to inspect composed screens. */
    public Component label() { return label; }

    @Override
    public boolean isFocusable() {
        return true;
    }
}
