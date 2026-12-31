package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;

/**
 * A list of actions at the pointer or beside a control. An item can have an icon, its shortcut on the
 * right and a submenu, and a disabled one says why. Arrows, Home, End, Enter and Escape work, and a menu
 * taller than the screen scrolls.
 */
public final class ContextMenu extends UiOverlay {
    /** One line of a menu. Items do not change; each {@code with} returns another one. */
    public record Item(Component label, UiIcon icon, Component shortcut, Component disabledReason,
                       Runnable action, List<Item> submenu) {
        public static final Item SEPARATOR = new Item(Component.empty(), null, null, null, null, List.of());

        public Item {
            Objects.requireNonNull(label, "label");
            submenu = List.copyOf(submenu);
        }

        public static Item action(Component label, Runnable action) {
            return new Item(label, null, null, null, Objects.requireNonNull(action, "action"), List.of());
        }

        public static Item submenu(Component label, List<Item> items) {
            if (items.isEmpty()) throw new IllegalArgumentException("A submenu needs an item");
            return new Item(label, null, null, null, null, items);
        }

        public Item withIcon(UiIcon icon) {
            return new Item(label, icon, shortcut, disabledReason, action, submenu);
        }

        /** Only shows the keys; {@link ShortcutMap} is what makes them work. */
        public Item withShortcut(Shortcut shortcut) {
            return new Item(label, icon, shortcut.label(), disabledReason, action, submenu);
        }

        /** Keeps the item in its place but turned off. The reason shows as its tooltip. */
        public Item disabled(Component reason) {
            return new Item(label, icon, shortcut, Objects.requireNonNull(reason, "reason"), action, submenu);
        }

        public boolean isSeparator() { return action == null && submenu.isEmpty(); }

        public boolean isEnabled() { return disabledReason == null && !isSeparator(); }
    }

    private static final int SEPARATOR_HEIGHT = 5;
    private static final int SIDE_PADDING = 8;
    private static final int COLUMN_GAP = 6;
    private static final int SHORTCUT_GAP = 16;
    /** How long the pointer rests on an item before its submenu opens, or the open one closes. */
    private static final long DWELL_NANOS = 180_000_000L;

    private final List<Item> items;
    private final double pointX;
    private final double pointY;
    private final ContextMenu parent;
    private final Bounds anchor;
    private int rowHeight = 20;
    private int frame = 1;
    private int scroll;
    private int highlighted = -1;
    private int pressed = -1;
    private ContextMenu child;
    private int childIndex = -1;
    private double lastX = Double.NaN;
    private double lastY = Double.NaN;
    private boolean scrolled;
    private int dwellIndex = -1;
    private long dwellSince;
    private boolean dwellDone;

    /** Opens at a point, usually where the right button was pressed. */
    public ContextMenu(double x, double y, List<Item> items) {
        this(items, x, y, null, null);
    }

    /** Opens below an area, such as the button that shows the menu. */
    public ContextMenu(Bounds anchor, List<Item> items) {
        this(items, 0, 0, Objects.requireNonNull(anchor, "anchor"), null);
    }

    private ContextMenu(List<Item> items, double x, double y, Bounds anchor, ContextMenu parent) {
        this.items = List.copyOf(items);
        if (this.items.stream().allMatch(Item::isSeparator)) throw new IllegalArgumentException("A menu needs an item");
        this.pointX = x;
        this.pointY = y;
        this.anchor = anchor;
        this.parent = parent;
    }

    public List<Item> items() { return items; }

    /** Index of the item the keyboard or the pointer is on, or -1. */
    public int highlightedIndex() { return highlighted; }

    /** The submenu open now, or null. */
    public ContextMenu openSubmenu() { return child != null && child.isOpen() ? child : null; }

    // Layout

    @Override
    protected Bounds place(Font font, UiTheme theme, int screenWidth, int screenHeight) {
        UiSize size = measure(font, theme, screenWidth - UiPlacement.MARGIN * 2, screenHeight - UiPlacement.MARGIN * 2);
        if (parent != null) {
            return UiPlacement.beside(anchor, size, UiPlacement.Side.RIGHT, Alignment.START, 0, screenWidth, screenHeight);
        }
        if (anchor != null) {
            return UiPlacement.beside(anchor, size, UiPlacement.Side.BOTTOM, Alignment.START, 2, screenWidth, screenHeight);
        }
        return UiPlacement.atPoint(pointX, pointY, size, screenWidth, screenHeight);
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        updateMetrics(font, theme);
        int label = 0;
        int trailing = 0;
        for (Item item : items) {
            label = Math.max(label, UiText.width(font, item.label(), theme));
            if (item.shortcut() != null) {
                trailing = Math.max(trailing, SHORTCUT_GAP + UiText.width(font, item.shortcut(), theme));
            }
            if (!item.submenu().isEmpty()) trailing = Math.max(trailing, SHORTCUT_GAP + 5);
        }
        return new UiSize(frame * 2 + SIDE_PADDING * 2 + iconColumn(font, theme) + label + trailing,
                frame * 2 + contentHeight()).constrain(Math.max(0, maxWidth), Math.max(0, maxHeight));
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        updateMetrics(font, theme);
        scroll = clampScroll(scroll);
    }

