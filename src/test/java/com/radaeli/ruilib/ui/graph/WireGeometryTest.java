package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiQuads;
import org.junit.Test;

import static org.junit.Assert.*;

public class WireGeometryTest {
    private static final double[][] WIRES = {
            {0, 0, 200, 60}, {0, 0, 5, 40}, {0, 0, 400, 0}, {100, 20, -80, 90}, {0, 0, -300, 0}, {0, 0, 0, 0}, {10.5, 7.5, 40.5, -33.5}};

    @Test public void startsAndEndsAtThePins() {
        for (double[] w : WIRES) {
            WireGeometry wire = WireGeometry.between(w[0], w[1], w[2], w[3]);
            assertEquals(w[0], wire.x(0), 1e-9);
            assertEquals(w[1], wire.y(0), 1e-9);
            assertEquals(w[2], wire.x(1), 1e-9);
            assertEquals(w[3], wire.y(1), 1e-9);
            // The buttons go here, whatever the bend.
            assertEquals((w[0] + w[2]) / 2, wire.x(0.5), 1e-9);
            assertEquals((w[1] + w[3]) / 2, wire.y(0.5), 1e-9);
        }
    }

    @Test public void boundsHoldTheWholeCurve() {
        for (double[] w : WIRES) {
            WireGeometry wire = WireGeometry.between(w[0], w[1], w[2], w[3]);
            Bounds bounds = wire.bounds(1);
            for (int i = 0; i <= 200; i++) assertTrue(bounds.contains(wire.x(i / 200.0), wire.y(i / 200.0)));
        }
    }

    @Test public void distanceIsSmallOnlyOnTheWire() {
        for (double[] w : WIRES) {
            WireGeometry wire = WireGeometry.between(w[0], w[1], w[2], w[3]);
            for (int i = 0; i <= 50; i++) assertTrue(wire.distance(wire.x(i / 50.0), wire.y(i / 50.0)) < 1.5);
        }
        WireGeometry flat = WireGeometry.between(0, 0, 200, 0);
        assertEquals(12, flat.distance(100, 12), 1e-6);
        assertEquals(30, flat.distance(-30, 0), 1e-6);
    }

    @Test public void closerNeedsMorePiecesAndStraightNeedsOne() {
        WireGeometry wire = WireGeometry.between(0, 0, 200, 90);
        int last = 0;
        for (double pixels : new double[]{0.5, 1, 2, 3, 4, 8}) {
            assertTrue(wire.segments(pixels) >= last);
            last = wire.segments(pixels);
            assertTrue(last >= 8 && last <= 64);
        }
        assertEquals(1, WireGeometry.between(0, 5, 200, 5).segments(4));
        assertTrue(WireGeometry.between(200, 5, 0, 5).segments(4) > 1);
    }

    @Test public void dashesCoverTheirShare() {
        UiQuads quads = new UiQuads();
        WireGeometry flat = WireGeometry.between(0, 0, 200, 0);
        WirePainter.solid(quads, flat, 3, 2, -1);
        assertEquals(1, quads.size());
        WirePainter.dashed(quads.clear(), flat, 3, 2, 5, 3, -1);
        assertEquals(25, quads.size());
        // Thickness always covers whole pixels.
        assertEquals(1.5, WirePainter.thickness(1.5, 2), 0);
        assertEquals(2, WirePainter.thickness(1.5, 0.5), 0);
        assertEquals(5 / 3.0, WirePainter.thickness(1.5, 3), 1e-9);
    }
}
