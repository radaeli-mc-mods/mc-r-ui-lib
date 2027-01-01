package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UndoStack;
import com.radaeli.ruilib.ui.graph.GraphCell;
import com.radaeli.ruilib.ui.graph.GraphEdit;
import com.radaeli.ruilib.ui.graph.GraphField;
import com.radaeli.ruilib.ui.graph.GraphFrame;
import com.radaeli.ruilib.ui.graph.GraphHandler;
import com.radaeli.ruilib.ui.graph.GraphLayout;
import com.radaeli.ruilib.ui.graph.GraphNode;
import com.radaeli.ruilib.ui.graph.GraphNote;
import com.radaeli.ruilib.ui.graph.GraphPin;
import com.radaeli.ruilib.ui.graph.GraphPlace;
import com.radaeli.ruilib.ui.graph.GraphRow;
import com.radaeli.ruilib.ui.graph.GraphValue;
import com.radaeli.ruilib.ui.graph.GraphView;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.GraphWires;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.NodeChoice;
import com.radaeli.ruilib.ui.graph.PinRef;
import com.radaeli.ruilib.ui.graph.PinShape;
import com.radaeli.ruilib.ui.graph.PinType;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;

/** A pretend flow, with a pretend tank and lever, for the node canvas of the playground and its validation. */
final class FlowDemo implements GraphView, GraphHandler {
    static final PinType RUN = new PinType("run", PinShape.ARROW, 0xFFF6EDD8, true);
    static final PinType NUMBER = new PinType("number", PinShape.CIRCLE, 0xFF4F8FE0, false);
    static final PinType YES_NO = new PinType("yes_no", PinShape.DIAMOND, 0xFFD67B5B, false);
    static final PinType OPTION = new PinType("option", PinShape.HEXAGON, 0xFFA9D66B, false);
    static final PinType TEXT = new PinType("text", PinShape.SQUARE, 0xFFE7A6D8, false);

    static final String FRAME = "frame";
    static final String NOTE = "note";

    static final class Node {
        final int id;
        final FlowKind kind;
        final Map<String, Double> numbers = new HashMap<>();
        int x;
        int y;
        boolean all;
        String name = "Main";
        boolean missing;
        boolean draft;

        Node(int id, FlowKind kind, int x, int y) {
            this.id = id;
            this.kind = kind;
            this.x = x;
            this.y = y;
            if (kind == FlowKind.EVERY) numbers.put("ticks", 10.0);
            if (kind == FlowKind.REMAP) numbers.putAll(Map.of("in_min", 0.0, "in_max", 100.0, "out_min", 0.0, "out_max", 15.0));
        }

        Node(Node from, int id) {
            this(id, from.kind, from.x, from.y);
            numbers.clear();
            numbers.putAll(from.numbers);
            all = from.all;
            missing = from.missing;
            draft = from.draft;
            name = from.name;
        }
    }

    private final Map<Integer, Node> nodes = new java.util.LinkedHashMap<>();
    private final List<GraphWire> wires = new ArrayList<>();
    private final List<GraphFrame> frames = new ArrayList<>();
    private final List<GraphNote> notes = new ArrayList<>();
    private int next = 1;
    private long revision;
    boolean readOnly;
    /** Stops the pretend time, for pictures. */
    Long frozen;

    /** Scene 1 of the plan: a tank on a tube. */
    static FlowDemo tank() {
        FlowDemo flow = new FlowDemo();
        Node every = flow.add(FlowKind.EVERY, 0, 0);
        Node tank = flow.add(FlowKind.TANK, 0, 72);
        Node remap = flow.add(FlowKind.REMAP, 184, 72);
        Node tube = flow.add(FlowKind.TUBE, 360, 0);
        flow.join(PinRef.output(every.id, "then"), PinRef.input(tube.id, "run"));
        flow.join(PinRef.output(tank.id, "percent"), PinRef.input(remap.id, "value"));
        flow.join(PinRef.output(remap.id, "result"), PinRef.input(tube.id, "value"));
        flow.frames.add(new GraphFrame(flow.next++, -16, -16, 536, 208, Component.literal("Fuel on the panel"), 0xFFCEA05A));
        flow.notes.add(new GraphNote(flow.next++, 336, 128, 144, 40, Component.literal("The tube shows from 0 to 15, so the level is scaled."), GraphNote.PAPER));
        return flow;
    }

