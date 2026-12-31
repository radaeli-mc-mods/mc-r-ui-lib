package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Focus, input routing, dialogs, toasts, tooltips and dragging of a component tree. It knows nothing
 * of the vanilla screen it lives in, so that {@link UiScreen} and {@link UiContainerScreen} behave alike.
 */
final class UiHost {
    private static final float CARRIED_ITEM_Z_INDEX = 450.0F;
    /** How far the pointer travels before a press on a {@link DragSource} becomes a drag. */
    private static final double DRAG_THRESHOLD = 3;
    private static final double NOWHERE = -1.0e6;
    /** Overlays lie above the tooltips of what they cover, each above the items of the one before. */
    private static final float OVERLAY_Z_INDEX = 620.0F;
    private static final float OVERLAY_Z_STEP = 250.0F;

    /** The screen's side: its size, and the hooks a subclass may override. */
    interface Owner {
        UiTheme theme();

        Font font();

        int width();

        int height();

        void layoutRoot(UiTheme theme);

        boolean toastClicked(double mouseX, double mouseY, int button);

        QuickFillTarget quickFillTarget();
    }

    /** What became of an input event. */
    enum Reply {
        /** The toolkit used it. */
        TAKEN,
        /** A component was there and had no use for it. */
        DECLINED,
        /** Nothing of the toolkit was there. */
        NOBODY
    }

    private final UiComponent root;
    private final Owner owner;
    private final ToastHost toastHost = new ToastHost();
    private UiTheme layoutTheme;
    private boolean keyboardFocus;
    private UiComponent focusedComponent;
    private UiComponent focusBeforeModal;
    private UiComponent pressedComponent;
    private Modal modal;
    private Modal closingModal;
    private final OverlayStack overlays = new OverlayStack();
    private ItemStack carriedItem = ItemStack.EMPTY;
    private InventoryGrid carriedFromGrid;
    private int carriedFromSlot = -1;
    private int carriedMouseButton = -1;
    private boolean draggingInventoryItem;
    private DragSource dragSource;
    private Object dragPayload;
    private double dragStartX;
    private double dragStartY;
    private boolean dragging;

    UiHost(UiComponent root, Owner owner) {
        this.root = Objects.requireNonNull(root, "root");
        this.owner = owner;
    }

    UiComponent root() { return root; }

    Modal modal() { return modal; }

    ToastHost toastHost() { return toastHost; }

    UiComponent focusedComponent() { return focusedComponent; }

    boolean isCarryingItem() { return !carriedItem.isEmpty(); }

    Object draggedPayload() { return dragging ? dragPayload : null; }

    /** True while the focused component is being typed into, so letter keys are text and not shortcuts. */
    boolean capturesTyping() { return focusedComponent != null && focusedComponent.capturesTyping(); }

    // Layout

    void init() {
        layoutAll(owner.theme());
        clearFocus();
        if (!overlays.isEmpty()) focusFirst(overlays.top());
    }

    void ensureThemeLayout() {
        UiTheme activeTheme = owner.theme();
        if (activeTheme == layoutTheme || owner.font() == null) return;
        layoutAll(activeTheme);
    }

    private void layoutAll(UiTheme theme) {
        Font font = owner.font();
        toastHost.layout(font, theme, new Bounds(0, 0, owner.width(), owner.height()));
        owner.layoutRoot(theme);
        if (modal != null) modal.layoutInScreen(font, theme, owner.width(), owner.height());
        if (closingModal != null) closingModal.layoutInScreen(font, theme, owner.width(), owner.height());
        for (UiOverlay overlay : overlays.all()) overlay.layoutInScreen(font, theme, owner.width(), owner.height());
        layoutTheme = theme;
    }

    void removed() {
        closeOverlays();
        clearFocus();
        clearCarriedItem();
        endDrag();
    }

    // Rendering

    /** Draws the root, after telling the drop targets where a drag in progress is. */
    void renderRoot(UiContext context) {
        if (dragging) moveDrag(context.mouseX(), context.mouseY());
        root.render(overlays.isEmpty() ? context : context.withPointer(NOWHERE, NOWHERE));
    }

