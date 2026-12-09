package com.radaeli.ruilib.compat.create;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ItemSlot;
import com.radaeli.ruilib.ui.QuickFillTarget;
import com.radaeli.ruilib.ui.UiColor;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A pair of ghost item slots that picks a Create Redstone Link frequency. Requires Create: check
 * {@link CreateCompat#isLoaded()} before constructing it.
 *
 * <p>Both slots only hold a visual reference (count one); no item ever leaves an inventory. They
 * accept an item dragged from an {@link com.radaeli.ruilib.ui.InventoryGrid} picker, a click on a
 * picker item followed by a click on a slot, a shift-click on a picker item when this pair holds
 * the only slots on screen (first slot, then the second), and JEI ghost drag-and-drop. Right-click,
 * Backspace or Delete clear a slot.
 */
public final class RedstoneLinkFrequencySlots extends UiComponent implements QuickFillTarget {
    public static final int DEFAULT_GAP = 2;
    public static final int DEFAULT_SLOT_SIZE = 18;
    /** Background of the first frequency slot, matching Create's red frequency marker. */
    public static final UiColor DEFAULT_FIRST_COLOR = new UiColor(0xFF7A2626);
    /** Background of the second frequency slot, matching Create's blue frequency marker. */
    public static final UiColor DEFAULT_SECOND_COLOR = new UiColor(0xFF26447A);

    private static final int DROP_TARGET_FILL = 0x3333CC33;
    private static final int DROP_HOVER_FILL = 0x6633DD33;
    private static final int DROP_HOVER_OUTLINE = 0xFF55EE55;

    public enum Orientation {
        HORIZONTAL,
        VERTICAL
    }

    private final ItemSlot first = new ItemSlot();
    private final ItemSlot second = new ItemSlot();
    private final List<ItemSlot> slots = List.of(first, second);
    private Orientation orientation = Orientation.HORIZONTAL;
    private int gap = DEFAULT_GAP;
    private int slotSize = DEFAULT_SLOT_SIZE;
    private int nextQuickFill;
    private BiConsumer<ItemStack, ItemStack> onFrequencyChanged = (a, b) -> { };

    /** Creates an empty pair. Throws {@link IllegalStateException} when Create is not installed. */
    public RedstoneLinkFrequencySlots() {
        this(ItemStack.EMPTY, ItemStack.EMPTY);
    }

    /** Creates a pair showing an existing frequency. Throws when Create is not installed. */
    public RedstoneLinkFrequencySlots(ItemStack firstItem, ItemStack secondItem) {
        CreateCompat.requireLoaded("RedstoneLinkFrequencySlots");
        first.setItemStack(Objects.requireNonNull(firstItem, "firstItem"));
        second.setItemStack(Objects.requireNonNull(secondItem, "secondItem"));
        first.setBackgroundColor(DEFAULT_FIRST_COLOR);
        second.setBackgroundColor(DEFAULT_SECOND_COLOR);
        Consumer<ItemStack> changed = ignored -> onFrequencyChanged.accept(firstItem(), secondItem());
        first.setOnItemChanged(changed);
        second.setOnItemChanged(changed);
    }

    /** True when the component can be created, which is when Create is installed. */
    public static boolean isAvailable() {
        return CreateCompat.isLoaded();
    }

    public Orientation orientation() {
        return orientation;
    }

    /** Places the second slot right of the first (default) or below it. */
    public RedstoneLinkFrequencySlots setOrientation(Orientation orientation) {
        this.orientation = Objects.requireNonNull(orientation, "orientation");
        return this;
    }

    public int gap() {
        return gap;
    }

    /** Space between the two slots, 0 to 64 pixels. Default 2. */
    public RedstoneLinkFrequencySlots setGap(int gap) {
        if (gap < 0 || gap > 64) throw new IllegalArgumentException("gap must be 0 to 64");
        this.gap = gap;
        return this;
    }

    public int slotSize() {
        return slotSize;
    }

    /** Side of each square slot, 16 to 64 pixels. Default 18, like a vanilla inventory slot. */
    public RedstoneLinkFrequencySlots setSlotSize(int slotSize) {
        if (slotSize < 16 || slotSize > 64) throw new IllegalArgumentException("slotSize must be 16 to 64");
        this.slotSize = slotSize;
        return this;
    }

    /** First (red) frequency item, a defensive copy; {@link ItemStack#EMPTY} when unset. */
    public ItemStack firstItem() {
        return first.itemStack();
    }

    /** Second (blue) frequency item, a defensive copy; {@link ItemStack#EMPTY} when unset. */
    public ItemStack secondItem() {
        return second.itemStack();
    }

    /** Replaces both items. Stacks are stored as count-one references. */
    public RedstoneLinkFrequencySlots setFrequency(ItemStack firstItem, ItemStack secondItem) {
        first.setItemStack(Objects.requireNonNull(firstItem, "firstItem"));
        second.setItemStack(Objects.requireNonNull(secondItem, "secondItem"));
        return this;
    }

    /** Empties both slots. */
    public void clear() {
        setFrequency(ItemStack.EMPTY, ItemStack.EMPTY);
    }

    /** Called with (first, second) whenever either slot changes. */
    public RedstoneLinkFrequencySlots setOnFrequencyChanged(BiConsumer<ItemStack, ItemStack> onFrequencyChanged) {
        this.onFrequencyChanged = Objects.requireNonNull(onFrequencyChanged, "onFrequencyChanged");
        return this;
    }

    /** Overrides the first slot's red background. */
    public RedstoneLinkFrequencySlots setFirstBackgroundColor(UiColor color) {
        first.setBackgroundColor(color);
        return this;
    }

    /** Overrides the second slot's blue background. */
    public RedstoneLinkFrequencySlots setSecondBackgroundColor(UiColor color) {
        second.setBackgroundColor(color);
        return this;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        first.setEnabled(enabled);
        second.setEnabled(enabled);
    }

    @Override
    public List<ItemSlot> quickFillSlots() {
        return slots;
    }

    /** Fills the first empty slot; with both set, alternates starting from the first. */
    @Override
    public boolean quickFill(ItemStack stack) {
        if (!isEnabled() || stack.isEmpty()) return false;
        int index = first.itemStack().isEmpty() ? 0 : second.itemStack().isEmpty() ? 1 : nextQuickFill;
        slots.get(index).setItemStack(stack);
        nextQuickFill = 1 - index;
        return true;
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        int length = slotSize * 2 + gap;
        return (orientation == Orientation.HORIZONTAL ? new UiSize(length, slotSize)
                : new UiSize(slotSize, length)).constrain(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds area = bounds();
        boolean horizontal = orientation == Orientation.HORIZONTAL;
        // Slots stay square; spare room centers the pair on the cross axis.
        int size = Math.max(0, Math.min(slotSize, horizontal
                ? Math.min(area.height(), (area.width() - gap) / 2)
                : Math.min(area.width(), (area.height() - gap) / 2)));
        int x = horizontal ? area.x() : area.x() + (area.width() - size) / 2;
        int y = horizontal ? area.y() + (area.height() - size) / 2 : area.y();
        first.layout(font, theme, new Bounds(x, y, size, size));
        second.layout(font, theme, horizontal ? new Bounds(x + size + gap, y, size, size)
                : new Bounds(x, y + size + gap, size, size));
    }

    @Override
    public void render(UiContext context) {
        first.render(context);
        second.render(context);
        if (isEnabled() && isPickerCarrying()) {
            for (ItemSlot slot : slots) {
                boolean hovered = slot.bounds().contains(context.mouseX(), context.mouseY());
                UiPaint.rect(context, slot.bounds(), hovered ? DROP_HOVER_FILL : DROP_TARGET_FILL);
                if (hovered) {
                    UiPaint.roundedOutline(context, slot.bounds(), DROP_HOVER_OUTLINE,
                            context.theme().tokens().radii().medium());
                }
            }
        }
    }

    private static boolean isPickerCarrying() {
        return Minecraft.getInstance().screen instanceof UiScreen screen && screen.isCarryingItem();
    }

    @Override
    public UiComponent hitTest(double mouseX, double mouseY) {
        if (!isEnabled() || !bounds().contains(mouseX, mouseY)) return null;
        UiComponent hit = second.hitTest(mouseX, mouseY);
        return hit != null ? hit : first.hitTest(mouseX, mouseY);
    }

    @Override
    public UiComponent inspectionHitTest(double x, double y) {
        if (!bounds().contains(x, y)) return null;
        UiComponent hit = second.inspectionHitTest(x, y);
        if (hit == null) hit = first.inspectionHitTest(x, y);
        return hit != null ? hit : this;
    }

    @Override
    public void visitComponents(Consumer<UiComponent> visitor) {
        visitor.accept(this);
        first.visitComponents(visitor);
        second.visitComponents(visitor);
    }

    @Override
    public void visitFocusable(Consumer<UiComponent> visitor) {
        if (!isEnabled()) return;
        first.visitFocusable(visitor);
        second.visitFocusable(visitor);
    }
}
