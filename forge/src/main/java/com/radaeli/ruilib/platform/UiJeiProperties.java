package com.radaeli.ruilib.platform;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiScreen;
import mezz.jei.api.gui.handlers.IGuiProperties;
import net.minecraft.client.gui.screens.Screen;

/**
 * What JEI is told about a {@link UiScreen}: the values at the moment of asking. JEI keeps the last
 * answer and only lays itself out again when a new one differs from it, so this must be a copy; a
 * view that read the screen on demand would always equal itself.
 */
public record UiJeiProperties(Class<? extends Screen> screenClass, int guiLeft, int guiTop, int guiXSize,
                              int guiYSize, int screenWidth, int screenHeight) implements IGuiProperties {
    public UiJeiProperties(UiScreen screen) {
        this(screen.getClass(), screen.toGui(screen.jeiGuiBounds()), screen.width, screen.height);
    }

    private UiJeiProperties(Class<? extends Screen> screenClass, Bounds bounds, int screenWidth, int screenHeight) {
        this(screenClass, bounds.x(), bounds.y(), bounds.width(), bounds.height(), screenWidth, screenHeight);
    }

    /** The handler's answer: null while the screen has no size or content yet, as when it is opening. */
    public static UiJeiProperties of(UiScreen screen) {
        return snapshot(screen.getClass(), screen.toGui(screen.jeiGuiBounds()), screen.width, screen.height);
    }

    static UiJeiProperties snapshot(Class<? extends Screen> screenClass, Bounds bounds, int screenWidth,
                                    int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0 || bounds.width() <= 0 || bounds.height() <= 0) return null;
        return new UiJeiProperties(screenClass, bounds, screenWidth, screenHeight);
    }

    @Override public Class<? extends Screen> getScreenClass() { return screenClass; }
    @Override public int getGuiLeft() { return guiLeft; }
    @Override public int getGuiTop() { return guiTop; }
    @Override public int getGuiXSize() { return guiXSize; }
    @Override public int getGuiYSize() { return guiYSize; }
    @Override public int getScreenWidth() { return screenWidth; }
    @Override public int getScreenHeight() { return screenHeight; }
}
