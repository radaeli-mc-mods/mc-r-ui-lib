package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class GraphModelTest {
    private static final PinType RUN = new PinType("run", PinShape.ARROW, -1, true);
    private static final PinType NUMBER = new PinType("number", PinShape.CIRCLE, -1, false);

    @Test public void zoomsCoverWholePixels() {
        for (int scale = 1; scale <= 6; scale++) {
            double[] all = ZoomSteps.of(scale);
            double least = all[ZoomSteps.readable(all, scale)];
            assertTrue("readable at " + scale, scale == 1 ? least == 1 : least * scale >= 2 && least <= 1);
        }
        assertArrayEquals(new double[]{0.25, 0.5, 1, 1.5, 2}, ZoomSteps.of(2), 1e-9);
        assertArrayEquals(new double[]{0.25, 0.5, 1, 1.5, 2}, ZoomSteps.of(4), 1e-9);
        assertArrayEquals(new double[]{0.5, 1, 2}, ZoomSteps.of(1), 1e-9);
        for (int pixels = 1; pixels <= 8; pixels++) {
            double[] steps = ZoomSteps.of(pixels);
            boolean normal = false;
            for (int i = 0; i < steps.length; i++) {
                double covered = steps[i] * pixels;
                assertTrue(covered == 0.5 && i == 0 || Math.abs(covered - Math.rint(covered)) < 1e-9);
                if (i > 0) assertTrue(steps[i] > steps[i - 1]);
                normal |= steps[i] == 1;
                assertEquals(i, ZoomSteps.nearest(steps, steps[i]));
            }
            assertTrue(normal);
        }
    }

    @Test
    public void aTextFieldKeepsItsTextThroughTheOtherSettings() {
        GraphField field = GraphField.text("name", Component.literal("Main"), "Main", 24).withClear();
        assertEquals("Main", field.text());
        assertEquals(24, field.maxLength());
        assertNull(GraphField.number("n", Component.literal("1"), 1.0, 0, 2).text());
    }

    @Test public void numbersAreReadAsTyped() {
        GraphField field = GraphField.number("n", Component.literal("1"), 1.0, -10, 50);
        assertEquals(Double.valueOf(12.5), field.parse(" 12,5 "));
        assertEquals(Double.valueOf(-3), field.parse("\u22123"));
        assertEquals(Double.valueOf(50), field.parse("900"));
        assertNull(field.parse("abc"));
        assertNull(field.parse(""));
        assertNull(field.parse("NaN"));
    }

    private static GraphNode node(int x) {
        return GraphNode.at(1, x, 0, 100).title(Component.literal("Node"), Component.empty())
                .flowIn(new GraphPin("run", Component.empty(), RUN)).flowOut(new GraphPin("then", Component.empty(), RUN))
                .row(GraphRow.input(new GraphPin("value", Component.literal("Value"), NUMBER)))
                .row(GraphRow.output(new GraphPin("value", Component.literal("Value"), NUMBER))).build();
    }

    @Test public void sidesMayShareAPinId() {
        GraphNode node = node(0);
        assertEquals(List.of("run", "value"), node.pins(false).stream().map(GraphPin::id).toList());
        assertEquals(List.of("then", "value"), node.pins(true).stream().map(GraphPin::id).toList());
        NodeCard card = new NodeCard(node);
        assertArrayEquals(new double[]{0.5, 12.5}, card.pinCenter(PinRef.input(1, "run")), 0);
        assertArrayEquals(new double[]{0.5, 32.5}, card.pinCenter(PinRef.input(1, "value")), 0);
        assertArrayEquals(new double[]{99.5, 45.5}, card.pinCenter(PinRef.output(1, "value")), 0);
        assertNull(card.pinCenter(PinRef.output(1, "run")));
        assertEquals(26 + 2 * 13 + 4, card.height());
    }

    @Test public void equalContentIsNotMeasuredAgain() {
        assertEquals(node(0), node(0));
        assertNotEquals(node(0), node(8));
        NodeCard card = new NodeCard(node(0));
        GraphNode first = card.node;
        card.x = 40;
        card.show(node(0));
        assertSame(first, card.node);
        // What was dragged goes back to where the graph has it.
        assertEquals(0, card.x);
    }

    @Test(expected = IllegalArgumentException.class) public void wiresOnlyGoFromOutputToInput() {
        new GraphWire(PinRef.input(1, "a"), PinRef.output(2, "b"));
    }
}