    /** What a flow looks like when things are wrong or not running yet. */
    static FlowDemo states() {
        FlowDemo flow = tank();
        flow.nodes.get(2).missing = true;
        flow.nodes.get(3).draft = true;
        Node sequence = flow.add(FlowKind.SEQUENCE, 0, 224);
        Node lever = flow.add(FlowKind.LEVER, 0, 304);
        Node clutch = flow.add(FlowKind.CLUTCH, 360, 208);
        flow.join(PinRef.output(sequence.id, "s1"), PinRef.input(clutch.id, "run"));
        flow.join(PinRef.output(lever.id, "gone"), PinRef.input(clutch.id, "powered"));
        flow.changed();
        return flow;
    }

    /** Many small flows, for measuring: 200 nodes and close to 400 wires when asked for 200. */
    static FlowDemo large(int count) {
        FlowDemo flow = new FlowDemo();
        while (flow.size() + 10 <= count) {
            Node every = flow.add(FlowKind.EVERY, 0, 0);
            Node tank = flow.add(FlowKind.TANK, 0, 0);
            Node tubes = flow.add(FlowKind.TUBE, 0, 0);
            flow.join(PinRef.output(every.id, "then"), PinRef.input(tubes.id, "run"));
            PinRef last = PinRef.output(tank.id, "percent");
            for (int i = 0; i < 3; i++) {
                Node remap = flow.add(FlowKind.REMAP, 0, 0);
                flow.join(last, PinRef.input(remap.id, "value"));
                last = PinRef.output(remap.id, "result");
            }
            flow.join(last, PinRef.input(tubes.id, "value"));
            Node before = tubes;
            for (int i = 0; i < 4; i++) {
                Node next = flow.add(i % 2 == 0 ? FlowKind.CLUTCH : FlowKind.TUBE, 0, 0);
                flow.join(PinRef.output(before.id, "then"), PinRef.input(next.id, "run"));
                flow.join(i % 2 == 0 ? PinRef.output(tank.id, "low") : last, PinRef.input(next.id, i % 2 == 0 ? "powered" : "value"));
                before = next;
            }
            tank.all = true;
        }
        // The canvas draws what it is given, even two wires on one input, so the rest go across the flows.
        List<Node> tanks = flow.nodes.values().stream().filter(node -> node.kind == FlowKind.TANK).toList();
        List<Node> remaps = flow.nodes.values().stream().filter(node -> node.kind == FlowKind.REMAP).toList();
        for (int i = 0; flow.wires.size() < count * 2; i++) {
            flow.wires.add(new GraphWire(PinRef.output(tanks.get(i % tanks.size()).id, i % 2 == 0 ? "amount" : "percent"),
                    PinRef.input(remaps.get((i * 7 + 3) % remaps.size()).id, "value")));
        }
        flow.edit(GraphLayout.arrange(flow, Set.of()));
        flow.undo.clear();
        return flow;
    }

    Node add(FlowKind kind, int x, int y) {
        Node node = new Node(next++, kind, x, y);
        nodes.put(node.id, node);
        changed();
        return node;
    }

    Node find(FlowKind kind) {
        for (Node node : nodes.values()) if (node.kind == kind) return node;
        return null;
    }

    GraphFrame frame() { return frames.get(0); }

    int size() { return nodes.size(); }

    private void changed() { revision++; }

    private void join(PinRef from, PinRef to) {
        // An input holds one wire, and so does an output that says what runs next.
        wires.removeIf(wire -> wire.to().equals(to) || from.pin().matches("then|s\\d") && wire.from().equals(from));
        wires.add(new GraphWire(from, to));
        changed();
    }

    // What the canvas shows

    @Override public long revision() { return revision; }

    @Override public List<GraphWire> wires() { return List.copyOf(wires); }

    @Override public List<GraphFrame> frames() { return List.copyOf(frames); }

    @Override public List<GraphNote> notes() { return List.copyOf(notes); }

    @Override public boolean readOnly() { return readOnly; }

    @Override public List<GraphNode> nodes() { return nodes.values().stream().map(this::shown).toList(); }

