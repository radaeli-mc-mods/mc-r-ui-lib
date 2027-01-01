package com.radaeli.ruilib.client.animation;

import org.jetbrains.annotations.ApiStatus;

/**
 * The time to play animations in the world with: blocks, held items and cameras. It counts game ticks (20 a second)
 * on this client only, moves once per frame, never goes back and stands still while the game is paused.
 *
 * <p>Do not animate with {@code level.getGameTime() + partialTick}. The server sets that time again every second, so
 * it jumps or runs backwards whenever the two disagree, and whatever it moves jumps with it.
 *
 * <p>The value means nothing by itself and differs between clients: keep it only to measure how long ago something
 * happened here. Use the game time for anything that must agree with the server. Render thread only.
 */
public final class AnimationClock {
    public static final double TICKS_PER_SECOND = 20;
    /** The most one frame advances, in ticks: after a stall an animation goes on from where it was. */
    static final double MAX_FRAME_TICKS = 2;

    private static final AnimationClock GAME = new AnimationClock();

    private double ticks;
    private long lastFrame;
    private boolean started;

    AnimationClock() {
    }

    /** The time of the frame being drawn, in ticks. Every call in one frame gives the same value. */
    public static double ticks() {
        return GAME.ticks;
    }

    /** Called by the library at the start of each frame. */
    @ApiStatus.Internal
    public static void frame(long nanos, boolean paused) {
        GAME.advance(nanos, paused);
    }

    double advance(long nanos, boolean paused) {
        if (started && !paused) {
            double passed = (nanos - lastFrame) * TICKS_PER_SECOND / 1_000_000_000.0;
            ticks += Math.max(0, Math.min(MAX_FRAME_TICKS, passed));
        }
        started = true;
        lastFrame = nanos;
        return ticks;
    }
}
