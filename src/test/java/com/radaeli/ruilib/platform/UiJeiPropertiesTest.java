package com.radaeli.ruilib.platform;

import com.radaeli.ruilib.ui.Bounds;
import net.minecraft.client.gui.screens.Screen;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

public class UiJeiPropertiesTest {
    @Test
    public void aScreenStillOpeningHasNoProperties() {
        assertNull(UiJeiProperties.snapshot(Screen.class, new Bounds(0, 0, 220, 100), 0, 0));
        assertNull(UiJeiProperties.snapshot(Screen.class, new Bounds(0, 0, 0, 0), 640, 330));
    }

    @Test
    public void eachAnswerKeepsItsOwnValues() {
        UiJeiProperties first = UiJeiProperties.snapshot(Screen.class, new Bounds(210, 14, 220, 300), 640, 330);
        UiJeiProperties moved = UiJeiProperties.snapshot(Screen.class, new Bounds(22, 14, 408, 300), 640, 330);
        assertEquals(210, first.guiLeft());
        assertEquals(220, first.guiXSize());
        assertEquals(22, moved.guiLeft());
        assertNotEquals("JEI lays out again only when the answer changes", first, moved);
        assertEquals(first, UiJeiProperties.snapshot(Screen.class, new Bounds(210, 14, 220, 300), 640, 330));
    }
}
