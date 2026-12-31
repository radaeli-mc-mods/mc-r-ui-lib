package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import org.junit.Test;

import static org.junit.Assert.*;

public class UiTransformTest {
    private static final double[] ZOOMS = {0.25, 0.5, 1, 1.5, 2, 4};

    @Test public void pointsReturnToWhereTheyWere() {
        for (double zoom : ZOOMS) {
            UiTransform transform = new UiTransform(-37.25, 12.5, zoom);
            for (double value = -500; value <= 500; value += 12.5) {
                assertEquals(value, transform.toInnerX(transform.toOuterX(value)), 1e-9);
                assertEquals(value, transform.toInnerY(transform.toOuterY(value)), 1e-9);
            }
        }
    }

    @Test public void rectanglesReturnWhenNothingShrinks() {
        Bounds inner = new Bounds(-13, 7, 141, 26);
        for (double zoom : new double[]{1, 1.5, 2, 4}) {
            UiTransform transform = new UiTransform(33, -18, zoom);
            assertEquals(inner, transform.toInner(transform.toOuter(inner)));
        }
        assertEquals(new Bounds(10, 24, 50, 15), new UiTransform(5, 20, 0.5).toOuter(new Bounds(10, 8, 100, 30)));
        // Neighbours keep sharing an edge at any scale, so a grid shows no seams.
        UiTransform half = new UiTransform(0.3, 0, 0.75);
        assertEquals(half.toOuter(new Bounds(0, 0, 7, 7)).right(), half.toOuter(new Bounds(7, 0, 7, 7)).x());
    }

    @Test public void composingEqualsApplyingInTurn() {
        UiTransform inner = new UiTransform(3, -4, 1.5);
        UiTransform outer = new UiTransform(-20, 9, 0.5);
        UiTransform both = inner.within(outer);
        assertEquals(outer.toOuterX(inner.toOuterX(17)), both.toOuterX(17), 1e-9);
        assertEquals(outer.toOuterY(inner.toOuterY(17)), both.toOuterY(17), 1e-9);
        assertEquals(inner, inner.within(UiTransform.IDENTITY));
        assertEquals(inner, UiTransform.IDENTITY.within(inner));
    }

    @Test public void zoomKeepsThePointUnderThePointer() {
        UiTransform before = new UiTransform(40, -12, 1);
        for (double zoom : ZOOMS) {
            UiTransform after = before.zoomedTo(zoom, 200, 90);
            assertEquals(zoom, after.scale(), 0);
            assertEquals(before.toInnerX(200), after.toInnerX(200), 1e-9);
            assertEquals(before.toInnerY(90), after.toInnerY(90), 1e-9);
        }
    }

    @Test public void posesCarryTheSameTransform() {
        PoseStack pose = new PoseStack();
        assertTrue(UiTransform.of(pose).isIdentity());
        UiTransform outer = new UiTransform(16, 8, 0.5);
        UiTransform inner = new UiTransform(-4, 6, 2);
        outer.applyTo(pose);
        inner.applyTo(pose);
        assertEquals(inner.within(outer), UiTransform.of(pose));
    }

    @Test public void impossibleTransformsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> UiTransform.scaled(0));
        assertThrows(IllegalArgumentException.class, () -> UiTransform.scaled(-1));
        assertThrows(IllegalArgumentException.class, () -> UiTransform.scaled(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> UiTransform.translated(Double.POSITIVE_INFINITY, 0));
    }
}
