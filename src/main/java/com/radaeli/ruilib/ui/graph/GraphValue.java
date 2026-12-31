package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.Objects;

/** What a pin carries at this moment, ready to show, with an optional explanation. */
public record GraphValue(Component text, Tone tone, Component tip) {
    public enum Tone { NORMAL, MUTED, WARNING, ERROR }

    public static final GraphValue NONE = new GraphValue(Component.literal("\u2014"), Tone.MUTED, null);

    public GraphValue {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(tone, "tone");
    }

    public GraphValue(Component text) {
        this(text, Tone.NORMAL, null);
    }

    /** No value, and why. */
    public static GraphValue missing(Component reason) {
        return new GraphValue(NONE.text(), Tone.MUTED, reason);
    }
}
