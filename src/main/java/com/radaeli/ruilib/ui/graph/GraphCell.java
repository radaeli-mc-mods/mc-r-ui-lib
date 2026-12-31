package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;

import java.util.Objects;

/** A piece of a row. */
public sealed interface GraphCell {
    /** Fixed text. */
    record Text(Component text) implements GraphCell {
        public Text {
            Objects.requireNonNull(text, "text");
        }
    }

    /** The live value of a pin of the same node, from {@link GraphView#value}. */
    record Value(String pin, boolean output) implements GraphCell {
        public Value {
            Objects.requireNonNull(pin, "pin");
        }
    }

    /** A setting. */
    record Field(GraphField field) implements GraphCell {
        public Field {
            Objects.requireNonNull(field, "field");
        }
    }
}