    private static net.minecraft.network.chat.MutableComponent text(String text) { return Component.literal(text); }

    private static GraphPin pin(String id, String label, PinType type) { return new GraphPin(id, text(label), type); }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private GraphField field(Node node, String id, double min, double max) {
        Double value = node.numbers.get(id);
        return GraphField.number(id, value == null ? GraphValue.NONE.text() : text(number(value)), value, min, max);
    }

    private boolean linked(PinRef pin) {
        return wires.stream().anyMatch(wire -> wire.from().equals(pin) || wire.to().equals(pin));
    }

    private GraphNode shown(Node node) {
        GraphNode.Builder shown = GraphNode.at(node.id, node.x, node.y, node.kind.width)
                .title(text(node.kind.label), text(node.kind.subtitle)).icon(node.kind.icon, node.kind.color);
        switch (node.kind) {
            case EVERY -> shown.flowOut(pin("then", "", RUN)).row(GraphRow.cells(
                    List.of(new GraphCell.Field(field(node, "ticks", 1, 1200).withStepper(1))),
                    List.of(new GraphCell.Text(text(number(node.numbers.get("ticks") / 20) + " s")))));
            case SEQUENCE -> shown.flowIn(pin("run", "", RUN)).row(GraphRow.output(pin("s1", "1", RUN))).row(GraphRow.output(pin("s2", "2", RUN)));
            case REMAP -> shown.row(GraphRow.input(pin("value", "Value", NUMBER)))
                    .row(range("From", field(node, "in_min", -9999, 9999), field(node, "in_max", -9999, 9999)))
                    .row(range("To", field(node, "out_min", -9999, 9999), field(node, "out_max", -9999, 9999)))
                    .row(GraphRow.output(pin("result", "Result", NUMBER)));
            case TANK -> {
                shown.row(GraphRow.cells(List.of(new GraphCell.Text(text("Tank"))), List.of(new GraphCell.Field(
                        GraphField.text("name", text(node.name.isEmpty() ? "..." : node.name), node.name, 24)))));
                shown.row(GraphRow.output(pin("percent", "Level", NUMBER))).row(GraphRow.output(pin("amount", "Amount", NUMBER)))
                        .row(GraphRow.output(pin("severity", "Severity", OPTION)));
                if (node.all) shown.row(GraphRow.output(pin("low", "Is low", YES_NO))).row(GraphRow.output(pin("name", "Name", TEXT)));
                shown.row(GraphRow.action("more", text(node.all ? "show less" : "+ 2 readings")));
            }
            case LEVER -> {
                shown.flowIn(pin("run", "", RUN)).flowOut(pin("then", "", RUN)).row(GraphRow.output(pin("position", "Position", NUMBER)));
                if (linked(PinRef.output(node.id, "gone"))) shown.row(GraphRow.output(new GraphPin("gone", text("Inverted"), YES_NO, true)));
            }
            case TUBE -> {
                GraphPin value = pin("value", "Shown value", NUMBER);
                shown.flowIn(pin("run", "", RUN)).flowOut(pin("then", "", RUN))
                        .row(linked(PinRef.input(node.id, "value")) ? GraphRow.input(value) : GraphRow.input(value, field(node, "value", 0, 15).withClear()))
                        .row(GraphRow.output(pin("text", "Text", TEXT)));
            }
            case CLUTCH -> {
                GraphPin powered = pin("powered", "Disengage", YES_NO);
                Double set = node.numbers.get("powered");
                shown.flowIn(pin("run", "", RUN)).flowOut(pin("then", "", RUN))
                        .row(linked(PinRef.input(node.id, "powered")) ? GraphRow.input(powered) : GraphRow.input(powered,
                                GraphField.choice("powered", set == null ? GraphValue.NONE.text() : text(set == 0 ? "No" : "Yes"), List.of(
                                        new GraphField.Option("1", text("Yes")), new GraphField.Option("0", text("No")),
                                        new GraphField.Option(null, text("No command"))))))
                        .row(GraphRow.output(pin("rpm", "Speed", NUMBER)));
            }
        }
        if (node.kind != FlowKind.EVERY && node.kind != FlowKind.REMAP && node.kind != FlowKind.SEQUENCE) {
            shown.status(new GraphNode.Status(0xFFE4B763, node.missing, text(node.missing ? "Not in the network" : "Online")));
        }
        if (node.missing) {
            shown.state(GraphNode.State.MISSING).footer(new GraphNode.Footer(text("\u26A0 Missing \u00B7 Point to\u2026"), GraphValue.Tone.WARNING, false, "point"));
        } else if (node.draft) {
            shown.footer(GraphNode.Footer.draft(text("Not applied")));
        } else if (linked(PinRef.output(node.id, "gone"))) {
            shown.footer(GraphNode.Footer.warning(text("\u26A0 The block changed")));
        }
        return shown.build();
    }

