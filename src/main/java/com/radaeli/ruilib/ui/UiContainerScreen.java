package com.radaeli.ruilib.ui;

import com.radaeli.ruilib.platform.UiPlatformContainerScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * A component tree around a vanilla menu. The slots are real: clicking takes the item out, shift-click
 * moves it, the drop and hotbar keys work and recipe viewers see them. The menu keeps the slot
 * positions, relative to the panel; the screen paints a themed well under every active slot, so the
 * tree only has to leave that room free.
 *
 * <p>By default the root fills the vanilla panel ({@code imageWidth} by {@code imageHeight}, centred).
 * A screen with plates beside the panel overrides {@link #layoutRoot} and reports them in
 * {@link #sideBounds()}.
 */
public abstract class UiContainerScreen<M extends AbstractContainerMenu> extends UiPlatformContainerScreen<M>
        implements UiView {
    /** Side of a slot with its frame; vanilla slot positions are those of the item inside it. */
    public static final int SLOT_SIZE = 18;
    /** Lifts dialogs, popups and toasts above the items in the slots, which vanilla draws in front of the panel. */
    private static final float OVERLAY_Z_INDEX = 300.0F;
    private static final int NOWHERE = -10_000;

    private final UiTheme themeOverride;
    private final UiHost host;
    private final ShortcutMap shortcuts = new ShortcutMap();
    private int pointerX;
    private int pointerY;
    /** Mouse buttons whose press the toolkit took; vanilla must not see their release. */
    private int toolkitButtons;

    protected UiContainerScreen(M menu, Inventory inventory, Component title, UiComponent root, UiTheme theme,
                                int panelWidth, int panelHeight) {
        super(menu, inventory, title);
        this.imageWidth = panelWidth;
        this.imageHeight = panelHeight;
        this.themeOverride = theme;
        this.host = new UiHost(root, new UiHost.Owner() {
            @Override public UiTheme theme() { return UiContainerScreen.this.theme(); }
            @Override public Font font() { return font; }
            @Override public int width() { return width; }
            @Override public int height() { return height; }
            @Override public void layoutRoot(UiTheme active) { UiContainerScreen.this.layoutRoot(active); }
            @Override public boolean toastClicked(double x, double y, int button) { return UiContainerScreen.this.host.toastClicked(x, y, button); }
            @Override public QuickFillTarget quickFillTarget() { return UiContainerScreen.this.quickFillTarget(); }
        });
    }

    /** The vanilla panel, in screen coordinates. */
    public final Bounds panelBounds() {
        return new Bounds(leftPos, topPos, imageWidth, imageHeight);
    }

    /** Areas the screen uses outside the panel, which recipe viewers keep clear and clicks never drop items on. */
    public List<Bounds> sideBounds() {
        return List.of();
    }

    /** Where a slot and its frame are, in screen coordinates. */
    public final Bounds slotBounds(Slot slot) {
        return new Bounds(leftPos + slot.x - 1, topPos + slot.y - 1, SLOT_SIZE, SLOT_SIZE);
    }

    protected void layoutRoot(UiTheme theme) {
        root().layout(font, theme, panelBounds());
    }

    /** Paints what sits under a slot's item; the default is the theme's inventory slot. */
    protected void renderSlotFrame(UiContext context, Slot slot, Bounds bounds) {
        InventoryGrid.paintSlot(context, bounds, 0, 0);
    }

    /** Where a shift-click on an inventory picker item goes; see {@link UiScreen#quickFillTarget()}. */
    protected QuickFillTarget quickFillTarget() {
        return null;
    }

    @Override
    protected void init() {
        super.init();
        host.init();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        toastHost().tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        host.ensureThemeLayout();
        pointerX = mouseX;
        pointerY = mouseY;
        // Under a dialog, a popup or a toast the slots must neither light up nor answer to the keyboard.
        boolean covered = host.coversRoot(mouseX, mouseY);
        renderContainer(graphics, covered ? NOWHERE : mouseX, covered ? NOWHERE : mouseY, partialTick);
        UiContext context = context(graphics);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, OVERLAY_Z_INDEX);
        boolean tooltipTaken;
        try {
            host.renderToasts(graphics, mouseX, mouseY);
            host.renderClosingModal(context);
            tooltipTaken = host.renderAbove(context);
            if (!tooltipTaken && (hoveredSlot == null || modal() != null)) {
                if (menu.getCarried().isEmpty()) host.renderActiveTooltip(context);
                tooltipTaken = true;
            }
        } finally {
            graphics.pose().popPose();
        }
        if (!tooltipTaken) renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiContext context = context(graphics);
        UiPaint.rect(context, new Bounds(0, 0, width, height), context.theme().palette().screen());
        host.renderRoot(context);
        for (Slot slot : menu.slots) if (slot.isActive()) renderSlotFrame(context, slot, slotBounds(slot));
    }

    /** Titles belong to the component tree, so vanilla draws none. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    private UiContext context(GuiGraphics graphics) {
        return new UiContext(graphics, font, theme(), pointerX, pointerY, width, height);
    }

    private boolean isOnSlot(double mouseX, double mouseY) {
        for (Slot slot : menu.slots) if (slot.isActive() && slotBounds(slot).contains(mouseX, mouseY)) return true;
        return false;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button)
                && sideBounds().stream().noneMatch(side -> side.contains(mouseX, mouseY));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int bit = 1 << button;
        toolkitButtons &= ~bit;
        if (!host.coversRoot(mouseX, mouseY) && isOnSlot(mouseX, mouseY)) {
            host.markPointerInput();
            host.clearFocus();
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (host.mouseClicked(mouseX, mouseY, button) == UiHost.Reply.TAKEN) {
            toolkitButtons |= bit;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        int bit = 1 << button;
        if ((toolkitButtons & bit) == 0) return super.mouseReleased(mouseX, mouseY, button);
        toolkitButtons &= ~bit;
        host.mouseReleased(mouseX, mouseY, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if ((toolkitButtons & 1 << button) == 0) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        host.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY) == UiHost.Reply.TAKEN
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (host.keyPressed(keyCode, scanCode, modifiers) == UiHost.Reply.TAKEN) return true;
        if (shortcuts.keyPressed(keyCode, modifiers, host.capturesTyping())) return true;
        // While typing, the inventory key is a letter and the number keys are digits.
        if (host.capturesTyping() && keyCode != GLFW.GLFW_KEY_ESCAPE) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (host.charTyped(codePoint, modifiers) == UiHost.Reply.TAKEN) return true;
        if (!host.isRootCovered() && shortcuts.charTyped(codePoint, host.capturesTyping())) return true;
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void showOverlay(UiOverlay overlay) { host.showOverlay(overlay); }

    @Override
    public void closeOverlays() { host.closeOverlays(); }

    @Override
    public List<UiOverlay> overlays() { return host.overlays(); }

    /** Keyboard shortcuts of this screen; empty until it binds some. */
    public ShortcutMap shortcuts() { return shortcuts; }

    protected final UiComponent focusedComponent() { return host.focusedComponent(); }

    /** Moves focus to a replacement component after relayout; null clears it. */
    protected final void focusComponent(UiComponent component) { host.focusComponent(component); }

    @Override
    public void removed() {
        host.removed();
        super.removed();
    }

    @Override
    public void showModal(Modal modal) {
        host.showModal(modal);
    }

    @Override
    public void closeModal() {
        host.closeModal();
    }

    @Override
    public Modal modal() {
        return host.modal();
    }

    @Override
    public UiComponent root() {
        return host.root();
    }

    @Override
    public UiTheme theme() {
        return themeOverride == null ? UiThemes.globalTheme() : themeOverride;
    }

    @Override
    public ToastHost toastHost() {
        return host.toastHost();
    }

    @Override
    public final boolean isCarryingItem() {
        return host.isCarryingItem();
    }

    @Override
    public final Object draggedPayload() {
        return host.draggedPayload();
    }
}
