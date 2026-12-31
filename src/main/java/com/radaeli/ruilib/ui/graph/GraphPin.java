package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.Objects;

/** One end a wire can hold on to. A {@code missing} pin no longer exists but still has a wire, so it stays visible. */
public record GraphPin(String id, Component label, PinType type, boolean missing) {
    public GraphPin {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(type, "type");
    }

    public GraphPin(String id, Component label, PinType type) {
        this(id, label, type, false);
    }
}