    private static GraphRow range(String label, GraphField from, GraphField to) {
        return GraphRow.cells(List.of(new GraphCell.Text(text(label))),
                List.of(new GraphCell.Field(from), new GraphCell.Text(text("to")), new GraphCell.Field(to)));
    }

    // Pretend running

    private long tick() { return frozen == null ? net.minecraft.Util.getMillis() / 50 : frozen; }

    private Double sample(PinRef pin) {
        Node node = nodes.get(pin.node());
        if (node == null || node.missing) return null;
        if (!pin.output()) {
            for (GraphWire wire : wires) if (wire.to().equals(pin)) return node.draft ? null : sample(wire.from());
            return node.numbers.get(pin.pin());
        }
        double level = 62 + 30 * Math.sin(tick() / 60.0);
        return switch (pin.pin()) {
            case "percent" -> level;
            case "amount" -> Math.floor(level * 160);
            case "low" -> level < 40 ? 1.0 : 0.0;
            case "position" -> (double) Math.round(8 + 6 * Math.sin(tick() / 40.0));
            case "rpm" -> 64.0;
            case "result" -> {
                Double value = node.draft ? null : sample(PinRef.input(node.id, "value"));
                double from = node.numbers.get("in_min"), to = node.numbers.get("in_max");
                if (value == null || from == to) yield null;
                double share = Math.max(0, Math.min(1, (value - from) / (to - from)));
                yield node.numbers.get("out_min") + share * (node.numbers.get("out_max") - node.numbers.get("out_min"));
            }
            default -> null;
        };
    }

    @Override
    public GraphValue value(PinRef pin) {
        Node node = nodes.get(pin.node());
        if (node.missing) return GraphValue.missing(text("Not in the network"));
        if (pin.pin().equals("name")) return new GraphValue(text(node.name));
        if (pin.pin().equals("severity")) return new GraphValue(text(sample(PinRef.output(node.id, "percent")) < 40 ? "Caution" : "Normal"));
        if (pin.pin().equals("text")) {
            Double shown = sample(PinRef.input(node.id, "value"));
            return new GraphValue(text(shown == null ? "0" : String.valueOf(Math.round(shown))));
        }
        Double value = sample(pin);
        if (value == null) return GraphValue.missing(text(node.draft ? "Apply to see it" : "Nothing to read"));
        if (pin.pin().equals("low") || pin.pin().equals("powered")) return new GraphValue(text(value == 0 ? "No" : "Yes"));
        if (node.kind == FlowKind.TUBE && Math.abs(value - Math.round(value)) > 0.05) {
            return new GraphValue(text(String.valueOf(Math.round(value))), GraphValue.Tone.WARNING, text("Calculated " + number(value) + ", rounded"));
        }
        return new GraphValue(text(number(value) + switch (pin.pin()) {
            case "percent" -> " %";
            case "amount" -> " mB";
            case "rpm" -> " RPM";
            default -> "";
        }));
    }

    @Override
    public GraphWire.Look look(GraphWire wire) {
        Node from = nodes.get(wire.from().node());
        Node to = nodes.get(wire.to().node());
        if (wire.from().pin().equals("gone")) return GraphWire.Look.ERROR;
        if (from.draft || to.draft) return GraphWire.Look.DRAFT;
        if (from.kind == FlowKind.EVERY) {
            long every = Math.round(from.numbers.get("ticks"));
            return every > 6 && tick() % every < 3 ? GraphWire.Look.FIRED : GraphWire.Look.LIT;
        }
        return from.missing || from.kind == FlowKind.SEQUENCE ? GraphWire.Look.DIM : GraphWire.Look.LIT;
    }

