package com.radaeli.ruilib.ui.graph;

import java.util.Objects;

/**
 * What travels through a pin. A {@code flow} type says what runs next, not a value: its wires are thicker
 * and its pins show no value.
 */
public record PinType(String id, PinShape shape, int color, boolean flow) {
    public PinType {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(shape, "shape");
    }
}
