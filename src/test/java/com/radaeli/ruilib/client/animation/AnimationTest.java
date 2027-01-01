package com.radaeli.ruilib.client.animation;

import org.junit.Test;
import static org.junit.Assert.*;

public class AnimationTest {
    private static final double EPS = 1e-9;
    private static final long MILLI = 1_000_000L;

    @Test public void clockCountsTicksAndNeverGoesBack() {
        var clock = new AnimationClock();
        assertEquals(0, clock.advance(-5_000 * MILLI, false), 0);
        assertEquals(1, clock.advance(-4_950 * MILLI, false), EPS);
        assertEquals(1, clock.advance(-4_990 * MILLI, false), EPS);
        assertEquals(1.5, clock.advance(-4_965 * MILLI, false), EPS);
    }

    @Test public void clockStandsStillWhilePausedAndDoesNotCatchUp() {
        var clock = new AnimationClock();
        clock.advance(0, false);
        assertEquals(0, clock.advance(50 * MILLI, true), 0);
        assertEquals(0, clock.advance(60_000 * MILLI, true), 0);
        assertEquals(0.5, clock.advance(60_025 * MILLI, false), EPS);
    }

    @Test public void stallDoesNotSkipTheAnimation() {
        var clock = new AnimationClock();
        clock.advance(0, false);
        assertEquals(AnimationClock.MAX_FRAME_TICKS, clock.advance(7_000 * MILLI, false), EPS);
    }

    @Test public void moveEasesFromRestToRest() {
        var value = new AnimatedValue(10);
        assertEquals(5, value.follow(5, 0), 0);
        assertEquals(5, value.follow(25, 1), EPS);
        assertEquals(15, value.follow(25, 6), EPS);
        assertTrue(value.moving(6));
        assertEquals(25, value.follow(25, 11), 0);
        assertFalse(value.moving(11));
        assertTrue(value.at(1.1) - 5 < 0.1);
    }

    @Test public void valueOutOfSightIsFoundAtItsTarget() {
        var value = new AnimatedValue(10);
        value.follow(0, 0);
        assertEquals(30, value.follow(30, 10.5), 0);
        assertFalse(value.moving(10.5));
    }

    @Test public void newTargetKeepsPlaceAndSpeedAndNeverPassesIt() {
        for (double at = 0.5; at < 10; at += 0.5) {
            for (double next : new double[]{-40, 0, 3, 31, 60, 61, 90}) {
                var value = new AnimatedValue(10);
                value.place(0);
                value.moveTo(60, 0);
                double shown = value.at(at);
                double speed = (value.at(at) - value.at(at - 1e-5)) / 1e-5;
                value.moveTo(next, at);
                assertEquals(shown, value.at(at), EPS);
                double gap = next - shown;
                double speedAfter = (value.at(at + 1e-5) - shown) / 1e-5;
                double expected = gap <= 0 ? 0 : Math.min(speed, 3 * gap / 10);
                assertEquals(expected, speedAfter, 1e-2);
                double last = shown;
                for (double now = at; now <= at + 11; now += 0.05) {
                    double v = value.at(now);
                    assertTrue("turned back", (v - last) * Math.signum(gap) >= -EPS);
                    assertTrue("passed the target", (next - v) * Math.signum(gap) >= -EPS);
                    last = v;
                }
                assertEquals(next, last, 0);
            }
        }
    }

    @Test public void targetThatChangesEveryTickIsFollowedEvenly() {
        var value = new AnimatedValue(10);
        value.follow(0, 0);
        double last = 0;
        for (int frame = 1; frame <= 180; frame++) {
            double now = frame / 3.0;
            double v = value.follow(Math.floor(now), now);
            double step = v - last;
            assertTrue(step >= 0 && step < 0.6);
            if (now > 30) assertEquals(1 / 3.0, step, 0.06);
            last = v;
        }
        assertTrue(60 - last < 10);
    }

    @Test public void valuesWithOneStartMoveTogether() {
        var first = new AnimatedValue(10);
        var second = new AnimatedValue(10);
        first.follow(0, 0);
        second.follow(0, 0);
        first.follow(60, 1, 1);
        second.follow(0, 1);
        assertEquals(first.follow(60, 1, 1.4), second.follow(60, 1, 1.4), 0);
    }

    @Test public void durationMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new AnimatedValue(0));
        assertThrows(IllegalArgumentException.class, () -> new AnimatedValue(Double.NaN));
    }
}
