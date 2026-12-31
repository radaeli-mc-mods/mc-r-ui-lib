package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.Bounds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds a tidy place for the nodes of a graph. What runs goes from left to right in its order, each branch
 * below the one before it; what gives a value goes under that line, at the left of what uses it. Frames keep
 * what is inside them, and take the size that needs. Notes stay beside the node they were closest to.
 */
public final class GraphLayout {
    private static final int SNAP = NodeCanvas.SNAP;
    private static final int COLUMN_GAP = 40;
    private static final int ROW_GAP = 16;
    private static final int BRANCH_GAP = 24;
    private static final int PART_GAP = 48;
    private static final int PAD = 16;
    /** Leaves room for the button of the next step. */
    private static final int PAD_RIGHT = 32;
    private static final int TITLE = 16;
    /** How far a note may be from its node. */
    private static final int NOTE_REACH = 24;

    private record Edge(Box from, double fromY, Box to, double toY, boolean flow) {
    }

    /** Where something ended up, from the corner of the box that holds it. */
    private record Part(int id, int x, int y, int width, int height, boolean frame) {
    }

    /** A node, a note, or a frame with everything inside. */
    private static final class Box {
        final int id;
        final boolean note;
        final Bounds before;
        final int width;
        final int height;
        final List<Part> parts;
        /** From the top of the box to each of the pins inside. */
        final Map<PinRef, Double> pins = new HashMap<>();
        final List<Edge> in = new ArrayList<>();
        final List<Edge> out = new ArrayList<>();
        int x;
        int y;
        int column;
        int lane = -1;
        boolean runs;
        boolean anchored;

        Box(int id, boolean note, Bounds before, int width, int height, List<Part> parts) {
            this.id = id;
            this.note = note;
            this.before = before;
            this.width = width;
            this.height = height;
            this.parts = parts;
        }

        Bounds bounds() { return new Bounds(x, y, width, height); }
    }

    private final Map<Integer, NodeCard> cards = new LinkedHashMap<>();
    private final Map<Integer, GraphFrame> frames = new LinkedHashMap<>();
    private final Map<Integer, GraphNote> notes = new LinkedHashMap<>();
    /** The closest frame around each thing. */
    private final Map<Integer, Integer> parents = new HashMap<>();
    private final Collection<GraphWire> wires;

    private GraphLayout(GraphView graph) {
        for (GraphNode node : graph.nodes()) cards.put(node.id(), new NodeCard(node));
        for (GraphFrame frame : graph.frames()) frames.put(frame.id(), frame);
        for (GraphNote note : graph.notes()) notes.put(note.id(), note);
        wires = graph.wires();
        for (NodeCard card : cards.values()) parents.put(card.node.id(), frameAround(card.node.id(), card.x, card.y));
        for (GraphFrame frame : frames.values()) parents.put(frame.id(), frameAround(frame.id(), frame.x(), frame.y()));
        for (GraphNote note : notes.values()) parents.put(note.id(), frameAround(note.id(), note.x(), note.y()));
    }

    /**
     * New places for these nodes, frames and notes, or for the whole graph when there are none. The top left
     * corner of what is arranged stays where it is.
     */
    public static GraphEdit.Arrange arrange(GraphView graph, Set<Integer> which) {
        return new GraphLayout(graph).arrange(which);
    }

