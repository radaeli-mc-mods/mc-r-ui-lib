package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiIcon;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;

/** The nodes {@link FlowDemo} offers. */
enum FlowKind {
    EVERY("Every X ticks", "Trigger", "Triggers", 112, 0xFFCEA05A, "..#####..", ".#.....#.", "#...#...#", "#...#...#", "#...###.#", "#.......#", "#.......#", ".#.....#.", "..#####.."),
    TANK("Fuel tank", "System Probe", "Devices", 140, 0xFF9CC2F0, ".........", "..#####..", ".#..#..#.", "#...#...#", "#..#....#", "#.##....#", "#.......#", "#########", "........."),
    LEVER("Throttle", "Throttle Lever", "Devices", 140, 0xFFE09A7C, "#####....", "#####....", "#####.##.", "########.", "#########", "########.", "#####.##.", "#####....", "#####...."),
    TUBE("Panel tube", "Nixie Tube", "Devices", 140, 0xFFE09A7C, "#####....", "#####....", "#####.##.", "########.", "#########", "########.", "#####.##.", "#####....", "#####...."),
    CLUTCH("Clutch", "Transmission", "Devices", 140, 0xFFE09A7C, "#####....", "#####....", "#####.##.", "########.", "#########", "########.", "#####.##.", "#####....", "#####...."),
    REMAP("Remap", "Changes the scale", "Values", 128, 0xFFCEC4B5, "......#..", ".######..", "......#..", ".........", ".........", "..#......", "..######.", "..#......", "........."),
    SEQUENCE("Sequence", "In order", "Order", 84, 0xFFF6EDD8, "......###", "....##.#.", "...#.....", "####..###", "...#.....", "....##.#.", "......###", ".........", ".........");

    static final UiIcon FRAME_ICON = icon("###...###", "#.......#", "#.......#", ".........", ".........", ".........", "#.......#", "#.......#", "###...###");
    static final UiIcon NOTE_ICON = icon("########.", "#......#.", "#.####.#.", "#......#.", "#.####.#.", "#......#.", "#.##.###.", "#....#...", "######...");

    final String label;
    final String subtitle;
    final String category;
    final int width;
    final int color;
    final UiIcon icon;

    FlowKind(String label, String subtitle, String category, int width, int color, String... pixels) {
        this.label = label;
        this.subtitle = subtitle;
        this.category = category;
        this.width = width;
        this.color = color;
        icon = icon(pixels);
    }

    private static UiIcon icon(String... pixels) {
        return new UiIcon() {
            @Override public int width(Font font, UiTheme theme) { return 9; }
            @Override public int height(Font font, UiTheme theme) { return 9; }
            @Override
            public void render(UiContext context, int x, int y, int color) {
                for (int row = 0; row < pixels.length; row++) {
                    for (int at = 0; at < 9; at++) {
                        if (pixels[row].charAt(at) == '#') UiPaint.rect(context, new Bounds(x + at, y + row, 1, 1), color);
                    }
                }
            }
        };
    }
}