    // Rules and changes

    @Override
    public Component refusal(PinRef from, PinRef to) {
        if (from.node() == to.node()) return text("It is the same node");
        GraphPin output = shown(nodes.get(from.node())).pin(from.pin(), true);
        GraphPin input = shown(nodes.get(to.node())).pin(to.pin(), false);
        String reason = refusal(output.type(), input.type());
        if (reason != null) return text(reason);
        return reaches(to.node(), from.node(), new HashSet<>()) ? text("That would close a loop") : null;
    }

    private static String refusal(PinType output, PinType input) {
        if (output == input || output == YES_NO && input == NUMBER || output == OPTION && input == TEXT) return null;
        if (output.flow() || input.flow()) return "Order and data do not mix";
        return "A " + output.id().replace('_', '/') + " does not fit a " + input.id().replace('_', '/');
    }

    private boolean reaches(int from, int to, Set<Integer> seen) {
        if (from == to) return true;
        if (!seen.add(from)) return false;
        return wires.stream().anyMatch(wire -> wire.from().node() == from && reaches(wire.to().node(), to, seen));
    }

    @Override
    public void edit(GraphEdit edit) {
        remember(edit.group());
        if (edit instanceof GraphEdit.Move move) {
            move.positions().forEach(this::move);
        } else if (edit instanceof GraphEdit.Resize size) {
            resize(size);
        } else if (edit instanceof GraphEdit.Arrange arrange) {
            arrange.positions().forEach(this::move);
            arrange.sizes().forEach(this::resize);
        } else if (edit instanceof GraphEdit.SetText set) {
            frames.replaceAll(frame -> frame.id() != set.id() ? frame
                    : new GraphFrame(frame.id(), frame.x(), frame.y(), frame.width(), frame.height(), text(set.text()), frame.color()));
            notes.replaceAll(note -> note.id() != set.id() ? note
                    : new GraphNote(note.id(), note.x(), note.y(), note.width(), note.height(), text(set.text()), note.color()));
        } else if (edit instanceof GraphEdit.Delete delete) {
            List<GraphWire> bridges = GraphWires.bridges(wires, delete.ids(), wire -> typeOf(wire.from()).flow());
            List<GraphWire> kept = GraphWires.without(wires, delete.ids());
            wires.clear();
            wires.addAll(kept);
            for (GraphWire bridge : bridges) join(bridge.from(), bridge.to());
            nodes.keySet().removeAll(delete.ids());
            frames.removeIf(frame -> delete.ids().contains(frame.id()));
            notes.removeIf(note -> delete.ids().contains(note.id()));
        } else if (edit instanceof GraphEdit.Connect connect) {
            join(connect.wire().from(), connect.wire().to());
        } else if (edit instanceof GraphEdit.Reconnect reconnect) {
            wires.remove(reconnect.old());
            join(reconnect.wire().from(), reconnect.wire().to());
        } else if (edit instanceof GraphEdit.Disconnect disconnect) {
            wires.remove(disconnect.wire());
        } else if (edit instanceof GraphEdit.SetNumber set) {
            if (set.value() == null) nodes.get(set.node()).numbers.remove(set.field());
            else nodes.get(set.node()).numbers.put(set.field(), set.value());
        } else if (edit instanceof GraphEdit.SetChoice set) {
            if (set.value() == null) nodes.get(set.node()).numbers.remove(set.field());
            else nodes.get(set.node()).numbers.put(set.field(), Double.valueOf(set.value()));
        } else if (edit instanceof GraphEdit.SetFieldText set) {
            nodes.get(set.node()).name = set.text();
        } else if (edit instanceof GraphEdit.RowAction action) {
            Node node = nodes.get(action.node());
            if (action.action().equals("more")) node.all = !node.all;
            if (action.action().equals("point")) node.missing = false;
        }
        changed();
    }