    private GraphEdit.Arrange arrange(Set<Integer> which) {
        Set<Integer> held = new LinkedHashSet<>(which);
        // Whatever is inside a chosen frame goes along with it.
        held.removeIf(id -> {
            for (Integer frame = parents.get(id); frame != null; frame = parents.get(frame)) if (which.contains(frame)) return true;
            return false;
        });
        if (held.isEmpty()) for (Map.Entry<Integer, Integer> each : parents.entrySet()) if (each.getValue() == null) held.add(each.getKey());
        Map<Integer, List<Integer>> groups = new LinkedHashMap<>();
        for (int id : parents.keySet().stream().sorted().toList()) {
            if (held.contains(id)) groups.computeIfAbsent(parents.get(id), key -> new ArrayList<>()).add(id);
        }
        Map<Integer, Bounds> placed = new LinkedHashMap<>();
        for (Map.Entry<Integer, List<Integer>> group : groups.entrySet()) {
            List<Box> boxes = boxes(group.getValue());
            int left = Integer.MAX_VALUE, top = left;
            for (Box box : boxes) {
                left = Math.min(left, box.before.x());
                top = Math.min(top, box.before.y());
            }
            place(boxes);
            for (Box box : boxes) for (Part part : box.parts) {
                placed.put(part.id(), new Bounds(NodeCanvas.snap(left) + box.x + part.x(), NodeCanvas.snap(top) + box.y + part.y(), part.width(), part.height()));
            }
            // A frame that stays grows when what is inside no longer fits.
            for (Integer id = group.getKey(); id != null; id = parents.get(id)) {
                Bounds frame = placed.getOrDefault(id, frames.get(id).bounds());
                int right = frame.right(), bottom = frame.bottom();
                for (Map.Entry<Integer, Bounds> each : placed.entrySet()) {
                    if (!id.equals(parents.get(each.getKey()))) continue;
                    right = Math.max(right, snapUp(each.getValue().right()) + PAD);
                    bottom = Math.max(bottom, snapUp(each.getValue().bottom()) + PAD);
                }
                if (right == frame.right() && bottom == frame.bottom()) break;
                placed.put(id, new Bounds(frame.x(), frame.y(), right - frame.x(), bottom - frame.y()));
            }
        }
        List<GraphEdit.Position> positions = new ArrayList<>();
        List<GraphEdit.Resize> sizes = new ArrayList<>();
        placed.forEach((id, at) -> {
            Bounds before = before(id);
            if (before.x() != at.x() || before.y() != at.y()) positions.add(new GraphEdit.Position(id, at.x(), at.y()));
            if (frames.containsKey(id) && (before.width() != at.width() || before.height() != at.height())) {
                sizes.add(new GraphEdit.Resize(id, at.width(), at.height()));
            }
        });
        return new GraphEdit.Arrange(positions, sizes);
    }

    private static int snapUp(double value) { return (int) Math.ceil(value / SNAP) * SNAP; }

    private Bounds before(int id) {
        if (cards.containsKey(id)) return cards.get(id).bounds();
        return frames.containsKey(id) ? frames.get(id).bounds() : notes.get(id).bounds();
    }

    /** The smallest frame around a corner. Of two in the same place, the one with the lower id is outside. */
    private Integer frameAround(int id, int x, int y) {
        GraphFrame self = frames.get(id);
        GraphFrame best = null;
        for (GraphFrame each : frames.values()) {
            if (each == self || !each.bounds().contains(x, y)) continue;
            if (self != null && !larger(each, self)) continue;
            if (best == null || larger(best, each)) best = each;
        }
        return best == null ? null : best.id();
    }

    private static boolean larger(GraphFrame one, GraphFrame other) {
        long area = (long) one.width() * one.height(), than = (long) other.width() * other.height();
        return area > than || area == than && one.id() < other.id();
    }

    // Boxes

    private List<Box> boxes(Collection<Integer> ids) {
        List<Box> boxes = new ArrayList<>();
        for (int id : ids) boxes.add(box(id));
        Map<PinRef, Box> owners = new HashMap<>();
        for (Box box : boxes) for (PinRef pin : box.pins.keySet()) owners.put(pin, box);
        for (GraphWire wire : wires) {
            Box from = owners.get(wire.from()), to = owners.get(wire.to());
            if (from == null || to == null || from == to) continue;
            boolean flow = cards.get(wire.from().node()).node.pin(wire.from().pin(), true).type().flow();
            Edge edge = new Edge(from, from.pins.get(wire.from()), to, to.pins.get(wire.to()), flow);
            from.out.add(edge);
            to.in.add(edge);
            if (flow) from.runs = to.runs = true;
        }
        // Without this the order in which the wires were made would show.
        for (Box box : boxes) {
            box.out.sort(Comparator.comparingDouble(Edge::fromY).thenComparing(edge -> edge.to().id));
            box.in.sort(Comparator.comparingDouble(Edge::toY).thenComparing(edge -> edge.from().id));
        }
        return boxes;
    }

