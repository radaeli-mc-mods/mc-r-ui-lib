package com.radaeli.ruilib.ui;

import net.minecraft.network.chat.Component;
import org.junit.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.Assert.*;

public class ShortcutMapTest {
    private static final Component NAME = Component.literal("Duplicate");
    private final int[] runs = {0};
    private final ShortcutMap map = new ShortcutMap();

    @Test public void onlyTheExactCombinationAnswers() {
        map.bind(new Shortcut(GLFW.GLFW_KEY_D, GLFW.GLFW_MOD_CONTROL, (char) 0), NAME, () -> runs[0]++);
        assertFalse(map.keyPressed(GLFW.GLFW_KEY_D, 0, false));
        assertFalse(map.keyPressed(GLFW.GLFW_KEY_D, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT, false));
        assertTrue(map.keyPressed(GLFW.GLFW_KEY_D, GLFW.GLFW_MOD_CONTROL, false));
        assertTrue("locks do not count", map.keyPressed(GLFW.GLFW_KEY_D,
                GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_NUM_LOCK | GLFW.GLFW_MOD_CAPS_LOCK, false));
        assertEquals(2, runs[0]);
    }

    @Test public void typingSilencesAllButTheOnesThatAsk() {
        map.bind(Shortcut.key(GLFW.GLFW_KEY_F), NAME, () -> runs[0]++);
        map.bind(Shortcut.character('?'), NAME, () -> runs[0]++);
        map.bind(Shortcut.key(GLFW.GLFW_KEY_F2), NAME, () -> runs[0] += 10).whileTyping();
        assertFalse(map.keyPressed(GLFW.GLFW_KEY_F, 0, true));
        assertFalse(map.charTyped('?', true));
        assertEquals(0, runs[0]);
        assertTrue(map.keyPressed(GLFW.GLFW_KEY_F2, 0, true));
        assertTrue(map.keyPressed(GLFW.GLFW_KEY_F, 0, false));
        assertTrue(map.charTyped('?', false));
        assertEquals(12, runs[0]);
    }

    @Test public void takenCombinationsAreRefused() {
        map.bind(Shortcut.key(GLFW.GLFW_KEY_S), NAME, () -> { });
        map.bind(Shortcut.key(GLFW.GLFW_KEY_S).withShift(), NAME, () -> { });
        IllegalArgumentException conflict = assertThrows(IllegalArgumentException.class,
                () -> map.bind(Shortcut.key(GLFW.GLFW_KEY_S), Component.literal("Save"), () -> { }));
        assertTrue(conflict.getMessage().contains("Duplicate"));
        assertEquals(2, map.bindings().size());
    }

    @Test public void aFalseConditionLeavesTheKey() {
        boolean[] selected = {false};
        map.bind(Shortcut.key(GLFW.GLFW_KEY_DELETE), NAME, () -> runs[0]++).when(() -> selected[0]);
        assertFalse(map.keyPressed(GLFW.GLFW_KEY_DELETE, 0, false));
        selected[0] = true;
        assertTrue(map.keyPressed(GLFW.GLFW_KEY_DELETE, 0, false));
    }

    @Test public void labelsReadLikeAKeyboard() {
        assertEquals("Ctrl+Shift+D", new Shortcut(GLFW.GLFW_KEY_D, GLFW.GLFW_MOD_CONTROL, (char) 0).withShift().label().getString());
        assertEquals("F5", Shortcut.key(GLFW.GLFW_KEY_F5).label().getString());
        assertEquals("?", Shortcut.character('?').label().getString());
        assertThrows(IllegalArgumentException.class, () -> new Shortcut(GLFW.GLFW_KEY_UNKNOWN, 0, (char) 0));
        assertThrows(IllegalArgumentException.class, () -> new Shortcut(GLFW.GLFW_KEY_D, 0, 'd'));
    }
}