    private void updateMetrics(Font font, UiTheme theme) {
        frame = theme.skin().pixelated() ? theme.skin().metrics().frameInset() : 3;
        rowHeight = Math.max(14, UiText.height(font, theme) + 6);
    }

    private int iconColumn(Font font, UiTheme theme) {
        int widest = 0;
        for (Item item : items) if (item.icon() != null) widest = Math.max(widest, item.icon().width(font, theme));
        return widest == 0 ? 0 : widest + COLUMN_GAP;
    }

    private int heightOf(int index) { return items.get(index).isSeparator() ? SEPARATOR_HEIGHT : rowHeight; }

    private int offsetOf(int index) {
        int offset = 0;
        for (int i = 0; i < index; i++) offset += heightOf(i);
        return offset;
    }

    private int contentHeight() { return offsetOf(items.size()); }

    private int clampScroll(int value) {
        return Math.max(0, Math.min(value, contentHeight() - (bounds().height() - frame * 2)));
    }

    /** Where an item is on the screen, also when scrolled out of sight. */
    public Bounds itemBounds(int index) {
        return new Bounds(bounds().x() + frame, bounds().y() + frame + offsetOf(index) - scroll,
                Math.max(0, bounds().width() - frame * 2), heightOf(index));
    }

    private Bounds viewport() { return bounds().inset(Insets.all(frame)); }

    private int itemAt(double x, double y) {
        if (!viewport().contains(x, y)) return -1;
        for (int index = 0; index < items.size(); index++) {
            if (itemBounds(index).contains(x, y)) return items.get(index).isSeparator() ? -1 : index;
        }
        return -1;
    }

    // Rendering

    @Override
    public void render(UiContext context) {
        followPointer(context);
        paintBacking(context, bounds(), context.theme().palette().card(), context.theme().tokens().radii().medium());
        UiPaint.card(context, bounds());
        try (UiClip ignored = UiClip.push(context, viewport())) {
            for (int index = 0; index < items.size(); index++) {
                Bounds row = itemBounds(index);
                if (row.bottom() > viewport().y() && row.y() < viewport().bottom()) renderItem(context, index, row);
            }
        }
        int color = context.theme().palette().mutedText();
        if (scroll > 0) UiIcons.UP.render(context, bounds().right() - 11, bounds().y() + frame + 1, color);
        if (scroll < clampScroll(Integer.MAX_VALUE)) {
            UiIcons.DOWN.render(context, bounds().right() - 11, bounds().bottom() - frame - 6, color);
        }
    }

    private void renderItem(UiContext context, int index, Bounds row) {
        Item item = items.get(index);
        UiPalette palette = context.theme().palette();
        boolean pixelated = context.theme().skin().pixelated();
        if (item.isSeparator()) {
            if (pixelated) UiPaint.rect(context, row, WorkshopSkin.ROW);
            UiPaint.divider(context, new Bounds(row.x() + 4, row.centerY(), Math.max(0, row.width() - 8), 1));
            return;
        }
        boolean lit = index == highlighted || openSubmenu() != null && index == childIndex;
        boolean strong = pixelated && lit && item.isEnabled();
        if (strong) UiPaint.rect(context, row, palette.buttonPressed());
        else if (lit && item.isEnabled()) UiPaint.rect(context, row, palette.buttonHover());
        else if (pixelated) UiPaint.rect(context, row, WorkshopSkin.ROW);
        // A disabled item still shows where the keyboard is, without looking like it can be chosen.
        if (lit && !item.isEnabled()) UiPaint.outline(context, row, UiPaint.withAlpha(palette.mutedText(), 0.5));
        int text = strong ? WorkshopSkin.TEXT_SELECTED : item.isEnabled() ? palette.text() : UiPaint.withAlpha(palette.mutedText(), 0.6);
        int quiet = strong ? text : item.isEnabled() ? palette.mutedText() : text;
        int left = row.x() + SIDE_PADDING;
        int right = row.right() - SIDE_PADDING;
        int textY = row.centerY() - UiText.height(context) / 2;
        if (item.icon() != null) {
            item.icon().render(context, left, row.centerY() - item.icon().height(context.font(), context.theme()) / 2, text);
        }
        left += iconColumn(context.font(), context.theme());
        if (!item.submenu().isEmpty()) {
            UiIcons.PLAY.render(context, right - 5, row.centerY() - 3, quiet);
            right -= 5 + COLUMN_GAP;
        } else if (item.shortcut() != null) {
            int width = UiText.width(context.font(), item.shortcut(), context.theme());
            UiPaint.text(context, item.shortcut(), right - width, textY, quiet);
            right -= width + COLUMN_GAP;
        }
        float scale = context.theme().tokens().typography().bodyScale();
        UiPaint.text(context, UiText.ellipsize(context.font(), item.label(), (int) Math.ceil(Math.max(0, right - left) / scale)),
                left, textY, text, UiTextStyle.BODY);
    }

