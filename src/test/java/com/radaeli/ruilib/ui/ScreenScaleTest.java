package com.radaeli.ruilib.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ScreenScaleTest {
    @Test public void keepsTheScaleOfTheGameWhileThereIsRoom() {
        // A maximized window at 1080p loses the title bar, which may not cost a whole step.
        for (int scale = 1; scale <= 3; scale++) assertEquals(scale, UiScreen.withRoom(scale, 1920, 991, 600, 320));
        assertEquals(3, UiScreen.withRoom(4, 1920, 991, 600, 320));
        assertEquals(4, UiScreen.withRoom(4, 2560, 1440, 600, 320));
        assertEquals(1, UiScreen.withRoom(2, 854, 480, 600, 320));
        assertEquals(1, UiScreen.withRoom(3, 320, 240, 600, 320));
    }
}
