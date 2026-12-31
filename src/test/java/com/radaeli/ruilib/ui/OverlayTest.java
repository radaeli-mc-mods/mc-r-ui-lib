package com.radaeli.ruilib.ui;

import com.radaeli.ruilib.ui.UiPlacement.Side;
import net.minecraft.client.gui.Font;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class OverlayTest {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 240;

    private static final class Plate extends UiOverlay {
        private final Bounds at;

        Plate(Bounds at) {
            this.at = at;
            layoutInScreen(null, null, WIDTH, HEIGHT);
        }

        @Override protected Bounds place(Font font, UiTheme theme, int width, int height) { return at; }
        @Override protected UiSize measureIntrinsic(Font font, UiTheme theme, int width, int height) { return new UiSize(0, 0); }
    }

    private static Bounds beside(Bounds anchor, int width, int height, Side side, Alignment alignment) {
        return UiPlacement.beside(anchor, new UiSize(width, height), side, alignment, 2, WIDTH, HEIGHT);
    }

    @Test public void opensOnTheWantedSide() {
        Bounds anchor = new Bounds(100, 100, 40, 20);
        assertEquals(new Bounds(100, 122, 80, 50), beside(anchor, 80, 50, Side.BOTTOM, Alignment.START));
        assertEquals(new Bounds(80, 48, 80, 50), beside(anchor, 80, 50, Side.TOP, Alignment.CENTER));
        assertEquals(new Bounds(142, 70, 80, 50), beside(anchor, 80, 50, Side.RIGHT, Alignment.END));
        assertEquals(new Bounds(18, 100, 80, 50), beside(anchor, 80, 50, Side.LEFT, Alignment.START));
    }

    @Test public void turnsWhereTheScreenEnds() {
        assertEquals("above", 148, beside(new Bounds(100, 200, 40, 20), 80, 50, Side.BOTTOM, Alignment.START).y());
        assertEquals("left", 178, beside(new Bounds(260, 100, 40, 20), 80, 50, Side.RIGHT, Alignment.START).x());
        assertEquals("slides back in", WIDTH - 4 - 80, beside(new Bounds(280, 20, 40, 20), 80, 50, Side.BOTTOM, Alignment.START).x());
        // Neither above nor below: beside it.
        Bounds tall = beside(new Bounds(20, 110, 40, 20), 80, 200, Side.BOTTOM, Alignment.START);
        assertEquals(62, tall.x());
    }

    @Test public void neverCoversTheAnchorNorLeavesTheScreen() {
        Bounds screen = new Bounds(0, 0, WIDTH, HEIGHT);
        for (Side side : Side.values()) for (int x = 0; x <= 280; x += 20) for (int y = 0; y <= 220; y += 20) {
            for (int size : new int[]{30, 120, 400}) {
                Bounds anchor = new Bounds(x, y, 40, 20);
                Bounds placed = beside(anchor, size, size, side, Alignment.START);
                assertTrue(placed.x() >= 0 && placed.y() >= 0 && placed.right() <= screen.right() && placed.bottom() <= screen.bottom());
                assertFalse(side + " " + anchor + " " + placed, placed.x() < anchor.right() && placed.right() > anchor.x()
                        && placed.y() < anchor.bottom() && placed.bottom() > anchor.y());
            }
        }
    }

    @Test public void menusOpenTowardsTheRoom() {
        UiSize size = new UiSize(100, 60);
        assertEquals(new Bounds(50, 40, 100, 60), UiPlacement.atPoint(50.7, 40.2, size, WIDTH, HEIGHT));
        assertEquals(new Bounds(200, 170, 100, 60), UiPlacement.atPoint(300, 230, size, WIDTH, HEIGHT));
        assertEquals(new Bounds(4, 4, 312, 232), UiPlacement.atPoint(150, 100, new UiSize(900, 900), WIDTH, HEIGHT));
    }

    @Test public void theTopmostOverlayTakesThePoint() {
        OverlayStack stack = new OverlayStack();
        Plate low = new Plate(new Bounds(0, 0, 100, 100));
        Plate high = new Plate(new Bounds(50, 50, 100, 100));
        stack.push(low);
        stack.push(high);
        assertSame(high, stack.at(60, 60));
        assertSame(low, stack.at(10, 10));
        assertNull(stack.at(200, 200));
        assertSame(high, stack.top());
    }

    @Test public void closingTakesWhatIsAboveWithIt() {
        OverlayStack stack = new OverlayStack();
        Plate one = new Plate(Bounds.EMPTY), two = new Plate(Bounds.EMPTY), three = new Plate(Bounds.EMPTY);
        for (Plate plate : List.of(one, two, three)) stack.push(plate);
        assertEquals(List.of(three, two), stack.removeFrom(two));
        assertEquals(List.of(one), stack.all());
        assertTrue(stack.removeFrom(two).isEmpty());
    }

    @Test public void anOutsideClickStopsAtAnOverlayThatStays() {
        OverlayStack stack = new OverlayStack();
        assertNull(stack.lowestDismissable());
        Plate one = new Plate(Bounds.EMPTY), two = new Plate(Bounds.EMPTY), three = new Plate(Bounds.EMPTY);
        for (Plate plate : List.of(one, two, three)) stack.push(plate);
        assertSame(one, stack.lowestDismissable());
        one.setCloseOnOutsideClick(false);
        assertSame(two, stack.lowestDismissable());
        three.setCloseOnOutsideClick(false);
        assertNull(stack.lowestDismissable());
    }
}
