package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Objects;

/**
 * A setting edited on the node itself: a number or a text typed in place, or a choice from a short menu.
 *
 * @param shown     text while it is not being edited
 * @param number    current number, or null for none
 * @param stepper   whether arrows, and the wheel while the node is selected, change it by {@code step}
 * @param clearable whether an empty text is accepted and clears it
 * @param options   the choices; empty for a number or a text
 * @param text      current text, or null when this is not a text
 * @param maxLength most characters of a text
 */
public record GraphField(String id, Component shown, Double number, double min, double max, double step,
                         boolean stepper, boolean clearable, List<Option> options, String text, int maxLength) {
    /** A choice; a null value stands for none. */
    public record Option(String value, Component label) {
        public Option {
            Objects.requireNonNull(label, "label");
        }
    }

    public GraphField {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(shown, "shown");
        options = List.copyOf(options);
        if (!(min <= max)) throw new IllegalArgumentException("Minimum above maximum");
        if (!(step > 0)) throw new IllegalArgumentException("Step must be positive");
    }

    public GraphField(String id, Component shown, Double number, double min, double max, double step,
                      boolean stepper, boolean clearable, List<Option> options) {
        this(id, shown, number, min, max, step, stepper, clearable, options, null, 0);
    }

    /** A text, which may be empty. It is reported as {@link GraphEdit.SetFieldText}. */
    public static GraphField text(String id, Component shown, String text, int maxLength) {
        if (maxLength < 1) throw new IllegalArgumentException("A text needs room for a character");
        return new GraphField(id, shown, null, 0, 0, 1, false, false, List.of(), Objects.requireNonNull(text, "text"), maxLength);
    }

    public static GraphField number(String id, Component shown, Double number, double min, double max) {
        return new GraphField(id, shown, number, min, max, 1, false, false, List.of());
    }

    public static GraphField choice(String id, Component shown, List<Option> options) {
        if (options.isEmpty()) throw new IllegalArgumentException("A choice needs options");
        return new GraphField(id, shown, null, 0, 0, 1, false, false, options);
    }

    public GraphField withStepper(double step) {
        return new GraphField(id, shown, number, min, max, step, true, clearable, options, text, maxLength);
    }

    public GraphField withClear() {
        return new GraphField(id, shown, number, min, max, step, stepper, true, options, text, maxLength);
    }

    public double clamp(double value) {
        return Math.max(min, Math.min(max, value));
    }

    /** Reads what was typed, with a comma or a point, inside the limits; null when it is not a number. */
    public Double parse(String typed) {
        try {
            double value = Double.parseDouble(typed.strip().replace(',', '.').replace('\u2212', '-'));
            return Double.isFinite(value) ? clamp(value) : null;
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
