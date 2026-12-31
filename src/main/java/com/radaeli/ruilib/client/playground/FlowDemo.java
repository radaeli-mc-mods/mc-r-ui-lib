package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.ContextMenu.Item;
import com.radaeli.ruilib.ui.UiView;
import com.radaeli.ruilib.ui.graph.GraphCell;
import com.radaeli.ruilib.ui.graph.GraphEdit;
import com.radaeli.ruilib.ui.graph.GraphField;
import com.radaeli.ruilib.ui.graph.GraphFrame;
import com.radaeli.ruilib.ui.graph.GraphHandler;
import com.radaeli.ruilib.ui.graph.GraphNode;
import com.radaeli.ruilib.ui.graph.GraphPin;
import com.radaeli.ruilib.ui.graph.GraphPlace;
import com.radaeli.ruilib.ui.graph.GraphRow;
import com.radaeli.ruilib.ui.graph.GraphValue;
import com.radaeli.ruilib.ui.graph.GraphView;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.PinRef;
import com.radaeli.ruilib.ui.graph.PinShape;
import com.radaeli.ruilib.ui.graph.PinType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A pretend flow, with a pretend tank and lever, for the node canvas of the playground and its validation. */
final class FlowDemo implements GraphView, GraphHandler {
    static final PinType RUN = new PinType("run", PinShape.ARROW, 0xFFF6EDD8, true);
    static final PinType NUMBER = new PinType("number", PinShape.CIRCLE, 0xFF4F8FE0, false);
    static final PinType YES_NO = new PinType("yes_no", PinShape.DIAMOND, 0xFFD67B5B, false);
    static final PinType OPTION = new PinType("option", PinShape.HEXAGON, 0xFFA9D66B, false);
    static final PinType TEXT = new PinType("text", PinShape.SQUARE, 0xFFE7A6D8, false);

    static final class Node {
        final int id;
        final FlowKind kind;
        final Map<String, Double> numbers = new HashMap<>();
        int x;
        int y;
        boolean all;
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
    }

    private final Map<Integer, Node> nodes = new java.util.LinkedHashMap<>();
    private final List<GraphWire> wires = new ArrayList<>();
    private final List<GraphFrame> frames = new ArrayList<>();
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

    @Override public boolean readOnly() { return readOnly; }

    @Override public List<GraphNode> nodes() { return nodes.values().stream().map(this::shown).toList(); }

    private static Component text(String text) { return Component.literal(text); }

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
        if (pin.pin().equals("name")) return new GraphValue(text("Main tank"));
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
        if (edit instanceof GraphEdit.Move move) {
            for (GraphEdit.Position to : move.positions()) {
                Node node = nodes.get(to.id());
                if (node != null) {
                    node.x = to.x();
                    node.y = to.y();
                }
                frames.replaceAll(frame -> frame.id() != to.id() ? frame
                        : new GraphFrame(frame.id(), to.x(), to.y(), frame.width(), frame.height(), frame.title(), frame.color()));
            }
        } else if (edit instanceof GraphEdit.ResizeFrame size) {
            frames.replaceAll(frame -> frame.id() != size.frame() ? frame
                    : new GraphFrame(frame.id(), frame.x(), frame.y(), size.width(), size.height(), frame.title(), frame.color()));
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
        } else if (edit instanceof GraphEdit.RowAction action) {
            Node node = nodes.get(action.node());
            if (action.action().equals("more")) node.all = !node.all;
            if (action.action().equals("point")) node.missing = false;
        }
        changed();
    }

    /** A plain menu with the nodes that fit there. */
    @Override
    public void addRequested(GraphPlace place) {
        if (!(Minecraft.getInstance().screen instanceof UiView view)) return;
        List<Item> items = new ArrayList<>();
        for (FlowKind kind : FlowKind.values()) {
            if (fits(kind, place)) items.add(Item.action(text(kind.label), () -> place(kind, place)).withIcon(kind.icon));
        }
        if (items.isEmpty()) view.toastHost().info(text("No node fits here"));
        else view.showOverlay(new ContextMenu(place.screenX(), place.screenY(), items));
    }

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

    private void place(FlowKind kind, GraphPlace place) {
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
    }

    static NodeCanvas canvas(FlowDemo flow) { return new NodeCanvas(flow, flow); }
}
