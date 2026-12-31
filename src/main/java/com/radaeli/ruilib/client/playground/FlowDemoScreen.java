package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The node canvas on the whole window, at a scale of its own. Escape goes back. */
final class FlowDemoScreen extends UiScreen {
    private final Screen parent;

    FlowDemoScreen(Screen parent, UiTheme theme) {
        super(Component.literal("Flow editor"), FlowDemo.canvas(FlowDemo.tank()), theme);
        this.parent = parent;
    }

    @Override
    protected int uiPixelScale(int windowWidth, int windowHeight) {
        return Math.max(1, Math.min(windowWidth / 900, windowHeight / 500));
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }
}
