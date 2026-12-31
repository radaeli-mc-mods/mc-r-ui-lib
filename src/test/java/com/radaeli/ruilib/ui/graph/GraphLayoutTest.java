package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;
import net.minecraft.network.chat.Component;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

public class GraphLayoutTest {
    private static final PinType RUN = new PinType("run", PinShape.ARROW, -1, true);
    private static final PinType NUMBER = new PinType("number", PinShape.CIRCLE, -1, false);

    private static GraphPin pin(String id, PinType type) { return new GraphPin(id, Component.literal(id), type); }

    /** Nodes that run have two ways out and two values in; sources only give a value, and math takes one too. */
    private static final class Graph implements GraphView {
        List<GraphNode> nodes = new ArrayList<>();
        List<GraphWire> wires = new ArrayList<>();
        List<GraphFrame> frames = new ArrayList<>();
        List<GraphNote> notes = new ArrayList<>();
        int next = 1;

        @Override public List<GraphNode> nodes() { return nodes; }
        @Override public List<GraphWire> wires() { return wires; }
        @Override public List<GraphFrame> frames() { return frames; }
        @Override public List<GraphNote> notes() { return notes; }
        @Override public long revision() { return 0; }
        @Override public Component refusal(PinRef from, PinRef to) { return null; }

        int trigger(int x, int y) { return add(GraphNode.at(next, x, y, 112).flowOut(pin("then", RUN)).row(GraphRow.output(pin("s2", RUN)))); }

        int step(int x, int y) {
            return add(GraphNode.at(next, x, y, 140).flowIn(pin("run", RUN)).flowOut(pin("then", RUN)).row(GraphRow.output(pin("s2", RUN)))
                    .row(GraphRow.input(pin("a", NUMBER))).row(GraphRow.input(pin("b", NUMBER))).row(GraphRow.output(pin("out", NUMBER))));
        }

        int math(int x, int y) { return add(GraphNode.at(next, x, y, 128).row(GraphRow.input(pin("a", NUMBER))).row(GraphRow.output(pin("out", NUMBER)))); }

        private int add(GraphNode.Builder node) {
            nodes.add(node.title(Component.literal("n" + next), Component.empty()).build());
            return next++;
        }

        int frame(int x, int y, int width, int height) {
            frames.add(new GraphFrame(next, x, y, width, height, Component.literal("f"), -1));
            return next++;
        }

        int note(int x, int y) {
            notes.add(new GraphNote(next, x, y, 96, 40, Component.literal("note"), -1));
            return next++;
        }

        Graph wire(int from, String out, int to, String in) {
            wires.add(new GraphWire(PinRef.output(from, out), PinRef.input(to, in)));
            return this;
        }

        Bounds at(int id) {
            for (GraphNode node : nodes) if (node.id() == id) return new NodeCard(node).bounds();
            for (GraphFrame frame : frames) if (frame.id() == id) return frame.bounds();
            for (GraphNote note : notes) if (note.id() == id) return note.bounds();
            throw new AssertionError(id);
        }

        Graph arranged(Integer... which) {
            GraphEdit.Arrange edit = GraphLayout.arrange(this, Set.of(which));
            Graph after = new Graph();
            after.next = next;
            after.wires = wires;
            for (GraphNode n : nodes) {
                GraphEdit.Position to = to(edit, n.id(), n.x(), n.y());
                after.nodes.add(new GraphNode(n.id(), to.x(), to.y(), n.width(), n.icon(), n.iconColor(), n.title(), n.subtitle(), n.flowIn(), n.flowOut(), n.rows(), n.status(), n.footer(), n.state()));
            }
            for (GraphNote n : notes) {
                GraphEdit.Position to = to(edit, n.id(), n.x(), n.y());
                after.notes.add(new GraphNote(n.id(), to.x(), to.y(), n.width(), n.height(), n.text(), n.color()));
            }
            for (GraphFrame f : frames) {
                GraphEdit.Position to = to(edit, f.id(), f.x(), f.y());
                GraphEdit.Resize size = edit.sizes().stream().filter(each -> each.id() == f.id()).findFirst().orElse(new GraphEdit.Resize(f.id(), f.width(), f.height()));
                after.frames.add(new GraphFrame(f.id(), to.x(), to.y(), size.width(), size.height(), f.title(), f.color()));
            }
            return after;
        }

