package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/** A titled area behind the nodes. Moving it takes along what starts inside. Its id is unique among nodes, frames and notes. */
public record GraphFrame(int id, int x, int y, int width, int height, Component title, int color) {
    public static final int MIN_WIDTH = 64;
    public static final int MIN_HEIGHT = 32;

    public GraphFrame {
        Objects.requireNonNull(title, "title");
        width = Math.max(MIN_WIDTH, width);
        height = Math.max(MIN_HEIGHT, height);
    }

    public Bounds bounds() {
        return new Bounds(x, y, width, height);
    }
}
