package com.radaeli.ruilib.ui;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * The keyboard shortcuts of a screen. They only answer when no control, dialog or overlay took the key,
 * and stay silent while the player types in a field, unless a shortcut says otherwise.
 */
public final class ShortcutMap {
    public static final class Binding {
        private final Shortcut shortcut;
        private final Component description;
        private final Runnable action;
        private BooleanSupplier condition = () -> true;
        private boolean whileTyping;

        private Binding(Shortcut shortcut, Component description, Runnable action) {
            this.shortcut = Objects.requireNonNull(shortcut, "shortcut");
            this.description = Objects.requireNonNull(description, "description");
            this.action = Objects.requireNonNull(action, "action");
        }

        public Shortcut shortcut() { return shortcut; }

        /** What it does, for a list of shortcuts. */
        public Component description() { return description; }

        /** While the condition is false the key is left for whoever wants it. */
        public Binding when(BooleanSupplier condition) {
            this.condition = Objects.requireNonNull(condition, "condition");
            return this;
        }

        /** Also answers while a text field has the keyboard. For combinations that are not text, such as save. */
        public Binding whileTyping() {
            whileTyping = true;
            return this;
        }
    }

    private final List<Binding> bindings = new ArrayList<>();

    /** Fails when the combination is taken, so two actions never compete for a key. */
    public Binding bind(Shortcut shortcut, Component description, Runnable action) {
        Binding binding = new Binding(shortcut, description, action);
        for (Binding other : bindings) {
            if (other.shortcut.equals(shortcut)) {
                throw new IllegalArgumentException("Shortcut " + shortcut + " already means \""
                        + other.description.getString() + "\"");
            }
        }
        bindings.add(binding);
        return binding;
    }

    /** Every shortcut in the order it was added. */
    public List<Binding> bindings() { return List.copyOf(bindings); }

    public void clear() { bindings.clear(); }

    /** Runs the action of a pressed key. Returns whether there was one. */
    public boolean keyPressed(int keyCode, int modifiers, boolean typing) {
        for (Binding binding : bindings()) {
            if (binding.shortcut.matches(keyCode, modifiers) && run(binding, typing)) return true;
        }
        return false;
    }

    public boolean charTyped(char character, boolean typing) {
        for (Binding binding : bindings()) {
            if (binding.shortcut.matches(character) && run(binding, typing)) return true;
        }
        return false;
    }

    private static boolean run(Binding binding, boolean typing) {
        if (typing && !binding.whileTyping || !binding.condition.getAsBoolean()) return false;
        binding.action.run();
        return true;
    }
}
