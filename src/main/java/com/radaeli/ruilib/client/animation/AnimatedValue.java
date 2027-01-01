package com.radaeli.ruilib.client.animation;

/**
 * A number that eases to its target instead of jumping to it, such as an angle or an offset. A move starts and ends at
 * rest. A new target in the middle of a move starts from the value shown, at the speed it already has when it goes the
 * same way, so a target that changes often is followed smoothly. The value never passes its target.
 *
 * <p>Times are ticks of {@link AnimationClock}. Keep one per animated thing, for example in a {@code WeakHashMap} by
 * block entity, and call {@link #follow(double, double)} each time it is drawn. Not thread safe.
 */
public final class AnimatedValue {
    private final double duration;
    private double from;
    private double target;
    /** The speed the move starts at, in units per move. */
    private double push;
    private double startedAt = Double.NEGATIVE_INFINITY;
    private double followedAt = Double.NEGATIVE_INFINITY;

    /** @param duration how long a move takes, in ticks */
    public AnimatedValue(double duration) {
        if (!(duration > 0) || Double.isInfinite(duration)) {
            throw new IllegalArgumentException("Duration must be positive and finite");
        }
        this.duration = duration;
    }

    /**
     * The value to draw at {@code now}, on its way to {@code target}. The first call, and one after the value was not
     * followed for longer than a move takes, finds it already there: nothing plays late when it comes into view.
     */
    public double follow(double target, double now) {
        return follow(target, now, now);
    }

    /**
     * Like {@link #follow(double, double)}, for a move that began at {@code startedAt}, a little before {@code now}.
     * Values given the same start move as one, even when their targets arrived in different frames.
     */
    public double follow(double target, double startedAt, double now) {
        if (now - followedAt > duration) {
            place(target);
        } else if (target != this.target) {
            moveTo(target, startedAt);
        }
        followedAt = now;
        return at(now);
    }

    /** Starts a move to {@code target} at {@code now}, from the value shown then. */
    public void moveTo(double target, double now) {
        double shown = at(now);
        double speed = speed(now);
        double gap = target - shown;
        from = shown;
        this.target = target;
        startedAt = now;
        // Up to three times the gap the curve does not pass its target; going the other way it starts from rest.
        push = speed * gap <= 0 ? 0 : Math.copySign(Math.min(Math.abs(speed), 3 * Math.abs(gap)), gap);
    }

    /** Puts the value at {@code target} at once. */
    public void place(double target) {
        from = target;
        this.target = target;
        push = 0;
        startedAt = Double.NEGATIVE_INFINITY;
    }

    public double target() {
        return target;
    }

    public boolean moving(double now) {
        return from != target && now - startedAt < duration;
    }

    /** The value at {@code now}. */
    public double at(double now) {
        double t = progress(now);
        if (t >= 1) return target;
        return from + (target - from) * t * t * (3 - 2 * t) + push * t * (1 - t) * (1 - t);
    }

    private double speed(double now) {
        double t = progress(now);
        if (t >= 1) return 0;
        return (target - from) * 6 * t * (1 - t) + push * (1 - t) * (1 - 3 * t);
    }

    private double progress(double now) {
        return Math.max(0, Math.min(1, (now - startedAt) / duration));
    }
}
