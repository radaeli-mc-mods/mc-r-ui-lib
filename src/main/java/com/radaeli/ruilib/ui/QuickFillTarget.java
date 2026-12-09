package com.radaeli.ruilib.ui;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * A group of ghost {@link ItemSlot}s that can be filled by shift-clicking an item in an
 * {@link InventoryGrid} picker. {@link UiScreen} only routes the shift-click here when this target
 * is the only one on screen and owns every visible ItemSlot, so the destination is never ambiguous.
 */
public interface QuickFillTarget {
    /** The ghost slots this target owns, in fill order. */
    List<ItemSlot> quickFillSlots();

    /** Places a ghost copy of the stack in the next slot. Returns false when nothing was filled. */
    boolean quickFill(ItemStack stack);
}
