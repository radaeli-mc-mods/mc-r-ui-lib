package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import com.radaeli.ruilib.platform.UiPlatformScreen;
import net.minecraft.network.chat.Component;

/** Thin bridge from a component tree to Minecraft's client Screen lifecycle. */
public class UiScreen extends UiPlatformScreen implements UiView {
    private final UiTheme themeOverride;
    private final UiHost host;

    public UiScreen(Component title, UiComponent root) {
        this(title, root, null);
    }

    public UiScreen(Component title, UiComponent root, UiTheme theme) {
        super(title);
        this.themeOverride = theme;
        this.host = new UiHost(root, new UiHost.Owner() {
            @Override public UiTheme theme() { return UiScreen.this.theme(); }
            @Override public Font font() { return font; }
            @Override public int width() { return width; }
            @Override public int height() { return height; }
            @Override public void layoutRoot(UiTheme active) { UiScreen.this.layoutRoot(active); }
            @Override public boolean toastClicked(double x, double y, int button) { return handleToastClick(x, y, button); }
            @Override public QuickFillTarget quickFillTarget() { return UiScreen.this.quickFillTarget(); }
        });
    }

    @Override
    protected void init() {
        host.init();
    }

    @Override
    public void tick() {
        super.tick();
        toastHost().tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ensureThemeLayout();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        UiContext context = new UiContext(graphics, font, theme(), mouseX, mouseY, width, height);
        UiPaint.rect(context, new Bounds(0, 0, width, height), context.theme().palette().screen());
        host.renderRoot(context);
        renderToastOverlay(graphics, mouseX, mouseY);
        renderables.forEach(renderable -> renderable.render(graphics, mouseX, mouseY, partialTick));
        renderClosingModal(context);
        if (!host.renderAbove(context)) host.renderActiveTooltip(context);
    }

    protected final void renderToolkitTooltip(UiContext context, UiComponent active, UiComponent focus) {
        host.renderTooltip(context, active, focus);
    }

    /** Records that the player is navigating with the keyboard, which shows focus tooltips. */
    protected final void markKeyboardInput() { host.markKeyboardInput(); }

    /** Records pointer input, which hides focus tooltips until the next key press. */
    protected final void markPointerInput() { host.markPointerInput(); }

    protected void renderToastOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        host.renderToasts(graphics, mouseX, mouseY);
    }

    protected void layoutRoot(UiTheme theme) {
        root().layout(font, theme, new Bounds(0, 0, width, height));
    }

    protected void renderClosingModal(UiContext context) {
        host.renderClosingModal(context);
    }

    protected boolean handleToastClick(double mouseX, double mouseY, int button) {
        return host.toastClicked(mouseX, mouseY, button);
    }

    /**
     * Where a shift-click on an inventory picker item goes. Null, the default, picks the single
     * {@link QuickFillTarget} on screen; a screen with several of them names the selected one.
     */
    protected QuickFillTarget quickFillTarget() {
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return switch (host.mouseClicked(mouseX, mouseY, button)) {
            case TAKEN -> true;
            case DECLINED -> false;
            case NOBODY -> super.mouseClicked(mouseX, mouseY, button);
        };
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return host.mouseReleased(mouseX, mouseY, button) == UiHost.Reply.TAKEN
                || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return host.mouseDragged(mouseX, mouseY, button, dragX, dragY) == UiHost.Reply.TAKEN
                || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY) == UiHost.Reply.TAKEN
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return host.keyPressed(keyCode, scanCode, modifiers) == UiHost.Reply.TAKEN
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return host.charTyped(codePoint, modifiers) == UiHost.Reply.TAKEN || super.charTyped(codePoint, modifiers);
    }

    /** Current toolkit focus, for hosts that rebuild their component tree after an action. */
    protected final UiComponent focusedComponent() { return host.focusedComponent(); }

    /** Moves focus to a replacement component after relayout; null clears it. */
    protected final void focusComponent(UiComponent component) { host.focusComponent(component); }

    /** Only a focused, still-visible select can own an overlay or intercept input. */
    protected final Select<?> openSelect() { return host.openSelect(); }

    @Override
    public void showModal(Modal modal) {
        host.showModal(modal);
    }

    @Override
    public void closeModal() {
        host.closeModal();
    }

    @Override
    public void removed() {
        host.removed();
        super.removed();
    }

    @Override
    public final boolean isCarryingItem() {
        return host.isCarryingItem();
    }

    @Override
    public final Object draggedPayload() {
        return host.draggedPayload();
    }

    /** Renders the current picker stack above components and tooltips. */
    protected final void renderCarriedItem(GuiGraphics graphics, int mouseX, int mouseY) {
        host.renderCarriedItem(graphics, mouseX, mouseY);
    }

    @Override
    public Modal modal() {
        return host.modal();
    }

    @Override
    public UiComponent root() {
        return host.root();
    }

    /** Panel area reserved by JEI. Override when the root fills the viewport around a panel. */
    public Bounds jeiGuiBounds() {
        return root().bounds();
    }

    @Override
    public UiTheme theme() {
        return themeOverride == null ? UiThemes.globalTheme() : themeOverride;
    }

    @Override
    public ToastHost toastHost() {
        return host.toastHost();
    }

    protected final void ensureThemeLayout() {
        host.ensureThemeLayout();
    }
}
