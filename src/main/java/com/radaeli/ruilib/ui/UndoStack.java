package com.radaeli.ruilib.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Steps back and forward through states of something. It keeps the states themselves, so they must not
 * change after they are handed over.
 *
 * <pre>{@code
 * undo.record(state);          // before each change
 * state = change(state);
 * state = undo.undo(state);    // only when canUndo()
 * }</pre>
 */
public final class UndoStack<S> {
    public static final int DEFAULT_LIMIT = 100;
    /** Changes of the same group closer than this are one step. */
    private static final long MERGE_MILLIS = 800;

    private final int limit;
    private final LongSupplier clock;
    private final Deque<S> past = new ArrayDeque<>();
    private final Deque<S> future = new ArrayDeque<>();
    private Object lastGroup;
    private long lastAt;

    public UndoStack() { this(DEFAULT_LIMIT); }

    /** Forgets the oldest step when there are more than this. */
    public UndoStack(int limit) { this(limit, () -> System.nanoTime() / 1_000_000); }

    UndoStack(int limit, LongSupplier clock) {
        if (limit < 1) throw new IllegalArgumentException("limit must be positive");
        this.limit = limit;
        this.clock = clock;
    }

    /** Call before a change, with the state it starts from. */
    public void record(S before) { record(before, null); }

    /**
     * Call before a change. Changes in quick succession with an equal group, such as the presses of an
     * arrow, are undone together. A null group always makes a step of its own.
     */
    public void record(S before, Object group) {
        Objects.requireNonNull(before, "before");
        long now = clock.getAsLong();
        boolean merged = group != null && group.equals(lastGroup) && now - lastAt <= MERGE_MILLIS && !past.isEmpty();
        lastGroup = group;
        lastAt = now;
        future.clear();
        if (merged) return;
        past.push(before);
        if (past.size() > limit) past.removeLast();
    }

    public boolean canUndo() { return !past.isEmpty(); }

    public boolean canRedo() { return !future.isEmpty(); }

    /** The state before the last change. Takes the state now, for {@link #redo}. */
    public S undo(S now) { return step(past, future, now); }

    /** The state before the last undo. */
    public S redo(S now) { return step(future, past, now); }

    private S step(Deque<S> from, Deque<S> to, S now) {
        if (from.isEmpty()) throw new IllegalStateException("Nothing to go to");
        lastGroup = null;
        to.push(Objects.requireNonNull(now, "now"));
        return from.pop();
    }

    public void clear() {
        past.clear();
        future.clear();
        lastGroup = null;
    }
}
