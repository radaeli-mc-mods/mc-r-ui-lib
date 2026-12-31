package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * A key with its modifiers, or a typed character. Use a character for signs such as {@code ?}, whose key
 * changes with the keyboard layout.
 */
public record Shortcut(int key, int modifiers, char character) {
    private static final int KNOWN = GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT
            | GLFW.GLFW_MOD_SUPER;

    public Shortcut {
        modifiers &= KNOWN;
        if ((key == GLFW.GLFW_KEY_UNKNOWN) == (character == 0)) {
            throw new IllegalArgumentException("A shortcut is either a key or a character");
        }
        if (character != 0 && modifiers != 0) throw new IllegalArgumentException("A character takes no modifiers");
    }

    public static Shortcut key(int key) {
        return new Shortcut(key, 0, (char) 0);
    }

    /** With Ctrl, or Command on a Mac. */
    public static Shortcut command(int key) {
        return new Shortcut(key, commandModifier(), (char) 0);
    }

    public static Shortcut character(char character) {
        return new Shortcut(GLFW.GLFW_KEY_UNKNOWN, 0, character);
    }

    public Shortcut withShift() {
        return new Shortcut(key, modifiers | GLFW.GLFW_MOD_SHIFT, character);
    }

    public Shortcut withAlt() {
        return new Shortcut(key, modifiers | GLFW.GLFW_MOD_ALT, character);
    }

    /** Caps Lock and Num Lock, which some systems report as modifiers, make no difference. */
    public boolean matches(int keyCode, int pressedModifiers) {
        return character == 0 && key == keyCode && modifiers == (pressedModifiers & KNOWN);
    }

    public boolean matches(char typed) {
        return character != 0 && character == typed;
    }

    /** What to show the player, such as {@code Ctrl+Shift+D}. */
    public Component label() {
        if (character != 0) return Component.literal(String.valueOf(character));
        StringBuilder text = new StringBuilder();
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) text.append("Ctrl+");
        if ((modifiers & GLFW.GLFW_MOD_SUPER) != 0) text.append(Minecraft.ON_OSX ? "Cmd+" : "Super+");
        if ((modifiers & GLFW.GLFW_MOD_ALT) != 0) text.append("Alt+");
        if ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0) text.append("Shift+");
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z || key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            return Component.literal(text.append((char) key).toString());
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return Component.literal(text.append('F').append(key - GLFW.GLFW_KEY_F1 + 1).toString());
        }
        Component name = InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName();
        String shown = name.getString();
        // A bare sign reads better in upper case, a translated name such as "Delete" as it is.
        return Component.literal(text + (shown.length() == 1 ? shown.toUpperCase(Locale.ROOT) : shown));
    }

    private static int commandModifier() {
        return Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;
    }
}
