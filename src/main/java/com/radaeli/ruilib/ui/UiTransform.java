package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;

/**
 * Moves and scales a drawing: {@code outer = offset + inner * scale}. "Inner" coordinates are the ones
 * components are laid out in, "outer" the ones around them, such as the content of a canvas and the
 * screen that shows it.
 */
public record UiTransform(double x, double y, double scale) {
    public static final UiTransform IDENTITY = new UiTransform(0, 0, 1);

    public UiTransform {
        if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Offset must be finite");
        if (!Double.isFinite(scale) || scale <= 0) throw new IllegalArgumentException("Scale must be positive");
    }

    public static UiTransform translated(double x, double y) {
        return new UiTransform(x, y, 1);
    }

    public static UiTransform scaled(double scale) {
        return new UiTransform(0, 0, scale);
    }

    /** The move and scale already applied to a pose; rotations are not represented. */
    public static UiTransform of(PoseStack pose) {
        Matrix4f matrix = pose.last().pose();
        return new UiTransform(matrix.m30(), matrix.m31(), matrix.m00());
    }

    public boolean isIdentity() {
        return x == 0 && y == 0 && scale == 1;
    }

    public double toOuterX(double innerX) {
        return x + innerX * scale;
    }

    public double toOuterY(double innerY) {
        return y + innerY * scale;
    }

    public double toInnerX(double outerX) {
        return (outerX - x) / scale;
    }

    public double toInnerY(double outerY) {
        return (outerY - y) / scale;
    }

    /** The rectangle seen from outside, each edge rounded to the nearest unit. */
    public Bounds toOuter(Bounds inner) {
        return edges(toOuterX(inner.x()), toOuterY(inner.y()), toOuterX(inner.right()), toOuterY(inner.bottom()));
    }

    /** The rectangle seen from inside, each edge rounded to the nearest unit. */
    public Bounds toInner(Bounds outer) {
        return edges(toInnerX(outer.x()), toInnerY(outer.y()), toInnerX(outer.right()), toInnerY(outer.bottom()));
    }

    private static Bounds edges(double left, double top, double right, double bottom) {
        int x = (int) Math.round(left);
        int y = (int) Math.round(top);
        return new Bounds(x, y, (int) Math.round(right) - x, (int) Math.round(bottom) - y);
    }

    /** This transform seen through another one around it: applying the result equals applying both in turn. */
    public UiTransform within(UiTransform outer) {
        return new UiTransform(outer.toOuterX(x), outer.toOuterY(y), scale * outer.scale);
    }

    /** Changes the scale while the content under an outer point, usually the pointer, stays there. */
    public UiTransform zoomedTo(double newScale, double outerX, double outerY) {
        return new UiTransform(outerX - toInnerX(outerX) * newScale, outerY - toInnerY(outerY) * newScale, newScale);
    }

    /** Applies this transform to a pose the caller has pushed. Depth scales too, so lit items keep their shading. */
    public void applyTo(PoseStack pose) {
        pose.translate(x, y, 0);
        pose.scale((float) scale, (float) scale, (float) scale);
    }
}
