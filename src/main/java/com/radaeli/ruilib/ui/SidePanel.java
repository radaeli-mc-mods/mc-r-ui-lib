package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/**
 * A titled column at the side of a screen, inside {@link SidePanels}. The player folds it to a strip with its
 * button and changes its width by dragging its inner edge. To remember both, keep them in {@link #setOnChange}
 * and set them again when the screen opens.
 */
public final class SidePanel extends UiContainer {
    public static final int MIN_WIDTH = 80;
    public static final int MAX_WIDTH = 260;
    private static final int FOLDED = 16;
    private static final int HEADER = 16;
    /** How far from the edge it can be taken. */
    private static final int REACH = 3;

    private final Component title;
    private final UiComponent content;
    private final IconButton button;
    private boolean right;
    private int width = 130;
    /** The most there is room for on this screen, which does not change the chosen width. */
    private int most = MAX_WIDTH;
    private boolean folded;
    private boolean resizing;
    private boolean resized;
    private Runnable onChange = () -> { };

    public SidePanel(Component title, UiComponent content) {
        this.title = Objects.requireNonNull(title, "title");
        this.content = Objects.requireNonNull(content, "content");
        button = new IconButton(Component.translatable("r_ui_lib.panel.fold"), UiIcons.LEFT, () -> {
            setFolded(!folded);
            onChange.run();
        });
        add(content);
        add(button);
        updateButton();
    }

    public UiComponent content() { return content; }

    /** Width while it is open, also when folded. */
    public int panelWidth() { return width; }

    public SidePanel setPanelWidth(int width) {
        this.width = Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width));
        return this;
    }

    public boolean isFolded() { return folded; }

    public SidePanel setFolded(boolean folded) {
        this.folded = folded;
        content.setEnabled(!folded);
        updateButton();
        return this;
    }

    /** Runs when the player folds the panel or lets go of its edge. */
    public SidePanel setOnChange(Runnable onChange) {
        this.onChange = Objects.requireNonNull(onChange, "onChange");
        return this;
    }

    /** Where to press to fold or open it. */
    public Bounds buttonArea() { return button.bounds(); }

    void setRight(boolean right) {
        this.right = right;
        updateButton();
    }

    int shownWidth(int most) {
        this.most = Math.max(MIN_WIDTH, most);
        return folded ? FOLDED : Math.min(width, this.most);
    }

    private void updateButton() {
        button.setIcon(right == folded ? UiIcons.LEFT : UiIcons.RIGHT);
        button.setAccessibleName(folded ? Component.translatable("r_ui_lib.panel.open", title) : Component.translatable("r_ui_lib.panel.fold"));
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(shownWidth(most), maxHeight).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds at = bounds();
        int buttonX = folded || right ? at.x() + 2 : at.right() - 15;
        button.layout(font, theme, new Bounds(buttonX, at.y() + 2, 12, 12));
        content.layout(font, theme, folded ? new Bounds(at.x(), at.y(), 0, 0)
                : new Bounds(at.x() + 4, at.y() + HEADER, Math.max(0, at.width() - 8), Math.max(0, at.height() - HEADER - 3)));
    }

    @Override
    public void render(UiContext context) {
        UiPalette palette = context.theme().palette();
        Bounds at = bounds();
        UiPaint.rect(context, at, palette.panel() | 0xFF000000);
        boolean edge = resizing || onEdge(context.mouseX(), context.mouseY());
        UiPaint.rect(context, new Bounds(right ? at.x() : at.right() - 1, at.y(), 1, at.height()), edge ? palette.focus() : palette.divider() | 0xFF000000);
        button.render(context);
        if (folded) return;
        UiPaint.text(context, UiText.ellipsize(context.font(), title, Math.max(1, at.width() - 26)), at.x() + (right ? 18 : 5), at.y() + 4, palette.mutedText(), UiTextStyle.BODY);
        try (UiClip ignored = UiClip.push(context, content.bounds())) {
            content.render(context);
        }
    }

    private boolean onEdge(double x, double y) {
        if (folded || !bounds().contains(x, y)) return false;
        return right ? x < bounds().x() + REACH : x >= bounds().right() - REACH;
    }

    /** The whole panel takes clicks, so that nothing behind it does. */
    @Override
    public UiComponent hitTest(double mouseX, double mouseY) {
        if (!isEnabled() || !bounds().contains(mouseX, mouseY)) return null;
        UiComponent hit = onEdge(mouseX, mouseY) ? null : super.hitTest(mouseX, mouseY);
        return hit == null ? this : hit;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        resizing = button == 0 && onEdge(mouseX, mouseY);
        resized = false;
        return resizing;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!resizing || button != 0) return false;
        int wanted = (int) Math.round(right ? bounds().right() - mouseX : mouseX - bounds().x() + 1);
        setPanelWidth(Math.min(wanted, most));
        resized = true;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!resizing || button != 0) return false;
        resizing = false;
        if (resized) onChange.run();
        return true;
    }

    @Override
    public void visitFocusable(java.util.function.Consumer<UiComponent> visitor) {
        if (!folded) content.visitFocusable(visitor);
        button.visitFocusable(visitor);
    }
}