    /** The highlight follows a moving pointer; a resting one leaves it to the keyboard. */
    private void followPointer(UiContext context) {
        double x = context.mouseX();
        double y = context.mouseY();
        long now = context.frameTimeNanos();
        int under = itemAt(x, y);
        // Where the pointer already was when the menu opened says nothing about what the player wants.
        boolean moved = scrolled || !Double.isNaN(lastX) && (x != lastX || y != lastY);
        lastX = x;
        lastY = y;
        scrolled = false;
        if (moved && under >= 0) highlighted = under;
        else if (moved && openSubmenu() == null) highlighted = -1;
        if (under != dwellIndex) {
            dwellIndex = under;
            dwellSince = now;
            dwellDone = !moved;
        }
        if (under < 0 || dwellDone || now - dwellSince < DWELL_NANOS) return;
        dwellDone = true;
        if (openSubmenu() != null && childIndex == under) return;
        if (openSubmenu() != null) child.close();
        if (items.get(under).isEnabled() && !items.get(under).submenu().isEmpty()) openChild(under, false);
    }

    @Override
    public Tooltip tooltip() { return reasonOf(highlighted); }

    @Override
    public Tooltip tooltipAt(double mouseX, double mouseY) { return reasonOf(itemAt(mouseX, mouseY)); }

    private Tooltip reasonOf(int index) {
        Component reason = index < 0 ? null : items.get(index).disabledReason();
        return reason == null ? null : Tooltip.of(reason);
    }

    // Input

    @Override
    public boolean isFocusable() { return true; }

    /** The right button closes a menu and still reaches the screen, which opens the next one there. */
    @Override
    protected boolean passesOutsideClick(int button) { return button == GLFW.GLFW_MOUSE_BUTTON_RIGHT; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int index = itemAt(mouseX, mouseY);
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || index < 0) return false;
        highlighted = index;
        if (items.get(index).isEnabled() && !items.get(index).submenu().isEmpty()) {
            dwellIndex = index;
            dwellDone = true;
            openChild(index, false);
            return false;
        }
        pressed = index;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (pressed < 0 || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        int index = pressed;
        pressed = -1;
        if (itemAt(mouseX, mouseY) == index) choose(index);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = clampScroll(scroll - (int) Math.round(scrollY * rowHeight));
        if (next != scroll && openSubmenu() != null) child.close();
        scroll = next;
        scrolled = true;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_DOWN -> move(highlighted, 1);
            case GLFW.GLFW_KEY_UP -> move(highlighted < 0 ? items.size() : highlighted, -1);
            case GLFW.GLFW_KEY_HOME -> move(-1, 1);
            case GLFW.GLFW_KEY_END -> move(items.size(), -1);
            case GLFW.GLFW_KEY_RIGHT -> {
                if (highlighted < 0 || !items.get(highlighted).isEnabled()
                        || items.get(highlighted).submenu().isEmpty()) return false;
                openChild(highlighted, true);
            }
            case GLFW.GLFW_KEY_LEFT -> {
                if (parent == null) return false;
                close();
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (highlighted < 0) return false;
                choose(highlighted);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Goes to the next item that is not a separator, around the ends. */
    private void move(int from, int step) {
        int index = from;
        do index = Math.floorMod(index + step, items.size()); while (items.get(index).isSeparator());
        highlighted = index;
        int top = offsetOf(index);
        int room = bounds().height() - frame * 2;
        if (top < scroll) scroll = top;
        else if (top + rowHeight > scroll + room) scroll = clampScroll(top + rowHeight - room);
    }

    private void choose(int index) {
        Item item = items.get(index);
        if (!item.isEnabled()) return;
        if (!item.submenu().isEmpty()) {
            openChild(index, true);
            return;
        }
        ContextMenu root = this;
        while (root.parent != null) root = root.parent;
        // Closed first, so the action may open a dialog or another menu.
        root.close();
        item.action().run();
    }

    private void openChild(int index, boolean byKeyboard) {
        if (host == null) return;
        if (openSubmenu() != null) child.close();
        Bounds row = itemBounds(index);
        child = new ContextMenu(items.get(index).submenu(), 0, 0, row, this);
        childIndex = index;
        highlighted = index;
        if (byKeyboard) child.highlighted = child.firstItem();
        host.showOverlay(child);
    }

    private int firstItem() {
        int index = 0;
        while (items.get(index).isSeparator()) index++;
        return index;
    }
}
