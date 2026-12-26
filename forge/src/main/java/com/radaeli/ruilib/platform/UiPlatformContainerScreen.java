package com.radaeli.ruilib.platform;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Adapts 1.20.1's container screen to the toolkit: four-argument scrolling and an explicit background. */
public abstract class UiPlatformContainerScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    protected UiPlatformContainerScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** Draws the background, the panel and the slots, everything vanilla does except the tooltip. */
    protected final void renderContainer(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final boolean mouseScrolled(double x, double y, double delta) {
        return mouseScrolled(x, y, 0, delta);
    }

    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return super.mouseScrolled(x, y, scrollY);
    }
}
