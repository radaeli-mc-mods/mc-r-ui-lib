package com.radaeli.ruilib.platform;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Native 1.21.1 boundary for shared toolkit screens with real slots. */
public abstract class UiPlatformContainerScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    protected UiPlatformContainerScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** Draws the background, the panel and the slots, everything vanilla does except the tooltip. */
    protected final void renderContainer(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
