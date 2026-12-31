package com.radaeli.ruilib.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class UiQuadsTest {
    private static double area(UiQuads quads, int quad) {
        double area = 0;
        for (int corner = 0; corner < 4; corner++) {
            int next = (corner + 1) % 4;
            area += quads.corner(quad, corner * 2) * quads.corner(quad, next * 2 + 1)
                    - quads.corner(quad, next * 2) * quads.corner(quad, corner * 2 + 1);
        }
        return area / 2;
    }

    @Test public void everyQuadFacesThePlayer() {
        UiQuads quads = new UiQuads().rect(0, 0, 10, 4, -1)
                .quad(0, 0, 10, 0, 10, 4, 0, 4, -1).quad(0, 0, 0, 4, 10, 4, 10, 0, -1);
        for (int angle = 0; angle < 360; angle += 15) {
            quads.line(50, 50, 50 + Math.cos(Math.toRadians(angle)) * 20, 50 + Math.sin(Math.toRadians(angle)) * 20, 3, -1);
        }
        assertEquals(27, quads.size());
        // Same direction as the corners of GuiGraphics.fill: top left, bottom left, bottom right, top right.
        for (int quad = 0; quad < 3; quad++) assertEquals(-40, area(quads, quad), 1e-3);
        for (int quad = 3; quad < quads.size(); quad++) assertEquals(-60, area(quads, quad), 1e-2);
    }

    @Test public void emptyShapesAreLeftOutAndClearReuses() {
        UiQuads quads = new UiQuads().rect(4, 4, 4, 9, -1).line(1, 1, 1, 1, 2, -1).line(0, 0, 5, 5, 0, -1);
        assertEquals(0, quads.size());
        for (int i = 0; i < 1000; i++) quads.rect(i, 0, i + 1, 1, i);
        assertEquals(1000, quads.size());
        assertEquals(999, quads.corner(999, 0), 0);
        assertEquals(0, quads.clear().size());
    }
}