    void renderToasts(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 420);
        try {
            toastHost.render(new UiContext(graphics, owner.font(), owner.theme(), mouseX, mouseY,
                    owner.width(), owner.height()));
        } finally {
            graphics.pose().popPose();
        }
    }

    void renderClosingModal(UiContext context) {
        if (closingModal == null) return;
        closingModal.render(context);
        if (!closingModal.closeTransitionComplete()) return;
        closingModal.clearContentFocus();
        closingModal = null;
        if (focusBeforeModal == null) return;
        UiComponent previous = focusBeforeModal;
        focusBeforeModal = null;
        if (!overlays.isEmpty()) {
            overlays.all().get(0).focusBefore = previous;
            return;
        }
        root.visitFocusable(component -> { if (component == previous) focusComponent(component); });
    }

    /**
     * Draws what sits above the root and the toasts: dialog, popup, carried stack and dragged content.
     * Returns whether one of them claims the tooltip, so the caller draws none of its own.
     */
    boolean renderAbove(UiContext context) {
        GuiGraphics graphics = context.graphics();
        if (modal != null) modal.render(overlays.isEmpty() ? context : context.withPointer(NOWHERE, NOWHERE));
        renderOverlays(context);
        float lift = overlayLift();
        Select<?> select = openSelect();
        if (select != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, lift + 405);
            select.renderPopup(context);
            graphics.pose().popPose();
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, lift);
        renderCarriedItem(graphics, (int) context.mouseX(), (int) context.mouseY());
        graphics.pose().popPose();
        if (dragging) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, lift + CARRIED_ITEM_Z_INDEX);
            dragSource.renderDragged(context, context.mouseX(), context.mouseY());
            graphics.pose().popPose();
            return true;
        }
        if (select != null && select.popupContains(context.mouseX(), context.mouseY())) {
            Tooltip tooltip = select.popupTooltip(context.mouseX(), context.mouseY());
            if (tooltip != null) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, lift);
                UiPaint.tooltip(context, tooltip, (int) context.mouseX(), (int) context.mouseY());
                graphics.pose().popPose();
            }
            return true;
        }
        return closingModal != null;
    }

    private void renderOverlays(UiContext context) {
        PoseStack pose = context.graphics().pose();
        UiOverlay hovered = overlays.at(context.mouseX(), context.mouseY());
        float z = OVERLAY_Z_INDEX;
        for (UiOverlay overlay : overlays.all()) {
            if (!overlay.isOpen()) continue;
            if (overlay.takeLayoutRequest()) {
                overlay.layoutInScreen(owner.font(), owner.theme(), owner.width(), owner.height());
            }
            pose.pushPose();
            pose.translate(0, 0, z);
            try {
                overlay.render(overlay == hovered ? context : context.withPointer(NOWHERE, NOWHERE));
            } finally {
                pose.popPose();
            }
            z += OVERLAY_Z_STEP;
        }
    }

    /** How far what belongs to the topmost overlay, such as its tooltip, is raised; 0 without overlays. */
    private float overlayLift() {
        return overlays.isEmpty() ? 0 : OVERLAY_Z_INDEX + OVERLAY_Z_STEP * (overlays.all().size() - 1);
    }

    void renderActiveTooltip(UiContext context) {
        UiOverlay hovered = overlays.at(context.mouseX(), context.mouseY());
        PoseStack pose = context.graphics().pose();
        pose.pushPose();
        pose.translate(0, 0, overlayLift());
        try {
            renderTooltip(context, hovered == null ? activeRoot() : hovered, focusedComponent);
        } finally {
            pose.popPose();
        }
    }

    void renderTooltip(UiContext context, UiComponent active, UiComponent focus) {
        UiComponent hovered = active.inspectionHitTest(context.mouseX(), context.mouseY());
        Tooltip tooltip = hovered == null ? null : hovered.tooltipAt(context.mouseX(), context.mouseY());
        int x = (int) context.mouseX();
        int y = (int) context.mouseY();
        // One tooltip at a time: the component's own text wins over the item it shows.
        if (tooltip == null && hovered != null) {
            ItemStack item = hovered.itemTooltipAt(context.mouseX(), context.mouseY());
            if (!item.isEmpty()) {
                ItemRenderer.renderTooltip(context, item);
                return;
            }
        }
        // Focus tooltips help keyboard navigation; after a click they would stay behind the pointer.
        if (tooltip == null && keyboardFocus && focus != null && focus.isEnabled() && focus.isFocused()
                && focus.bounds().width() > 0) {
            tooltip = focus.tooltip();
            x = focus.bounds().right();
            y = focus.bounds().y();
        }
        if (tooltip != null) UiPaint.tooltip(context, tooltip, x, y);
    }

    /** Renders the current picker stack above components and tooltips. */
    void renderCarriedItem(GuiGraphics graphics, int mouseX, int mouseY) {
        if (carriedItem.isEmpty()) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, CARRIED_ITEM_Z_INDEX);
        graphics.renderItem(carriedItem, mouseX - 8, mouseY - 8);
        graphics.renderItemDecorations(owner.font(), carriedItem, mouseX - 8, mouseY - 8);
        graphics.pose().popPose();
    }

    // Input

    void markKeyboardInput() { keyboardFocus = true; }

    void markPointerInput() { keyboardFocus = false; }

    /** True when something floating above the root would take a click at this point. */
    boolean coversRoot(double mouseX, double mouseY) {
        return !overlays.isEmpty() || modal != null || closingModal != null || dragging || isCarryingItem() || openSelect() != null
                || toastHost.covers(mouseX, mouseY);
    }

    boolean toastClicked(double mouseX, double mouseY, int button) {
        if (!toastHost.mouseClicked(mouseX, mouseY, button)) return false;
        clearFocus();
        pressedComponent = null;
        return true;
    }

    Reply mouseClicked(double mouseX, double mouseY, int button) {
        markPointerInput();
        ensureThemeLayout();
        endDrag();
        Select<?> select = openSelect();
        if (select != null) {
            pressedComponent = null;
            if (select.bounds().contains(mouseX, mouseY)) {
                if (select.mouseClicked(mouseX, mouseY, button)) pressedComponent = select;
            } else if (select.popupContains(mouseX, mouseY)) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) select.chooseAt(mouseX, mouseY);
            } else {
                select.close();
            }
            return Reply.TAKEN;
        }
        if (!overlays.isEmpty()) {
            UiOverlay hit = overlays.at(mouseX, mouseY);
            if (hit != null) {
                closeAbove(hit);
                clickInside(hit, mouseX, mouseY, button);
                return Reply.TAKEN;
            }
            UiOverlay lowest = overlays.lowestDismissable();
            if (lowest != null) closeOverlay(lowest);
            if (lowest == null || !overlays.isEmpty() || !lowest.passesOutsideClick(button)) {
                pressedComponent = null;
                return Reply.TAKEN;
            }
        }
        if (modal != null) {
            if (modal.shouldCloseFromOutsideClick(mouseX, mouseY)) {
                closeModal();
                return Reply.TAKEN;
            }
            clickInside(modal, mouseX, mouseY, button);
            return Reply.TAKEN;
        }
        if (closingModal != null) return Reply.TAKEN;
        if (owner.toastClicked(mouseX, mouseY, button)) return Reply.TAKEN;
        UiComponent target = root.hitTest(mouseX, mouseY);
        if (handleInventoryPickerClick(target, mouseX, mouseY, button)) return Reply.TAKEN;
        clearFocus();
        armDrag(root, mouseX, mouseY, button);
        if (target == null) {
            pressedComponent = null;
            return dragSource != null ? Reply.TAKEN : Reply.NOBODY;
        }
        if (target.isFocusable()) focus(target);
        pressedComponent = target.mouseClicked(mouseX, mouseY, button) ? target : null;
        return pressedComponent != null || target.isFocusable() || dragSource != null ? Reply.TAKEN : Reply.DECLINED;
    }

    /** A click on an overlay or a dialog, which takes it whether or not a control in it answers. */
    private void clickInside(UiComponent surface, double mouseX, double mouseY, int button) {
        UiComponent target = surface.hitTest(mouseX, mouseY);
        if (handleInventoryPickerClick(target, mouseX, mouseY, button)) return;
        clearFocus();
        if (target != null && target != modal && target.isFocusable()) focus(target);
        armDrag(surface, mouseX, mouseY, button);
        pressedComponent = target != null && target.mouseClicked(mouseX, mouseY, button) ? target : null;
    }

    Reply mouseReleased(double mouseX, double mouseY, int button) {
        if (closingModal != null) return Reply.TAKEN;
        if (draggingInventoryItem && button == carriedMouseButton) {
            UiComponent target = activeRoot().hitTest(mouseX, mouseY);
            if (target instanceof ItemSlot slot && slot.isEnabled() && !carriedItem.isEmpty()) {
                slot.acceptDrop(carriedItem);
                clearCarriedItem();
            }
            draggingInventoryItem = false;
            pressedComponent = null;
            return Reply.TAKEN;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragSource != null) {
            boolean dropped = dragging;
            Object payload = dragPayload;
            endDrag();
            if (dropped) {
                drop(payload, mouseX, mouseY);
                return Reply.TAKEN;
            }
        }
        UiComponent target = pressedComponent;
        pressedComponent = null;
        return target != null && target.mouseReleased(mouseX, mouseY, button) ? Reply.TAKEN : Reply.NOBODY;
    }

    Reply mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (closingModal != null) return Reply.TAKEN;
        if (draggingInventoryItem && button == carriedMouseButton) return Reply.TAKEN;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragSource != null) {
            if (!dragging && Math.hypot(mouseX - dragStartX, mouseY - dragStartY) > DRAG_THRESHOLD) startDrag(button);
            if (dragging) return Reply.TAKEN;
        }
        return pressedComponent != null && pressedComponent.mouseDragged(mouseX, mouseY, button, dragX, dragY)
                ? Reply.TAKEN : Reply.NOBODY;
    }

    Reply mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        ensureThemeLayout();
        Select<?> select = openSelect();
        if (select != null) {
            select.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            return Reply.TAKEN;
        }
        if (!overlays.isEmpty()) {
            UiOverlay hit = overlays.at(mouseX, mouseY);
            if (hit != null) hit.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            return Reply.TAKEN;
        }
        if (modal != null) {
            modal.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            return Reply.TAKEN;
        }
        if (closingModal != null) return Reply.TAKEN;
        return root.mouseScrolled(mouseX, mouseY, scrollX, scrollY) ? Reply.TAKEN : Reply.NOBODY;
    }

    Reply keyPressed(int keyCode, int scanCode, int modifiers) {
        markKeyboardInput();
        ensureThemeLayout();
        if (closingModal != null) return Reply.TAKEN;
        if (dragging) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) endDrag();
            return Reply.TAKEN;
        }
        Select<?> select = openSelect();
        if (select != null && select.keyPressed(keyCode, scanCode, modifiers)) return Reply.TAKEN;
        if (!overlays.isEmpty() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            UiOverlay top = overlays.top();
            top.escaped();
            closeOverlay(top);
            return Reply.TAKEN;
        }
        if (modal != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            closeModal();
            return Reply.TAKEN;
        }
        if (focusedComponent != null && !focusedComponent.isEnabled()) clearFocus();
        boolean backwards = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if (keyCode == GLFW.GLFW_KEY_TAB && (backwards || focusedComponent == null || !focusedComponent.capturesTab())) {
            moveFocus(backwards);
            return Reply.TAKEN;
        }
        if (focusedComponent != null && focusedComponent.keyPressed(keyCode, scanCode, modifiers)) return Reply.TAKEN;
        return isRootCovered() ? Reply.TAKEN : Reply.NOBODY;
    }

    Reply charTyped(char codePoint, int modifiers) {
        if (closingModal != null) return Reply.TAKEN;
        return focusedComponent != null && focusedComponent.charTyped(codePoint, modifiers)
                ? Reply.TAKEN : Reply.NOBODY;
    }

    // Dragging between components

    private void armDrag(UiComponent active, double mouseX, double mouseY, int button) {
        // A source can be taken by any part of it, also where it has no control that would answer the click.
        UiComponent hit = active.inspectionHitTest(mouseX, mouseY);
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || hit == null) return;
        // The innermost source around what was pressed wins; containers are visited before their contents.
        active.visitComponents(component -> {
            if (!(component instanceof DragSource source) || !component.isEnabled() || !holds(component, hit)) return;
            Object payload = source.dragPayload(mouseX, mouseY);
            if (payload == null) return;
            dragSource = source;
            dragPayload = payload;
        });
        dragStartX = mouseX;
        dragStartY = mouseY;
    }

    private void startDrag(int button) {
        dragging = true;
        clearFocus();
        UiComponent pressed = pressedComponent;
        pressedComponent = null;
        // Released far away, the pressed control goes back to rest without running its action.
        if (pressed != null) pressed.mouseReleased(NOWHERE, NOWHERE, button);
    }

    private void moveDrag(double mouseX, double mouseY) {
        UiComponent hit = activeRoot().inspectionHitTest(mouseX, mouseY);
        for (UiComponent target : dropTargets()) {
            ((DropTarget) target).dragMoved(dragPayload, hit != null && holds(target, hit), mouseX, mouseY);
        }
    }

    private void drop(Object payload, double mouseX, double mouseY) {
        UiComponent hit = activeRoot().inspectionHitTest(mouseX, mouseY);
        if (hit == null) return;
        List<UiComponent> targets = dropTargets();
        for (int index = targets.size() - 1; index >= 0; index--) {
            UiComponent target = targets.get(index);
            if (target.isEnabled() && holds(target, hit) && ((DropTarget) target).drop(payload, mouseX, mouseY)) return;
        }
    }

    private void endDrag() {
        boolean told = dragging;
        dragging = false;
        dragSource = null;
        dragPayload = null;
        if (told) for (UiComponent target : dropTargets()) ((DropTarget) target).dragMoved(null, false, NOWHERE, NOWHERE);
    }

    private List<UiComponent> dropTargets() {
        List<UiComponent> targets = new ArrayList<>();
        activeRoot().visitComponents(component -> { if (component instanceof DropTarget) targets.add(component); });
        return targets;
    }

    private static boolean holds(UiComponent container, UiComponent sought) {
        if (container == sought) return true;
        boolean[] found = {false};
        container.visitComponents(component -> { if (component == sought) found[0] = true; });
        return found[0];
    }

    // Focus

    private void moveFocus(boolean backwards) {
        List<UiComponent> focusable = new ArrayList<>();
        activeRoot().visitFocusable(focusable::add);
        if (focusable.isEmpty()) {
            clearFocus();
            return;
        }
        int current = focusable.indexOf(focusedComponent);
        int next = backwards
                ? (current <= 0 ? focusable.size() - 1 : current - 1)
                : (current + 1) % focusable.size();
        focus(focusable.get(next));
    }

    void focusComponent(UiComponent component) {
        if (component == null) clearFocus();
        else focus(component);
    }

    private void focus(UiComponent component) {
        clearFocus();
        if (component.isFocusable() && component.isEnabled()) {
            focusedComponent = component;
            focusedComponent.setFocused(true);
        }
    }

    void clearFocus() {
        if (focusedComponent != null) {
            focusedComponent.setFocused(false);
            focusedComponent = null;
        }
    }

    // Dialogs and popups

    UiComponent activeRoot() { return !overlays.isEmpty() ? overlays.top() : modal == null ? root : modal; }

    /** True while a dialog or an overlay has the keyboard, so the root and its shortcuts have not. */
    boolean isRootCovered() { return modal != null || closingModal != null || !overlays.isEmpty(); }

    List<UiOverlay> overlays() { return overlays.all(); }

    void showOverlay(UiOverlay overlay) {
        ensureThemeLayout();
        Objects.requireNonNull(overlay, "overlay").close();
        endDrag();
        overlay.focusBefore = focusedComponent;
        overlay.host = this;
        overlay.layoutInScreen(owner.font(), owner.theme(), owner.width(), owner.height());
        overlays.push(overlay);
        clearFocus();
        focusFirst(overlay);
    }

    void closeOverlays() {
        if (!overlays.isEmpty()) closeOverlay(overlays.all().get(0));
    }

    private void closeAbove(UiOverlay overlay) {
        List<UiOverlay> all = overlays.all();
        int above = all.indexOf(overlay) + 1;
        if (above < all.size()) closeOverlay(all.get(above));
    }

    /** Closes an overlay and those above it, and gives the keyboard back to what had it before them. */
    void closeOverlay(UiOverlay overlay) {
        List<UiOverlay> closed = overlays.removeFrom(overlay);
        if (closed.isEmpty()) return;
        endDrag();
        pressedComponent = null;
        clearFocus();
        UiComponent previous = overlay.focusBefore;
        for (UiOverlay each : closed) {
            each.host = null;
            each.focusBefore = null;
        }
        boolean[] attached = {false};
        if (previous != null) activeRoot().visitFocusable(component -> { if (component == previous) attached[0] = true; });
        if (attached[0]) focus(previous);
        closed.forEach(UiOverlay::closed);
    }

    private void focusFirst(UiComponent surface) {
        List<UiComponent> focusable = new ArrayList<>();
        surface.visitFocusable(focusable::add);
        if (!focusable.isEmpty()) focus(focusable.get(0));
    }

    /** Only a focused, still-visible select can own an overlay or intercept input. */
    Select<?> openSelect() {
        if (closingModal != null || !(focusedComponent instanceof Select<?> select) || !select.isOpen()) return null;
        boolean[] attached = {false};
        activeRoot().visitFocusable(component -> { if (component == select) attached[0] = true; });
        if (!attached[0] || select.bounds().width() == 0 || select.bounds().height() == 0) {
            clearFocus();
            return null;
        }
        select.layoutPopup(owner.font(), owner.theme(), owner.width(), owner.height());
        return select.isOpen() ? select : null;
    }

    void showModal(Modal modal) {
        ensureThemeLayout();
        Objects.requireNonNull(modal, "modal");
        closeOverlays();
        UiComponent previous = this.modal == null ? focusedComponent : focusBeforeModal;
        endDrag();
        closeModal();
        focusBeforeModal = previous;
        this.modal = modal;
        closingModal = null;
        modal.beginOpen();
        modal.layoutInScreen(owner.font(), owner.theme(), owner.width(), owner.height());
        pressedComponent = null;
        clearFocus();
        focusFirst(modal);
    }

    void closeModal() {
        Modal closing = modal;
        if (closing == null) return;
        closeOverlays();
        if (modal != closing) return;
        endDrag();
        modal = null;
        closing.beginClose();
        closingModal = closing;
        pressedComponent = null;
        clearFocus();
        closing.closed();
    }

    // Inventory picker

    private boolean handleInventoryPickerClick(UiComponent target, double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;

        if (target instanceof ItemSlot itemSlot && itemSlot.isEnabled() && !carriedItem.isEmpty()) {
            clearFocus();
            focus(itemSlot);
            itemSlot.acceptDrop(carriedItem);
            clearCarriedItem();
            pressedComponent = null;
            return true;
        }

        if (!(target instanceof InventoryGrid grid)
                || grid.interactionMode() != InventoryGrid.InteractionMode.PICKER) return false;
        int slotIndex = grid.slotIndexAt(mouseX, mouseY);
        if (slotIndex < 0) return false;

        ItemStack selected = grid.itemAt(slotIndex);
        if (selected.isEmpty()) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && Screen.hasShiftDown() && quickFill(selected)) {
            clearCarriedItem();
            pressedComponent = null;
            return true;
        }
        if (grid == carriedFromGrid && slotIndex == carriedFromSlot && !carriedItem.isEmpty()) {
            clearCarriedItem();
            return true;
        }

        clearFocus();
        if (carriedFromGrid != null) carriedFromGrid.setCarriedSlotIndex(-1);
        carriedItem = selected.copy();
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) carriedItem.setCount(1);
        carriedFromGrid = grid;
        carriedFromSlot = slotIndex;
        carriedMouseButton = button;
        draggingInventoryItem = true;
        grid.setCarriedSlotIndex(slotIndex);
        grid.notifyPicked(slotIndex, carriedItem);
        pressedComponent = null;
        return true;
    }

    /**
     * Shift-click delivery. The screen may name the target; otherwise it is the single
     * {@link QuickFillTarget} on screen, and only when it owns every visible enabled ItemSlot. With
     * any other slot around, the click falls back to picking.
     */
    boolean quickFill(ItemStack stack) {
        QuickFillTarget named = owner.quickFillTarget();
        if (named != null) return named.quickFill(stack.copy());
        List<QuickFillTarget> targets = new ArrayList<>();
        List<ItemSlot> slots = new ArrayList<>();
        activeRoot().visitComponents(component -> {
            if (!component.isEnabled() || component.bounds().width() == 0 || component.bounds().height() == 0) return;
            if (component instanceof QuickFillTarget target) targets.add(target);
            if (component instanceof ItemSlot slot) slots.add(slot);
        });
        if (targets.size() != 1) return false;
        QuickFillTarget target = targets.get(0);
        List<ItemSlot> owned = target.quickFillSlots();
        for (ItemSlot slot : slots) {
            if (owned.stream().noneMatch(candidate -> candidate == slot)) return false;
        }
        return target.quickFill(stack.copy());
    }

    void clearCarriedItem() {
        if (carriedFromGrid != null) carriedFromGrid.setCarriedSlotIndex(-1);
        carriedItem = ItemStack.EMPTY;
        carriedFromGrid = null;
        carriedFromSlot = -1;
        carriedMouseButton = -1;
        draggingInventoryItem = false;
    }
}