        private static GraphEdit.Position to(GraphEdit.Arrange edit, int id, int x, int y) {
            return edit.positions().stream().filter(each -> each.id() == id).findFirst().orElse(new GraphEdit.Position(id, x, y));
        }

        void check(String what) {
            List<Integer> solid = new ArrayList<>();
            nodes.forEach(node -> solid.add(node.id()));
            notes.forEach(note -> solid.add(note.id()));
            for (int a : solid) for (int b : solid) if (a < b) assertFalse(what + ": " + a + " over " + b, GraphLayout.overlap(at(a), at(b)));
            for (int id : solid) assertTrue(what, at(id).x() % 8 == 0 && at(id).y() % 8 == 0);
        }

        double[] ends(GraphWire wire) {
            NodeCard from = new NodeCard(nodes.stream().filter(n -> n.id() == wire.from().node()).findFirst().orElseThrow());
            NodeCard to = new NodeCard(nodes.stream().filter(n -> n.id() == wire.to().node()).findFirst().orElseThrow());
            return new double[]{from.pinCenter(wire.from())[0], from.pinCenter(wire.from())[1], to.pinCenter(wire.to())[0], to.pinCenter(wire.to())[1]};
        }

        /** What is inside each frame. */
        String insides() {
            StringBuilder all = new StringBuilder();
            for (GraphFrame frame : frames) {
                all.append(frame.id()).append(':');
                for (int id = 1; id < next; id++) if (id != frame.id() && frame.bounds().contains(at(id).x(), at(id).y())) all.append(id).append(' ');
            }
            return all.toString();
        }
    }

    @Test public void orderGoesRightAndReadingsGoBelow() {
        Graph graph = new Graph();
        int two = graph.step(0, 0), tank = graph.math(700, 0), one = graph.step(400, 300), start = graph.trigger(800, 500), scale = graph.math(16, 24);
        graph.wire(start, "then", one, "run").wire(one, "then", two, "run").wire(tank, "out", scale, "a").wire(scale, "out", one, "a");
        Graph after = graph.arranged();
        after.check("line");
        for (GraphWire wire : after.wires) assertTrue(wire.toString(), after.ends(wire)[0] < after.ends(wire)[2]);
        assertEquals(after.at(start).y(), after.at(one).y());
        assertEquals(after.at(one).y(), after.at(two).y());
        assertTrue("clear of the line", after.at(scale).y() >= after.at(start).y() + 28);
        assertEquals("the corner stays", 0, Math.min(after.at(start).x(), after.at(tank).x()));
        assertEquals(0, after.at(start).y());
    }

    @Test public void branchesGoBelowEachOtherWithTheirReadings() {
        Graph graph = new Graph();
        int start = graph.trigger(0, 0), b = graph.step(200, 0), a = graph.step(200, 300), forB = graph.math(0, 300), forA = graph.math(0, 100);
        graph.wire(start, "then", a, "run").wire(start, "s2", b, "run").wire(forA, "out", a, "a").wire(forB, "out", b, "a");
        Graph after = graph.arranged();
        after.check("branches");
        assertTrue("the second way out goes below the reading of the first", after.at(b).y() >= after.at(forA).bottom());
        assertTrue(after.at(forB).y() >= after.at(b).y());
    }

    @Test public void readingsOfOneNodeDoNotCross() {
        Graph graph = new Graph();
        int step = graph.step(400, 0), low = graph.math(0, 0), high = graph.math(0, 200);
        graph.wire(high, "out", step, "a").wire(low, "out", step, "b");
        Graph after = graph.arranged();
        after.check("readings");
        assertTrue(after.at(high).y() < after.at(low).y());
    }

