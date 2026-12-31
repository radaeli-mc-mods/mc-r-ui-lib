package com.radaeli.ruilib.ui.graph;

import java.util.Objects;

/** Names a pin. The same id may exist once on each side of a node. */
public record PinRef(int node, String pin, boolean output) {
    public PinRef {
        Objects.requireNonNull(pin, "pin");
    }

    public static PinRef input(int node, String pin) {
        return new PinRef(node, pin, false);
    }

    public static PinRef output(int node, String pin) {
        return new PinRef(node, pin, true);
    }
}
