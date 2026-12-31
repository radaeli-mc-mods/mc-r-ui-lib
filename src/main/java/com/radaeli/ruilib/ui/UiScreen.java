package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import com.radaeli.ruilib.platform.UiPlatformScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Thin bridge from a component tree to Minecraft's client Screen lifecycle.
 *
 * <p>The tree is laid out in the game's GUI units unless {@link #uiPixelScale} gives the screen a scale of
 * its own. Then the tree, its dialogs, overlays, toasts and tooltips use units of that many pixels, and
 * {@link #uiWidth()} by {@link #uiHeight()} is the space to lay out. The methods inherited from Minecraft,
 * {@link #width}, {@link #height} and vanilla widgets keep GUI units.
 */
public class UiScreen extends UiPlatformScreen implements UiView {
    private final UiTheme themeOverride;
    private final UiHost host;
    private final ShortcutMap shortcuts = new ShortcutMap();
    private UiTransform uiTransform = UiTransform.IDENTITY;
    private int ownScale;
    private int ownWidth;
    private int ownHeight;

    public UiScreen(Component title, UiComponent root) {
        this(title, root, null);
    }

    public UiScreen(Component title, UiComponent root, UiTheme theme) {
        super(title);
        this.themeOverride = theme;
        this.host = new UiHost(root, new UiHost.Owner() {
            @Override public UiTheme theme() { return UiScreen.this.theme(); }
            @Override public Font font() { return font; }
            @Override public int width() { return uiWidth(); }
            @Override public int height() { return uiHeight(); }
            @Override public void layoutRoot(UiTheme active) { UiScreen.this.layoutRoot(active); }
            @Override public boolean toastClicked(double x, double y, int button) { return handleToastClick(x, y, button); }
            @Override public QuickFillTarget quickFillTarget() { return UiScreen.this.quickFillTarget(); }
        });
    }

    @Override
    protected void init() {
        updateScale();
        host.init();
    }

    /**
     * Physical pixels per unit of this screen, asked when it opens and when the window changes size. The
     * default, 0, follows the GUI scale of the game.
     */
    protected int uiPixelScale(int windowWidth, int windowHeight) {
        return 0;
    }

    /**
     * The GUI scale of the game, lowered while less than this many units fit in the window. For
     * {@link #uiPixelScale}, in a screen that needs room but should still grow with the player's setting.
     */
    protected static int guiScaleWithRoom(int windowWidth, int windowHeight, int minWidth, int minHeight) {
        return withRoom((int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()), windowWidth, windowHeight, minWidth, minHeight);
    }

    static int withRoom(int guiScale, int windowWidth, int windowHeight, int minWidth, int minHeight) {
        if (minWidth <= 0 || minHeight <= 0) throw new IllegalArgumentException("The room must be positive");
        return Math.max(1, Math.min(guiScale, Math.min(windowWidth / minWidth, windowHeight / minHeight)));
    }

    private void updateScale() {
        Window window = Minecraft.getInstance().getWindow();
        int wanted = uiPixelScale(window.getWidth(), window.getHeight());
        if (wanted < 0) throw new IllegalStateException("The scale of a screen cannot be negative");
        ownScale = wanted;
        if (wanted > 0) {
            // From the window, since the GUI size is already rounded up to whole units of another scale.
            ownWidth = (window.getWidth() + wanted - 1) / wanted;
            ownHeight = (window.getHeight() + wanted - 1) / wanted;
        }
        uiTransform = wanted == 0 ? UiTransform.IDENTITY : UiTransform.scaled(wanted / window.getGuiScale());
    }

    /** From the units of the component tree to the GUI units of the game. */
    public UiTransform uiTransform() { return uiTransform; }

    /** Width available to the component tree, in its units. */
    public int uiWidth() {
        return ownScale == 0 ? width : ownWidth;
    }

    /** Height available to the component tree, in its units. */
    public int uiHeight() {
        return ownScale == 0 ? height : ownHeight;
    }

    @Override
    public Bounds toGui(Bounds bounds) {
        return uiTransform.isIdentity() ? bounds : uiTransform.toOuter(bounds);
    }

    /** The pointer in the units of the tree. Frames only get whole GUI units, too coarse for a finer scale. */
    private double pointer(int mouse, boolean horizontal) {
        if (uiTransform.isIdentity()) return mouse;
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        double fine = horizontal
                ? minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth())
                : minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
        return ((int) fine == mouse ? fine : mouse) / uiTransform.scale();
    }

    private void inUiScale(GuiGraphics graphics, Runnable drawing) {
        if (uiTransform.isIdentity()) {
            drawing.run();
            return;
        }
        graphics.pose().pushPose();
        try {
            uiTransform.applyTo(graphics.pose());
            drawing.run();
        } finally {
            graphics.pose().popPose();
        }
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
        UiContext context = new UiContext(graphics, font, theme(), pointer(mouseX, true), pointer(mouseY, false),
                uiWidth(), uiHeight());
        inUiScale(graphics, () -> {
            UiPaint.rect(context, new Bounds(0, 0, uiWidth(), uiHeight()), context.theme().palette().screen());
            host.renderRoot(context);
            renderToastOverlay(graphics, (int) context.mouseX(), (int) context.mouseY());
        });
        renderables.forEach(renderable -> renderable.render(graphics, mouseX, mouseY, partialTick));
        inUiScale(graphics, () -> {
            renderClosingModal(context);
            if (!host.renderAbove(context)) host.renderActiveTooltip(context);
        });
    }

    /** Draws the open overlays with their popups and tooltips, for a screen that replaces {@link #render}. */
    protected void renderOverlays(UiContext context) {
        if (!overlays().isEmpty() && !host.renderAbove(context)) host.renderActiveTooltip(context);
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
        root().layout(font, theme, new Bounds(0, 0, uiWidth(), uiHeight()));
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
        return switch (host.mouseClicked(uiTransform.toInnerX(mouseX), uiTransform.toInnerY(mouseY), button)) {
            case TAKEN -> true;
            case DECLINED -> false;
            case NOBODY -> super.mouseClicked(mouseX, mouseY, button);
        };
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return host.mouseReleased(uiTransform.toInnerX(mouseX), uiTransform.toInnerY(mouseY), button) == UiHost.Reply.TAKEN
                || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return host.mouseDragged(uiTransform.toInnerX(mouseX), uiTransform.toInnerY(mouseY), button,
                dragX / uiTransform.scale(), dragY / uiTransform.scale()) == UiHost.Reply.TAKEN
                || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(uiTransform.toInnerX(mouseX), uiTransform.toInnerY(mouseY), scrollX, scrollY) == UiHost.Reply.TAKEN
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return host.keyPressed(keyCode, scanCode, modifiers) == UiHost.Reply.TAKEN
                || shortcuts.keyPressed(keyCode, modifiers, host.capturesTyping())
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (host.charTyped(codePoint, modifiers) == UiHost.Reply.TAKEN) return true;
        if (!host.isRootCovered() && shortcuts.charTyped(codePoint, host.capturesTyping())) return true;
        return super.charTyped(codePoint, modifiers);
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
    public void showOverlay(UiOverlay overlay) { host.showOverlay(overlay); }

    @Override
    public void closeOverlays() { host.closeOverlays(); }

    @Override
    public List<UiOverlay> overlays() { return host.overlays(); }

    /** Keyboard shortcuts of this screen; empty until it binds some. */
    public ShortcutMap shortcuts() { return shortcuts; }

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

    /** Panel area reserved by JEI, in the units of the tree. Override when the root fills the viewport around a panel. */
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