    private Box box(int id) {
        NodeCard card = cards.get(id);
        if (card != null) {
            Box box = new Box(id, false, card.bounds(), card.width(), card.height(), List.of(new Part(id, 0, 0, card.width(), card.height(), false)));
            for (boolean output : new boolean[]{false, true}) {
                for (GraphPin pin : card.node.pins(output)) {
                    PinRef ref = new PinRef(id, pin.id(), output);
                    box.pins.put(ref, card.pinCenter(ref)[1] - card.y);
                }
            }
            return box;
        }
        GraphNote note = notes.get(id);
        if (note != null) return new Box(id, true, note.bounds(), note.width(), note.height(), List.of(new Part(id, 0, 0, note.width(), note.height(), false)));
        GraphFrame frame = frames.get(id);
        List<Integer> inside = parents.keySet().stream().filter(each -> Integer.valueOf(id).equals(parents.get(each))).sorted().toList();
        List<Box> boxes = boxes(inside);
        place(boxes);
        int right = 0, bottom = 0;
        for (Box each : boxes) {
            right = Math.max(right, each.x + each.width);
            bottom = Math.max(bottom, each.y + each.height);
        }
        int width = inside.isEmpty() ? frame.width() : Math.max(GraphFrame.MIN_WIDTH, snapUp(right) + PAD + PAD_RIGHT);
        int height = inside.isEmpty() ? frame.height() : Math.max(GraphFrame.MIN_HEIGHT, snapUp(bottom) + 2 * PAD);
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(id, 0, TITLE, width, height, true));
        Box box = new Box(id, false, new Bounds(frame.x(), frame.y() - TITLE, frame.width(), frame.height() + TITLE), width, height + TITLE, parts);
        for (Box each : boxes) {
            for (Part part : each.parts) {
                parts.add(new Part(part.id(), PAD + each.x + part.x(), TITLE + PAD + each.y + part.y(), part.width(), part.height(), part.frame()));
            }
            each.pins.forEach((pin, y) -> box.pins.put(pin, TITLE + PAD + each.y + y));
        }
        return box;
    }

    // Placing

    private static final Comparator<Box> READING = Comparator.<Box>comparingInt(box -> box.before.y()).thenComparingInt(box -> box.before.x()).thenComparingInt(box -> box.id);

    /** Gives every box its place, from zero to the right and down. */
    private static void place(List<Box> boxes) {
        List<Box> nodes = boxes.stream().filter(box -> !box.note).sorted(READING).toList();
        List<List<Box>> groups = new ArrayList<>();
        Set<Box> seen = new HashSet<>();
        for (Box each : nodes) {
            if (!seen.add(each)) continue;
            List<Box> group = new ArrayList<>(List.of(each));
            for (int i = 0; i < group.size(); i++) {
                for (Edge edge : group.get(i).out) if (seen.add(edge.to())) group.add(edge.to());
                for (Edge edge : group.get(i).in) if (seen.add(edge.from())) group.add(edge.from());
            }
            group.sort(READING);
            placeGroup(group);
            groups.add(group);
        }
        Map<Box, List<Box>> beside = new LinkedHashMap<>();
        for (Box note : boxes.stream().filter(box -> box.note).sorted(READING).toList()) {
            Box nearest = null;
            for (Box node : nodes) if (nearest == null || distance(note.before, node.before) < distance(note.before, nearest.before)) nearest = node;
            if (nearest == null) groups.add(new ArrayList<>(List.of(note)));
            else beside.computeIfAbsent(nearest, key -> new ArrayList<>()).add(note);
        }
        for (List<Box> group : groups) {
            for (Box node : List.copyOf(group)) for (Box note : beside.getOrDefault(node, List.of())) {
                note.x = node.x + near(note.before.x() - node.before.x(), note.width, node.width);
                note.y = node.y + near(note.before.y() - node.before.y(), note.height, node.height);
                while (group.stream().anyMatch(other -> overlap(note.bounds(), other.bounds()))) note.y += SNAP;
                group.add(note);
            }
        }
        groups.sort(Comparator.<List<Box>>comparingInt(group -> group.stream().mapToInt(box -> box.before.y()).min().orElse(0))
                .thenComparingInt(group -> group.stream().mapToInt(box -> box.before.x()).min().orElse(0)));
        pack(groups);
    }

    /** The same offset as before, but not farther than the reach of a note. */
    private static int near(int offset, int size, int other) {
        return snapUp(Math.max(-size - NOTE_REACH, Math.min(other + NOTE_REACH, offset)));
    }

    private static double distance(Bounds one, Bounds other) {
        int x = Math.max(0, Math.max(one.x() - other.right(), other.x() - one.right()));
        int y = Math.max(0, Math.max(one.y() - other.bottom(), other.y() - one.bottom()));
        return Math.hypot(x, y);
    }

    static boolean overlap(Bounds one, Bounds other) {
        return one.x() < other.right() && other.x() < one.right() && one.y() < other.bottom() && other.y() < one.bottom();
    }

    private static void placeGroup(List<Box> group) {
        columns(group);
        int lanes = lanes(group);
        // A trigger starts at the left of its branch, above everything the branch reads.
        for (Box box : group) {
            if (!box.runs || !box.in.isEmpty()) continue;
            for (Box other : group) if (other.lane == box.lane) box.column = Math.min(box.column, other.column);
        }
        int first = group.stream().mapToInt(box -> box.column).min().orElse(0);
        int last = group.stream().mapToInt(box -> box.column).max().orElse(0);
        int top = 0;
        for (int lane = 0; lane < lanes; lane++) {
            int now = lane;
            top = placeLane(group.stream().filter(box -> box.lane == now).toList(), first, last, top);
        }
        int x = 0;
        for (int column = first; column <= last; column++) {
            int width = 0;
            for (Box box : group) if (box.column == column) width = Math.max(width, box.width);
            if (width == 0) continue;
            for (Box box : group) if (box.column == column) box.x = snapUp(x);
            x = snapUp(x + width) + COLUMN_GAP;
        }
    }

    /** What runs goes after what it needs. A source of values that nothing ran before goes right beside its first use. */
    private static void columns(List<Box> group) {
        List<Box> order = order(group);
        Map<Box, Integer> rank = new HashMap<>();
        for (int i = 0; i < order.size(); i++) rank.put(order.get(i), i);
        for (Box box : order) {
            box.anchored = box.runs;
            for (Edge edge : box.in) {
                Box from = edge.from();
                if (rank.get(from) > rank.get(box) || !from.anchored) continue;
                box.anchored = true;
                box.column = Math.max(box.column, from.column + 1);
            }
        }
        for (int i = order.size() - 1; i >= 0; i--) {
            Box box = order.get(i);
            if (box.runs) continue;
            int use = Integer.MAX_VALUE;
            for (Edge edge : box.out) if (rank.get(edge.to()) > i) use = Math.min(use, edge.to().column);
            if (use != Integer.MAX_VALUE) box.column = box.anchored ? Math.max(box.column, use - 1) : use - 1;
        }
    }

    /** Each box after those that lead to it. A loop, which only frames can make, is cut where it closes. */
    private static List<Box> order(List<Box> group) {
        List<Box> order = new ArrayList<>();
        Set<Box> seen = new HashSet<>();
        for (Box start : group) visit(start, seen, order);
        return order;
    }

    private static void visit(Box start, Set<Box> seen, List<Box> order) {
        // By hand, because a long flow would be too deep for calls inside calls.
        List<Box> path = new ArrayList<>();
        List<Integer> next = new ArrayList<>();
        if (!seen.add(start)) return;
        path.add(start);
        next.add(0);
        while (!path.isEmpty()) {
            int at = path.size() - 1;
            Box box = path.get(at);
            int index = next.get(at);
            if (index < box.in.size()) {
                next.set(at, index + 1);
                Box from = box.in.get(index).from();
                if (seen.add(from)) {
                    path.add(from);
                    next.add(0);
                }
            } else {
                order.add(box);
                path.remove(at);
                next.remove(at);
            }
        }
    }

    /** One for each branch, from top to bottom. A value goes in the first one that uses it. */
    private static int lanes(List<Box> group) {
        record Step(Box box, int lane) {
        }
        int lanes = 0;
        List<Box> starts = new ArrayList<>(group.stream().filter(box -> box.runs && box.in.stream().noneMatch(Edge::flow)).toList());
        starts.addAll(group.stream().filter(box -> box.runs).toList());
        for (Box start : starts) {
            List<Step> waiting = new ArrayList<>(List.of(new Step(start, -1)));
            while (!waiting.isEmpty()) {
                Step step = waiting.remove(waiting.size() - 1);
                if (step.box().lane >= 0) continue;
                step.box().lane = step.lane() < 0 ? lanes++ : step.lane();
                List<Box> after = step.box().out.stream().filter(Edge::flow).map(Edge::to).distinct().toList();
                // The first step goes on in the same line; the others open branches once that line is done.
                for (int i = after.size() - 1; i >= 0; i--) waiting.add(new Step(after.get(i), i == 0 ? step.box().lane : -1));
            }
        }
        List<Box> order = order(group);
        for (int i = order.size() - 1; i >= 0; i--) {
            Box box = order.get(i);
            if (box.lane >= 0) continue;
            for (Edge edge : box.out) if (edge.to().lane >= 0 && (box.lane < 0 || edge.to().lane < box.lane)) box.lane = edge.to().lane;
        }
        for (Box box : order) {
            if (box.lane >= 0) continue;
            for (Edge edge : box.in) box.lane = Math.max(box.lane, edge.from().lane);
            box.lane = Math.max(0, box.lane);
        }
        return Math.max(1, lanes);
    }

    /** Returns where the next branch may start. */
    private static int placeLane(List<Box> lane, int first, int last, int top) {
        List<Box> line = lane.stream().filter(box -> box.runs).toList();
        int highest = Integer.MAX_VALUE;
        for (Box box : line) {
            // The pins of the line at one height, so that its wires are straight.
            double pin = box.in.stream().filter(Edge::flow).findFirst().map(Edge::toY)
                    .orElseGet(() -> box.out.stream().filter(Edge::flow).findFirst().map(Edge::fromY).orElse(0.0));
            box.y = -NodeCanvas.snap(pin);
            highest = Math.min(highest, box.y);
        }
        int[] free = new int[last - first + 1];
        Arrays.fill(free, top);
        for (Box box : line) {
            box.y += top - highest;
            free[box.column - first] = Math.max(free[box.column - first], box.y + box.height + ROW_GAP);
        }
        for (Box box : line) for (Edge edge : box.out) {
            if (!edge.flow() || edge.to().lane != box.lane) continue;
            // Nothing in the way of a wire that passes over a column.
            int under = (int) Math.ceil(Math.max(box.y + edge.fromY(), edge.to().y + edge.toY())) + ROW_GAP;
            for (int column = box.column + 1; column < edge.to().column; column++) free[column - first] = Math.max(free[column - first], under);
        }
        for (int column = last; column >= first; column--) {
            int now = column;
            Map<Box, double[]> wanted = new HashMap<>();
            for (Box box : lane) if (!box.runs && box.column == now) wanted.put(box, wanted(box));
            List<Box> values = new ArrayList<>(wanted.keySet());
            values.sort(Comparator.<Box>comparingDouble(box -> wanted.get(box)[0]).thenComparing(READING));
            for (Box box : values) {
                box.y = snapUp(Math.max(free[now - first], wanted.get(box)[1]));
                free[now - first] = box.y + box.height + ROW_GAP;
            }
        }
        int bottom = top;
        for (Box box : lane) bottom = Math.max(bottom, box.y + box.height);
        return snapUp(bottom) + BRANCH_GAP;
    }

    /** The height of the first pin a value goes to, and the place that makes the wire to it straight. */
    private static double[] wanted(Box box) {
        double pin = Double.POSITIVE_INFINITY, y = Double.NEGATIVE_INFINITY;
        for (Edge edge : box.out) {
            if (edge.to().lane != box.lane || edge.to().column <= box.column || edge.to().y + edge.toY() >= pin) continue;
            pin = edge.to().y + edge.toY();
            y = pin - edge.fromY();
        }
        return new double[]{pin, y};
    }

    /** Side by side in rows, in the order they had. */
    private static void pack(List<List<Box>> groups) {
        List<Bounds> sizes = new ArrayList<>();
        double area = 0;
        int widest = 0;
        for (List<Box> group : groups) {
            int left = Integer.MAX_VALUE, top = left, right = Integer.MIN_VALUE, bottom = right;
            for (Box box : group) {
                left = Math.min(left, box.x);
                top = Math.min(top, box.y);
                right = Math.max(right, box.x + box.width);
                bottom = Math.max(bottom, box.y + box.height);
            }
            Bounds size = new Bounds(left, top, snapUp(right - left), snapUp(bottom - top));
            sizes.add(size);
            area += (double) size.width() * size.height();
            widest = Math.max(widest, size.width());
        }
        double room = Math.max(widest, Math.sqrt(area * 1.9));
        int x = 0, y = 0, tallest = 0;
        for (int i = 0; i < groups.size(); i++) {
            Bounds size = sizes.get(i);
            if (x > 0 && x + size.width() > room) {
                x = 0;
                y += tallest + PART_GAP;
                tallest = 0;
            }
            for (Box box : groups.get(i)) {
                box.x += x - size.x();
                box.y += y - size.y();
            }
            x += size.width() + PART_GAP;
            tallest = Math.max(tallest, size.height());
        }
    }
}
