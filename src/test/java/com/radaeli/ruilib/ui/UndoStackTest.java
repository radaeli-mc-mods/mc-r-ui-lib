package com.radaeli.ruilib.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class UndoStackTest {
    private long now;
    private final UndoStack<Integer> undo = new UndoStack<>(3, () -> now);
    private int state;

    private void to(int next, Object group) {
        undo.record(state, group);
        state = next;
    }

    @Test public void goesBackAndForward() {
        to(1, null);
        to(2, null);
        state = undo.undo(state);
        assertEquals(1, state);
        state = undo.undo(state);
        assertEquals(0, state);
        assertFalse(undo.canUndo());
        state = undo.redo(state);
        state = undo.redo(state);
        assertEquals(2, state);
        assertFalse(undo.canRedo());
    }

    @Test public void aChangeForgetsWhatWasUndone() {
        to(1, null);
        state = undo.undo(state);
        to(5, null);
        assertFalse(undo.canRedo());
    }

    @Test public void keepsOnlySoMany() {
        for (int i = 1; i <= 10; i++) to(i, null);
        while (undo.canUndo()) state = undo.undo(state);
        assertEquals(7, state);
    }

    @Test public void joinsQuickChangesOfAGroup() {
        to(1, "a");
        now += 500;
        to(2, "a");
        now += 500;
        to(3, "a");
        assertEquals(0, (int) undo.undo(state));
        undo.clear();
        to(4, "a");
        now += 5000;
        to(5, "a");
        to(6, "b");
        assertEquals(5, (int) undo.undo(state));
        assertEquals(4, (int) undo.undo(5));
    }

    @Test public void aChangeAfterAnUndoIsAStep() {
        to(1, "a");
        state = undo.undo(state);
        to(2, "a");
        assertTrue(undo.canUndo());
        assertEquals(0, (int) undo.undo(state));
    }
}
