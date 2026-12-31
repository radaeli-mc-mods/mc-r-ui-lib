package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/** A piece of paper with text, behind the nodes. Its id is unique among nodes, frames and notes. */
public record GraphNote(int id, int x, int y, int width, int height, Component text, int color) {
    public static final int PAPER = 0xFFE0D2AE;
    public static final int MIN_WIDTH = 64;
    public static final int MIN_HEIGHT = 32;

    public GraphNote {
        Objects.requireNonNull(text, "text");
        width = Math.max(MIN_WIDTH, width);
        height = Math.max(MIN_HEIGHT, height);
    }

    public Bounds bounds() { return new Bounds(x, y, width, height); }
}