    private void move(GraphEdit.Position to) {
            Node node = nodes.get(to.id());
            if (node != null) {
                node.x = to.x();
                node.y = to.y();
            }
            frames.replaceAll(frame -> frame.id() != to.id() ? frame
                    : new GraphFrame(frame.id(), to.x(), to.y(), frame.width(), frame.height(), frame.title(), frame.color()));
            notes.replaceAll(note -> note.id() != to.id() ? note
                    : new GraphNote(note.id(), to.x(), to.y(), note.width(), note.height(), note.text(), note.color()));
    }

    private void resize(GraphEdit.Resize size) {
        frames.replaceAll(frame -> frame.id() != size.id() ? frame
                : new GraphFrame(frame.id(), frame.x(), frame.y(), size.width(), size.height(), frame.title(), frame.color()));
        notes.replaceAll(note -> note.id() != size.id() ? note
                : new GraphNote(note.id(), note.x(), note.y(), size.width(), size.height(), note.text(), note.color()));
    }

    @Override
    public List<NodeChoice> choices(GraphPlace place) {
        List<NodeChoice> choices = new ArrayList<>();
        for (FlowKind kind : FlowKind.values()) if (fits(kind, place)) choices.add(choice(kind, place));
        if (place.pin() == null && place.wire() == null) {
            choices.add(NodeChoice.of(FRAME, text("Frame"), text("Organization")).withIcon(FlowKind.FRAME_ICON, 0xFFCEA05A));
            choices.add(NodeChoice.of(NOTE, text("Note"), text("Organization")).withIcon(FlowKind.NOTE_ICON, GraphNote.PAPER).withKeywords("comment text"));
        }
        return choices;
    }

    private NodeChoice choice(FlowKind kind, GraphPlace place) {
        Component detail = text(kind == FlowKind.EVERY ? "" : kind.subtitle);
        if (place.pin() != null && !typeOf(place.pin()).flow()) {
            detail = text("\u2192 ").append(first(shown(new Node(0, kind, 0, 0)), !place.pin().output(), typeOf(place.pin())).label());
        }
        NodeChoice choice = NodeChoice.of(kind.name(), text(kind.label), text(kind.category)).withDetail(detail).withIcon(kind.icon, kind.color);
        return kind.category.equals("Devices") ? choice.withStatus(new GraphNode.Status(0xFFE4B763, false, text("Online"))) : choice;
    }

    List<NodeChoice> everything() { return choices(new GraphPlace(0, 0, null, null, 0, 0)); }

    private GraphPin first(GraphNode node, boolean output, PinType with) {
        for (GraphPin pin : node.pins(output)) {
            if ((output ? refusal(pin.type(), with) : refusal(with, pin.type())) == null) return pin;
        }
        return null;
    }

    private PinType typeOf(PinRef pin) { return shown(nodes.get(pin.node())).pin(pin.pin(), pin.output()).type(); }

    private boolean fits(FlowKind kind, GraphPlace place) {
        GraphNode node = shown(new Node(0, kind, 0, 0));
        if (place.pin() != null) return first(node, !place.pin().output(), typeOf(place.pin())) != null;
        return place.wire() == null || first(node, false, typeOf(place.wire().from())) != null && first(node, true, typeOf(place.wire().to())) != null;
    }

    @Override
    public OptionalInt add(NodeChoice choice, GraphPlace place) {
        remember(null);
        if (choice.id().equals(FRAME)) {
            frames.add(new GraphFrame(next, place.x(), place.y(), 240, 144, text("Frame"), 0xFFCEA05A));
        } else if (choice.id().equals(NOTE)) {
            notes.add(new GraphNote(next, place.x(), place.y(), 144, 48, text("Double click to write"), GraphNote.PAPER));
        } else {
            return OptionalInt.of(place(FlowKind.valueOf(choice.id()), place));
        }
        changed();
        return OptionalInt.of(next++);
    }

    private int place(FlowKind kind, GraphPlace place) {
        Node node = add(kind, place.x(), place.y());
        GraphNode shown = shown(node);
        if (place.wire() != null) {
            node.x -= kind.width / 2;
            GraphPin in = first(shown, false, typeOf(place.wire().from()));
            GraphPin out = first(shown, true, typeOf(place.wire().to()));
            wires.remove(place.wire());
            join(place.wire().from(), PinRef.input(node.id, in.id()));
            join(PinRef.output(node.id, out.id()), place.wire().to());
        } else if (place.pin() != null) {
            node.y -= 16;
            GraphPin end = first(shown, !place.pin().output(), typeOf(place.pin()));
            if (place.pin().output()) join(place.pin(), PinRef.input(node.id, end.id()));
            else {
                node.x -= kind.width;
                join(PinRef.output(node.id, end.id()), place.pin());
            }
        }
        changed();
        return node.id;
    }