    @Test public void framesKeepWhatIsInside() {
        Graph graph = new Graph();
        int start = graph.trigger(0, 0), frame = graph.frame(200, 0, 700, 400), a = graph.step(216, 200), b = graph.step(400, 216), out = graph.step(1000, 0);
        int inner = graph.frame(600, 200, 200, 150), deep = graph.math(616, 216), note = graph.note(400, 320), empty = graph.frame(1200, 600, 160, 80);
        graph.wire(start, "then", a, "run").wire(a, "then", b, "run").wire(b, "then", out, "run").wire(deep, "out", b, "a");
        Graph after = graph.arranged();
        after.check("frames");
        assertEquals(graph.insides(), after.insides());
        assertEquals(160, after.at(empty).width());
        assertTrue(after.at(frame).right() > after.at(inner).right() && after.at(frame).bottom() > after.at(note).bottom());
        assertTrue(after.at(out).x() > after.at(frame).right());
    }

    @Test public void onlyTheSelectionMoves() {
        Graph graph = new Graph();
        int a = graph.step(400, 80), b = graph.step(80, 400), other = graph.math(1000, 1000);
        int frame = graph.frame(2000, 0, 200, 150), c = graph.step(2016, 32), d = graph.step(2032, 48);
        graph.wire(a, "then", b, "run").wire(c, "then", d, "run").wire(other, "out", a, "a");
        Graph after = graph.arranged(a, b, c, d);
        assertEquals(graph.at(other), after.at(other));
        assertEquals(new Bounds(80, 80, 140, graph.at(a).height()), after.at(a));
        assertTrue(after.at(b).x() > after.at(a).right());
        assertEquals(2000, after.at(frame).x());
        assertTrue("the frame grows around them", after.at(frame).right() > after.at(d).right());
    }

    @Test public void anyGraphComesOutTidy() {
        for (int seed = 0; seed < 400; seed++) {
            Random random = new Random(seed);
            Graph graph = new Graph();
            int size = 2 + random.nextInt(24);
            List<Integer> run = new ArrayList<>(), data = new ArrayList<>();
            Set<PinRef> used = new java.util.HashSet<>();
            for (int i = 0; i < size; i++) {
                int x = random.nextInt(200) * 8, y = random.nextInt(120) * 8;
                int kind = random.nextInt(5);
                int id = kind == 0 ? graph.trigger(x, y) : kind < 3 ? graph.step(x, y) : graph.math(x, y);
                if (kind == 1 || kind == 2) {
                    if (!run.isEmpty() && random.nextInt(5) > 0) {
                        int from = run.get(random.nextInt(run.size()));
                        String out = random.nextBoolean() ? "then" : "s2";
                        if (used.add(PinRef.output(from, out))) graph.wire(from, out, id, "run");
                    }
                    if (!data.isEmpty() && random.nextBoolean()) graph.wire(data.get(random.nextInt(data.size())), "out", id, "a");
                    if (!data.isEmpty() && random.nextBoolean()) graph.wire(data.get(random.nextInt(data.size())), "out", id, "b");
                    if (random.nextInt(3) == 0) data.add(id);
                } else if (kind > 2) {
                    if (!data.isEmpty() && random.nextBoolean()) graph.wire(data.get(random.nextInt(data.size())), "out", id, "a");
                    data.add(id);
                }
                if (kind < 3) run.add(id);
            }
            boolean framed = seed % 2 == 0;
            if (framed) for (int i = 0; i < 3; i++) graph.frame(random.nextInt(100) * 8, random.nextInt(60) * 8, 200 + random.nextInt(600), 100 + random.nextInt(400));
            // Without notes a second time must change nothing; a note may find itself closer to another node.
            boolean noted = seed % 4 < 2;
            if (noted) for (int i = 0; i < 2; i++) graph.note(random.nextInt(200) * 8, random.nextInt(120) * 8);
            Graph after = graph.arranged();
            after.check("seed " + seed);
            if (!framed) {
                for (GraphWire wire : after.wires) assertTrue("seed " + seed + " " + wire, after.ends(wire)[0] < after.ends(wire)[2]);
                if (!noted) assertTrue("seed " + seed + " twice", GraphLayout.arrange(after, Set.of()).isEmpty());
            }
        }
    }
}
