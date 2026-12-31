package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Limits drawing to a rectangle given in the coordinates of the current pose, within the clips around it:
 *
 * <pre>{@code
 * try (UiClip clip = UiClip.push(context, bounds())) {
 *     // drawing
 * }
 * }</pre>
 *
 * <p>{@link GuiGraphics#enableScissor} ignores the pose, so under a scale it cuts at the wrong place.
 * While the pose neither moves nor scales, this is exactly that call. A clip that does not fall on
 * whole GUI units is cut at the physical pixel instead.
 */
public final class UiClip implements AutoCloseable {
    /** A rectangle in physical pixels, from the top left of the window. */
    record Pixels(int left, int top, int right, int bottom) {
    }

    /** Edges in GUI units after the pose, before any rounding. */
    record Edges(double left, double top, double right, double bottom) {
        /** Where a rectangle ends up under a pose; a rotated one is held by its bounding box. */
        static Edges of(Matrix4f pose, int left, int top, int right, int bottom) {
            if (pose.m01() == 0 && pose.m10() == 0) {
                return new Edges(pose.m30() + left * (double) pose.m00(), pose.m31() + top * (double) pose.m11(),
                        pose.m30() + right * (double) pose.m00(), pose.m31() + bottom * (double) pose.m11());
            }
            double minX = Double.POSITIVE_INFINITY, minY = minX, maxX = Double.NEGATIVE_INFINITY, maxY = maxX;
            for (int corner = 0; corner < 4; corner++) {
                Vector3f point = pose.transformPosition(
                        new Vector3f((corner & 1) == 0 ? left : right, (corner & 2) == 0 ? top : bottom, 0));
                minX = Math.min(minX, point.x());
                minY = Math.min(minY, point.y());
                maxX = Math.max(maxX, point.x());
                maxY = Math.max(maxY, point.y());
            }
            return new Edges(minX, minY, maxX, maxY);
        }

        boolean whole() {
            return whole(left) && whole(top) && whole(right) && whole(bottom);
        }

        private static boolean whole(double value) {
            return Math.abs(value - Math.rint(value)) < 1.0e-3;
        }

        Edges within(Edges outer) {
            return new Edges(Math.max(left, outer.left), Math.max(top, outer.top),
                    Math.min(right, outer.right), Math.min(bottom, outer.bottom));
        }

        Pixels pixels(double guiScale) {
            return new Pixels((int) Math.round(left * guiScale), (int) Math.round(top * guiScale),
                    (int) Math.round(right * guiScale), (int) Math.round(bottom * guiScale));
        }
    }

    /** The nesting vanilla keeps, apart from {@link GuiGraphics} so it can be checked without a running game. */
    interface Scissor {
        void enable(int left, int top, int right, int bottom);

        void disable();
    }

    private static UiClip current;

    /** The frame the clip belongs to; one left open elsewhere never limits it. */
    private final Object frame;
    private final Scissor scissor;
    private final UiClip parent;
    private final Edges edges;
    /** True when whole GUI units cannot express the limit, here or in a clip around. */
    private final boolean exact;
    private boolean closed;

    private UiClip(Object frame, Scissor scissor, UiClip parent, Edges edges, boolean exact) {
        this.frame = frame;
        this.scissor = scissor;
        this.parent = parent;
        this.edges = edges;
        this.exact = exact;
    }

    public static UiClip push(UiContext context, Bounds bounds) {
        return push(context.graphics(), bounds.x(), bounds.y(), bounds.right(), bounds.bottom());
    }

    public static UiClip push(GuiGraphics graphics, int left, int top, int right, int bottom) {
        return push(graphics, new Scissor() {
            @Override public void enable(int x0, int y0, int x1, int y1) { graphics.enableScissor(x0, y0, x1, y1); }
            @Override public void disable() { graphics.disableScissor(); }
        }, graphics.pose().last().pose(), left, top, right, bottom);
    }

    static UiClip push(Object frame, Scissor scissor, Matrix4f pose, int left, int top, int right, int bottom) {
        UiClip parent = current != null && current.frame == frame ? current : null;
        Edges own = Edges.of(pose, left, top, right, bottom);
        boolean whole = own.whole();
        if (whole) {
            scissor.enable((int) Math.rint(own.left()), (int) Math.rint(own.top()),
                    (int) Math.rint(own.right()), (int) Math.rint(own.bottom()));
        } else {
            // Vanilla still tracks the nesting, with the smallest whole rectangle that holds this one.
            scissor.enable((int) Math.floor(own.left()), (int) Math.floor(own.top()),
                    (int) Math.ceil(own.right()), (int) Math.ceil(own.bottom()));
        }
        UiClip clip = new UiClip(frame, scissor, parent, parent == null ? own : own.within(parent.edges),
                !whole || parent != null && parent.exact);
        if (clip.exact) clip.cutAtPixels();
        current = clip;
        return clip;
    }

    /** Restores the clip that was there before. */
    @Override
    public void close() {
        if (closed) return;
        closed = true;
        scissor.disable();
        current = parent;
        if (parent != null && parent.exact) parent.cutAtPixels();
    }

    private void cutAtPixels() {
        Window window = Minecraft.getInstance().getWindow();
        Pixels pixels = edges.pixels(window.getGuiScale());
        RenderSystem.enableScissor(pixels.left(), window.getHeight() - pixels.bottom(),
                Math.max(0, pixels.right() - pixels.left()), Math.max(0, pixels.bottom() - pixels.top()));
    }
}