    // Undo and copies

    /** Everything as it was at one moment. */
    private record State(List<Node> nodes, List<GraphWire> wires, List<GraphFrame> frames, List<GraphNote> notes) {
    }

    private final UndoStack<State> undo = new UndoStack<>();
    /** Shared, so that a copy goes from one canvas to another. */
    private static State copied;

    private State state(Predicate<Integer> which) {
        Set<Integer> ids = new HashSet<>();
        List<Node> kept = new ArrayList<>();
        for (Node node : nodes.values()) {
            if (!which.test(node.id)) continue;
            ids.add(node.id);
            kept.add(new Node(node, node.id));
        }
        return new State(kept, GraphWires.inside(wires, ids), frames.stream().filter(frame -> which.test(frame.id())).toList(),
                notes.stream().filter(note -> which.test(note.id())).toList());
    }

    private void remember(Object group) { undo.record(state(id -> true), group); }

    private void restore(State state) {
        nodes.clear();
        for (Node node : state.nodes()) nodes.put(node.id, new Node(node, node.id));
        wires.clear();
        wires.addAll(state.wires());
        frames.clear();
        frames.addAll(state.frames());
        notes.clear();
        notes.addAll(state.notes());
        changed();
    }

    @Override public void undo() { if (undo.canUndo()) restore(undo.undo(state(id -> true))); }

    @Override public void redo() { if (undo.canRedo()) restore(undo.redo(state(id -> true))); }

    @Override public void copy(Set<Integer> ids) { copied = state(ids::contains); }

    @Override
    public Set<Integer> paste(int x, int y) {
        return copied == null ? Set.of() : insert(copied, x - left(copied), y - top(copied));
    }

    @Override public Set<Integer> duplicate(Set<Integer> ids) { return insert(state(ids::contains), 24, 24); }

    private static int left(State state) {
        int left = Integer.MAX_VALUE;
        for (Node node : state.nodes()) left = Math.min(left, node.x);
        for (GraphFrame frame : state.frames()) left = Math.min(left, frame.x());
        for (GraphNote note : state.notes()) left = Math.min(left, note.x());
        return left;
    }

    private static int top(State state) {
        int top = Integer.MAX_VALUE;
        for (Node node : state.nodes()) top = Math.min(top, node.y);
        for (GraphFrame frame : state.frames()) top = Math.min(top, frame.y());
        for (GraphNote note : state.notes()) top = Math.min(top, note.y());
        return top;
    }

    private Set<Integer> insert(State state, int dx, int dy) {
        remember(null);
        Map<Integer, Integer> ids = new HashMap<>();
        for (Node node : state.nodes()) {
            Node copy = new Node(node, next++);
            copy.x += dx;
            copy.y += dy;
            nodes.put(copy.id, copy);
            ids.put(node.id, copy.id);
        }
        for (GraphWire wire : state.wires()) wires.add(GraphWires.renamed(wire, ids));
        for (GraphFrame frame : state.frames()) {
            ids.put(frame.id(), next);
            frames.add(new GraphFrame(next++, frame.x() + dx, frame.y() + dy, frame.width(), frame.height(), frame.title(), frame.color()));
        }
        for (GraphNote note : state.notes()) {
            ids.put(note.id(), next);
            notes.add(new GraphNote(next++, note.x() + dx, note.y() + dy, note.width(), note.height(), note.text(), note.color()));
        }
        changed();
        return Set.copyOf(ids.values());
    }

    @Override
    public OptionalInt frame(Bounds area) {
        remember(null);
        frames.add(new GraphFrame(next, area.x(), area.y(), area.width(), area.height(), text("Frame"), 0xFFCEA05A));
        changed();
        return OptionalInt.of(next++);
    }

    static NodeCanvas canvas(FlowDemo flow) { return new NodeCanvas(flow, flow); }
}
