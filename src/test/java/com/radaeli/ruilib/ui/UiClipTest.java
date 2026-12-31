package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.radaeli.ruilib.ui.UiClip.Edges;
import com.radaeli.ruilib.ui.UiClip.Pixels;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class UiClipTest {
    /** Records what vanilla is asked for, without a window. */
    private static final class Recorder implements UiClip.Scissor {
        final List<String> calls = new ArrayList<>();
        final PoseStack pose = new PoseStack();

        UiClip push(int left, int top, int right, int bottom) {
            return UiClip.push(this, this, pose.last().pose(), left, top, right, bottom);
        }

        @Override public void enable(int left, int top, int right, int bottom) {
            calls.add(left + "," + top + "," + right + "," + bottom);
        }

        @Override public void disable() { calls.add("end"); }
    }

    private static Edges edges(UiTransform transform, int left, int top, int right, int bottom) {
        PoseStack pose = new PoseStack();
        transform.applyTo(pose);
        return Edges.of(pose.last().pose(), left, top, right, bottom);
    }

    @Test public void withoutATransformItIsTheVanillaCall() {
        Recorder graphics = new Recorder();
        try (UiClip outer = graphics.push(10, 20, 110, 220)) {
            // Dialogs and popups only move in depth.
            graphics.pose.pushPose();
            graphics.pose.translate(0, 0, 405);
            try (UiClip inner = graphics.push(12, 22, 11, 21)) {
                assertNotNull(inner);
            }
            graphics.pose.popPose();
            assertNotNull(outer);
        }
        assertEquals(List.of("10,20,110,220", "12,22,11,21", "end", "end"), graphics.calls);
    }

    @Test public void wholeMovesAndZoomsFollowThePose() {
        Recorder graphics = new Recorder();
        new UiTransform(30, -10, 2).applyTo(graphics.pose);
        try (UiClip clip = graphics.push(5, 10, 25, 40)) {
            assertNotNull(clip);
        }
        assertEquals(List.of("40,10,80,70", "end"), graphics.calls);
    }

    @Test public void closingTwiceEndsTheClipOnce() {
        Recorder graphics = new Recorder();
        UiClip clip = graphics.push(0, 0, 1, 1);
        clip.close();
        clip.close();
        assertEquals(List.of("0,0,1,1", "end"), graphics.calls);
    }

    @Test public void fractionsAreCutAtThePhysicalPixel() {
        Edges half = edges(new UiTransform(0, 0, 0.5), 5, 5, 25, 15);
        assertEquals(new Edges(2.5, 2.5, 12.5, 7.5), half);
        assertFalse(half.whole());
        assertEquals(new Pixels(5, 5, 25, 15), half.pixels(2));
        assertEquals(new Pixels(10, 10, 50, 30), half.pixels(4));
        assertTrue(edges(new UiTransform(4, 4, 0.5), 2, 2, 8, 8).whole());
    }

    @Test public void nestedClipsNeverGrow() {
        Edges outer = edges(new UiTransform(0, 0, 0.75), 1, 1, 21, 21);
        Edges inner = edges(new UiTransform(-3, 2, 0.75), 0, 0, 100, 10).within(outer);
        assertEquals(outer.left(), inner.left(), 0);
        assertEquals(2, inner.top(), 1e-6);
        assertEquals(outer.right(), inner.right(), 0);
        assertEquals(9.5, inner.bottom(), 1e-6);
    }

    @Test public void turnedContentIsHeldByItsBox() {
        PoseStack pose = new PoseStack();
        pose.mulPose(new org.joml.Quaternionf().rotateZ((float) (Math.PI / 2)));
        Edges turned = Edges.of(pose.last().pose(), 0, 0, 10, 4);
        assertEquals(-4, turned.left(), 1e-4);
        assertEquals(0, turned.top(), 1e-4);
        assertEquals(0, turned.right(), 1e-4);
        assertEquals(10, turned.bottom(), 1e-4);
    }
}
