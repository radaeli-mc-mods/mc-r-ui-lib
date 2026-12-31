package com.radaeli.ruilib.ui.graph;

import com.mojang.blaze3d.platform.InputConstants;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.Tooltip;
import com.radaeli.ruilib.ui.UiClip;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiQuads;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiText;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTransform;
import com.radaeli.ruilib.ui.UiView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Shows a {@link GraphView} as nodes joined by wires, and turns what the player does into {@link GraphEdit}s.
 *
 * <p>The wheel zooms around the pointer; the middle button, or space and drag, moves the view. Nodes move by
 * dragging them, frames by their title. A wire is pulled from any pin, comes loose at its arriving end, and
 * catches the closest pin that takes it.
 */
public class NodeCanvas extends UiComponent {
    /** What positions are rounded to. */
    public static final int SNAP = 8;
    private static final int GRID = 16;
    private static final int FRAME_TITLE = 15;
    private static final int GRIP = 10;
    /** How close a pulled wire gets to a pin before it catches it. */
    private static final double MAGNET = 16;
    private static final double MOVE_THRESHOLD = 3;
    private static final double PULL_THRESHOLD = 4;

    private enum Part { BACKGROUND, FRAME, FRAME_GRIP, WIRE, WIRE_ADD, WIRE_REMOVE, NODE, SLOT, NEXT, PIN }

    /** What is under the pointer, by order of precedence. */
    private record Hit(Part part, int id, PinRef pin, WireShape wire, NodeCard.Slot slot) {
        static final Hit BACKGROUND = new Hit(Part.BACKGROUND, 0, null, null, null);

        static Hit of(Part part, int id) { return new Hit(part, id, null, null, null); }
    }

    private enum Drag { NONE, VIEW, MOVE, RESIZE, WIRE }

    private static final class WireShape {
        final GraphWire wire;
        final GraphPin pin;
        WireGeometry geometry;

        WireShape(GraphWire wire, GraphPin pin) {
            this.wire = wire;
            this.pin = pin;
        }
    }

    /** A frame where it is shown, which differs from the graph while it is dragged. */
    private static final class Area {
        final GraphFrame frame;
        int x;
        int y;
        int width;
        int height;

        Area(GraphFrame frame) {
            this.frame = frame;
            x = frame.x();
            y = frame.y();
            width = frame.width();
            height = frame.height();
        }
    }

    private record Start(int id, int x, int y) {
    }

    /** A wire dropped in the open, shown while the player chooses what goes there. */
    private record Loose(PinRef pin, double x, double y) {
    }

    private final UiQuads quads = new UiQuads();
    private final UiQuads grid = new UiQuads();
    private final Map<Integer, NodeCard> cards = new LinkedHashMap<>();
    private final Map<Integer, Area> frames = new LinkedHashMap<>();
    private final List<WireShape> wires = new ArrayList<>();
    private final Set<PinRef> linked = new HashSet<>();
    private final GraphHandler handler;
    private GraphView graph;
    private GraphStyle style;
    private long revision;
    private boolean read;

    private UiTransform view = UiTransform.IDENTITY;
    private int pixels = 1;
    private double[] steps = ZoomSteps.of(1);
    private boolean fitWanted = true;
    private double wheel;
    private UiTransform gridView;
    private Bounds gridBounds;
    private int gridColor;

    private int selected;
    private boolean anySelected;
    private GraphWire selectedWire;
    private WireShape hoveredWire;

    private Drag drag = Drag.NONE;
    private int dragButton;
    private double startX;
    private double startY;
    private double pointerX;
    private double pointerY;
    private boolean moved;
    private UiTransform startView;
    private final List<Start> starts = new ArrayList<>();
    private PinRef pulled;
    private WireShape loosened;
    private PinRef caught;
    private final Map<PinRef, Component> refusals = new HashMap<>();
    private final Map<PinRef, NodeCard.PinLook> looks = new HashMap<>();
    private Loose loose;

    public NodeCanvas(GraphView graph, GraphHandler handler) {
        this.graph = Objects.requireNonNull(graph, "graph");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    /** Shows another graph, fitted to the canvas. */
    public void setGraph(GraphView graph) {
        cancel();
        this.graph = Objects.requireNonNull(graph, "graph");
        read = false;
        cards.clear();
        select(false, 0, null);
        fitWanted = true;
    }

    /** Colors of its own; null, the default, takes them from the theme. */
    public NodeCanvas setStyle(GraphStyle style) {
        this.style = style;
        return this;
    }

    /** The view that holds this canvas, where its editor and menus open. */
    protected UiView view() {
        return Minecraft.getInstance().screen instanceof UiView view ? view : null;
    }

    // The graph

    private void sync() {
        if (read && revision == graph.revision()) return;
        read = true;
        revision = graph.revision();
        Map<Integer, NodeCard> before = new HashMap<>(cards);
        cards.clear();
        for (GraphNode node : graph.nodes()) {
            NodeCard card = before.get(node.id());
            if (card == null) card = new NodeCard(node);
            else card.show(node);
            cards.put(node.id(), card);
        }
        frames.clear();
        for (GraphFrame frame : graph.frames()) frames.put(frame.id(), new Area(frame));
        Map<GraphWire, WireShape> shapes = new HashMap<>();
        for (WireShape shape : wires) shapes.put(shape.wire, shape);
        wires.clear();
        linked.clear();
        for (GraphWire wire : graph.wires()) {
            NodeCard from = cards.get(wire.from().node());
            NodeCard to = cards.get(wire.to().node());
            GraphPin pin = from == null ? null : from.node.pin(wire.from().pin(), true);
            if (pin == null || to == null || to.node.pin(wire.to().pin(), false) == null) continue;
            WireShape shape = new WireShape(wire, pin);
            WireShape old = shapes.get(wire);
            if (old != null) shape.geometry = old.geometry;
            wires.add(shape);
            linked.add(wire.from());
            linked.add(wire.to());
        }
        if (anySelected && !cards.containsKey(selected) && !frames.containsKey(selected)
                || selectedWire != null && shapeOf(selectedWire) == null) select(false, 0, null);
        hoveredWire = hoveredWire == null ? null : shapeOf(hoveredWire.wire);
        resumeDrag();
    }

    /** The graph changed under a drag, perhaps by someone else: goes on if what is held is still there. */
    private void resumeDrag() {
        if (drag == Drag.MOVE || drag == Drag.RESIZE) {
            for (Start start : starts) {
                if (!cards.containsKey(start.id()) && !frames.containsKey(start.id())) {
                    cancel();
                    return;
                }
            }
            if (moved) applyDrag();
        } else if (drag == Drag.WIRE) {
            WireShape held = loosened == null ? null : shapeOf(loosened.wire);
            if (pinCenter(pulled) == null || loosened != null && held == null) cancel();
            else {
                loosened = held;
                judgePins();
            }
        }
    }

    private WireShape shapeOf(GraphWire wire) {
        for (WireShape shape : wires) if (shape.wire.equals(wire)) return shape;
        return null;
    }

    private double[] pinCenter(PinRef pin) {
        NodeCard card = pin == null ? null : cards.get(pin.node());
        return card == null ? null : card.pinCenter(pin);
    }

    private WireGeometry geometry(WireShape shape) {
        double[] from = pinCenter(shape.wire.from());
        double[] to = pinCenter(shape.wire.to());
        if (shape.geometry == null || !shape.geometry.joins(from[0], from[1], to[0], to[1])) {
            shape.geometry = WireGeometry.between(from[0], from[1], to[0], to[1]);
        }
        return shape.geometry;
    }

    // View

    private UiTransform placed() {
        return view.within(UiTransform.translated(bounds().x(), bounds().y()));
    }

    /** From canvas positions to units of the screen. */
    public UiTransform canvasTransform() { return placed(); }

    public double zoom() { return view.scale(); }

    /** From far away the nodes show only their icon and title, and only they and the view can be moved. */
    private boolean far() { return view.scale() < 0.45 || view.scale() * pixels < 1; }

    /** Goes this many steps closer, or away when negative, around the middle of the canvas. */
    public void zoomBy(int count) {
        zoomBy(count, bounds().x() + bounds().width() / 2.0, bounds().y() + bounds().height() / 2.0);
    }

    /** Goes this many steps closer, or away when negative, keeping what is at this point of the screen there. */
    public void zoomBy(int count, double x, double y) {
        fitIfWanted();
        int step = Math.max(0, Math.min(steps.length - 1, ZoomSteps.nearest(steps, view.scale()) + count));
        setView(view.zoomedTo(steps[step], x - bounds().x(), y - bounds().y()));
    }

    public void resetZoom() {
        zoomBy(ZoomSteps.nearest(steps, 1) - ZoomSteps.nearest(steps, view.scale()));
    }

    /** Shows the whole graph, at 100% at most, once the canvas is on the screen. */
    public void fit() {
        fitWanted = true;
    }

    private void fitIfWanted() {
        if (!fitWanted || bounds().width() == 0) return;
        fitWanted = false;
        sync();
        int left = Integer.MAX_VALUE, top = left, right = Integer.MIN_VALUE, bottom = right;
        List<Bounds> all = new ArrayList<>();
        for (NodeCard card : cards.values()) all.add(card.bounds());
        for (Area area : frames.values()) all.add(new Bounds(area.x, area.y - FRAME_TITLE, area.width, area.height + FRAME_TITLE));
        for (Bounds each : all) {
            left = Math.min(left, each.x());
            top = Math.min(top, each.y());
            right = Math.max(right, each.right());
            bottom = Math.max(bottom, each.bottom());
        }
        int normal = ZoomSteps.nearest(steps, 1);
        if (all.isEmpty()) {
            setView(new UiTransform(40, 40, steps[normal]));
            return;
        }
        int step = normal;
        while (step > 0 && ((right - left + 44) * steps[step] > bounds().width() || (bottom - top + 48) * steps[step] > bounds().height())) step--;
        setView(new UiTransform((bounds().width() - (right - left) * steps[step]) / 2 - left * steps[step],
                (bounds().height() - (bottom - top) * steps[step]) / 2 - top * steps[step], steps[step]));
    }

    private void setView(UiTransform wanted) {
        view = new UiTransform(Math.round(wanted.x() * pixels) / (double) pixels,
                Math.round(wanted.y() * pixels) / (double) pixels, wanted.scale());
    }

    /** Zooms depend on how many pixels a unit has, which is only known while drawing. */
    private void usePixels(int now) {
        if (now == pixels) return;
        pixels = now;
        steps = ZoomSteps.of(now);
        setView(view.zoomedTo(steps[ZoomSteps.nearest(steps, view.scale())], bounds().width() / 2.0, bounds().height() / 2.0));
    }

    // Selection

    /** The selected node or frame. */
    public OptionalInt selected() { return anySelected ? OptionalInt.of(selected) : OptionalInt.empty(); }

    /** The selected wire, or null. */
    public GraphWire selectedWire() { return selectedWire; }

    /** Selects a node or a frame. */
    public void select(int id) { select(true, id, null); }

    public void clearSelection() { select(false, 0, null); }

    private void select(boolean any, int id, GraphWire wire) {
        if (any == anySelected && (!any || id == selected) && Objects.equals(wire, selectedWire)) return;
        anySelected = any;
        selected = id;
        selectedWire = wire;
        handler.selectionChanged();
    }

    // Places on the screen

    /** Where a node is on the screen, or null. */
    public Bounds nodeArea(int id) {
        sync();
        NodeCard card = cards.get(id);
        return card == null ? null : placed().toOuter(card.bounds());
    }

    /** Where to press for a pin on the screen, or null. */
    public Bounds pinArea(PinRef pin) {
        sync();
        double[] center = pinCenter(pin);
        return center == null ? null : placed().toOuter(pinBox(center));
    }

    /** Where a field is on the screen, or null while it is not drawn. */
    public Bounds fieldArea(int node, String field) {
        NodeCard card = cards.get(node);
        NodeCard.Slot slot = card == null ? null : card.field(field);
        return slot == null ? null : slotArea(card, slot);
    }

    /** Where a link of a node is on the screen, or null while it is not drawn. */
    public Bounds actionArea(int node, String action) {
        NodeCard card = cards.get(node);
        NodeCard.Slot slot = card == null ? null : card.action(action);
        return slot == null ? null : slotArea(card, slot);
    }

    /** Where the button for the next step is on the screen, or null when every such pin has a wire. */
    public Bounds nextArea(int node) {
        sync();
        NodeCard card = cards.get(node);
        Bounds next = card == null ? null : card.nextButton(linked);
        return next == null ? null : placed().toOuter(next);
    }

    private Bounds slotArea(NodeCard card, NodeCard.Slot slot) {
        Bounds at = slot.bounds();
        return placed().toOuter(new Bounds(card.x + at.x(), card.y + at.y(), at.width(), at.height()));
    }

    private static Bounds pinBox(double[] center) {
        return new Bounds((int) Math.floor(center[0]) - 7, (int) Math.floor(center[1]) - 6, 15, 13);
    }

    // What is under the pointer

    private Hit hitAt(double screenX, double screenY) {
        double x = placed().toInnerX(screenX);
        double y = placed().toInnerY(screenY);
        boolean far = far();
        if (hoveredWire != null && !far && !graph.readOnly()) {
            if (wireButton(hoveredWire, false).contains(x, y)) return new Hit(Part.WIRE_ADD, 0, null, hoveredWire, null);
            if (wireButton(hoveredWire, true).contains(x, y)) return new Hit(Part.WIRE_REMOVE, 0, null, hoveredWire, null);
        }
        List<NodeCard> order = new ArrayList<>(cards.values());
        for (int i = order.size() - 1; i >= 0; i--) {
            NodeCard card = order.get(i);
            int id = card.node.id();
            if (!far) {
                PinRef pin = pinAt(card, x, y);
                if (pin != null) return new Hit(Part.PIN, id, pin, null, null);
                if (!graph.readOnly()) {
                    Bounds next = card.nextButton(linked);
                    if (next != null && next.contains(x, y)) return new Hit(Part.NEXT, id, card.freeFlow(linked), null, null);
                }
            }
            if (!card.bounds().contains(x, y)) continue;
            NodeCard.Slot slot = far ? null : card.slotAt(x, y);
            return slot == null ? Hit.of(Part.NODE, id) : new Hit(Part.SLOT, id, null, null, slot);
        }
        double reach = Math.max(5, 4 / view.scale());
        for (int i = wires.size() - 1; i >= 0; i--) {
            WireGeometry geometry = geometry(wires.get(i));
            if (geometry.bounds((int) Math.ceil(reach)).contains(x, y) && geometry.distance(x, y) <= reach) {
                return new Hit(Part.WIRE, 0, null, wires.get(i), null);
            }
        }
        List<Area> areas = new ArrayList<>(frames.values());
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area area = areas.get(i);
            if (!graph.readOnly() && grip(area).contains(x, y)) return Hit.of(Part.FRAME_GRIP, area.frame.id());
            if (titleBar(area).contains(x, y)) return Hit.of(Part.FRAME, area.frame.id());
        }
        return Hit.BACKGROUND;
    }

    private static PinRef pinAt(NodeCard card, double x, double y) {
        for (int side = 0; side < 2; side++) {
            for (GraphPin pin : card.node.pins(side == 1)) {
                PinRef ref = new PinRef(card.node.id(), pin.id(), side == 1);
                if (pinBox(card.pinCenter(ref)).contains(x, y)) return ref;
            }
        }
        return null;
    }

    private Bounds wireButton(WireShape shape, boolean remove) {
        WireGeometry geometry = geometry(shape);
        return new Bounds((int) Math.round(geometry.x(0.5)) + (remove ? 1 : -14), (int) Math.floor(geometry.y(0.5)) - 6, 13, 13);
    }

    private static Bounds grip(Area area) {
        return new Bounds(area.x + area.width - GRIP, area.y + area.height - GRIP, GRIP, GRIP);
    }

    private int farScale() { return Math.max(1, (int) Math.round(Math.max(1, Math.round(2 * view.scale() * pixels)) / (view.scale() * pixels))); }

    private Bounds titleBar(Area area) {
        int scale = far() ? farScale() : 1;
        int height = far() ? 9 * scale + 6 : FRAME_TITLE;
        int text = Minecraft.getInstance().font.width(area.frame.title()) * scale + 12;
        return new Bounds(area.x, area.y - height, Math.min(area.width, text), height);
    }

    private void hover(double x, double y) {
        if (drag != Drag.NONE || !bounds().contains(x, y)) {
            hoveredWire = null;
            return;
        }
        Hit hit = hitAt(x, y);
        hoveredWire = hit.wire();
    }

    // Input

    @Override
    public boolean isFocusable() { return true; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!bounds().contains(mouseX, mouseY)) return false;
        if (drag != Drag.NONE) return true;
        fitIfWanted();
        sync();
        loose = null;
        hover(mouseX, mouseY);
        startX = pointerX = mouseX;
        startY = pointerY = mouseY;
        moved = false;
        dragButton = button;
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || button == GLFW.GLFW_MOUSE_BUTTON_LEFT && spaceDown()) {
            drag = Drag.VIEW;
            startView = view;
            return true;
        }
        Hit hit = hitAt(mouseX, mouseY);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (hit.part() == Part.BACKGROUND && !graph.readOnly()) request(null, null, mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) press(hit);
        return true;
    }

    private static boolean spaceDown() {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_SPACE);
    }

    private void press(Hit hit) {
        boolean editable = !graph.readOnly();
        switch (hit.part()) {
            case BACKGROUND -> clearSelection();
            case WIRE -> select(false, 0, hit.wire().wire);
            case WIRE_ADD -> request(null, hit.wire().wire, startX, startY);
            case WIRE_REMOVE -> {
                hoveredWire = null;
                handler.edit(new GraphEdit.Disconnect(hit.wire().wire));
            }
            case NEXT -> request(hit.pin(), null, startX, startY);
            case PIN -> { if (editable) pull(hit.pin()); }
            case SLOT -> {
                if (!editable || !use(hit.id(), hit.slot())) grab(hit.id(), editable);
            }
            case NODE, FRAME -> grab(hit.id(), editable);
            case FRAME_GRIP -> {
                select(hit.id());
                Area area = frames.get(hit.id());
                starts.clear();
                starts.add(new Start(hit.id(), area.width, area.height));
                drag = Drag.RESIZE;
            }
        }
    }

    private void grab(int id, boolean movable) {
        select(id);
        if (!movable) return;
        starts.clear();
        Area area = frames.get(id);
        if (area == null) {
            NodeCard card = cards.get(id);
            starts.add(new Start(id, card.x, card.y));
        } else {
            starts.add(new Start(id, area.x, area.y));
            Bounds inside = new Bounds(area.x, area.y, area.width, area.height);
            for (NodeCard card : cards.values()) {
                if (inside.contains(card.x, card.y)) starts.add(new Start(card.node.id(), card.x, card.y));
            }
            for (Area other : frames.values()) {
                if (other != area && inside.contains(other.x, other.y)) starts.add(new Start(other.frame.id(), other.x, other.y));
            }
        }
        drag = Drag.MOVE;
    }

    /** Runs a field, an arrow or a link. Returns false for a cell that is only text. */
    private boolean use(int node, NodeCard.Slot slot) {
        switch (slot.kind()) {
            case FIELD -> {
                select(node);
                edit(node, slot);
            }
            case LESS -> step(node, slot.field(), -1);
            case MORE -> step(node, slot.field(), 1);
            case ACTION -> handler.edit(new GraphEdit.RowAction(node, slot.action()));
            default -> { return false; }
        }
        return true;
    }

    private void step(int node, GraphField field, int direction) {
        double now = field.number() == null ? 0 : field.number();
        double next = field.clamp(now + direction * field.step());
        if (field.number() == null || next != now) handler.edit(new GraphEdit.SetNumber(node, field.id(), next));
    }

    private void edit(int node, NodeCard.Slot slot) {
        UiView screen = view();
        if (screen == null) return;
        GraphField field = slot.field();
        Bounds over = slotArea(cards.get(node), slot);
        if (field.options().isEmpty()) {
            screen.showOverlay(new FieldEditor(field, over, value -> handler.edit(new GraphEdit.SetNumber(node, field.id(), value))));
            return;
        }
        List<ContextMenu.Item> items = new ArrayList<>();
        for (GraphField.Option option : field.options()) {
            items.add(ContextMenu.Item.action(option.label(), () -> handler.edit(new GraphEdit.SetChoice(node, field.id(), option.value()))));
        }
        screen.showOverlay(new ContextMenu(over, items));
    }

    private void request(PinRef pin, GraphWire wire, double x, double y) {
        double canvasX = placed().toInnerX(x);
        double canvasY = placed().toInnerY(y);
        // Beside the pin there is no room for a node; it goes where the next column starts.
        if (pin != null && drag != Drag.WIRE) canvasX = pinCenter(pin)[0] + 40;
        if (pin != null && drag != Drag.WIRE) canvasY = pinCenter(pin)[1];
        handler.addRequested(new GraphPlace(snap(canvasX), snap(canvasY), pin, wire, x, y));
    }

    private static int snap(double value) { return (int) Math.round(value / SNAP) * SNAP; }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drag == Drag.NONE || button != dragButton) return false;
        sync();
        if (drag == Drag.NONE) return true;
        pointerX = mouseX;
        pointerY = mouseY;
        double threshold = drag == Drag.VIEW ? 0 : drag == Drag.WIRE ? PULL_THRESHOLD : MOVE_THRESHOLD;
        if (!moved && Math.hypot(mouseX - startX, mouseY - startY) < threshold) return true;
        moved = true;
        applyDrag();
        return true;
    }

    private void applyDrag() {
        double dx = (pointerX - startX) / view.scale();
        double dy = (pointerY - startY) / view.scale();
        switch (drag) {
            case VIEW -> setView(new UiTransform(startView.x() + pointerX - startX, startView.y() + pointerY - startY, view.scale()));
            case MOVE -> {
                // Everything moves by what the first one does, so the distances between them stay.
                int stepX = snap(starts.get(0).x() + dx) - starts.get(0).x();
                int stepY = snap(starts.get(0).y() + dy) - starts.get(0).y();
                for (Start start : starts) {
                    NodeCard card = cards.get(start.id());
                    if (card != null) {
                        card.x = start.x() + stepX;
                        card.y = start.y() + stepY;
                    } else {
                        Area area = frames.get(start.id());
                        area.x = start.x() + stepX;
                        area.y = start.y() + stepY;
                    }
                }
            }
            case RESIZE -> {
                Area area = frames.get(starts.get(0).id());
                area.width = Math.max(GraphFrame.MIN_WIDTH, snap(starts.get(0).x() + dx));
                area.height = Math.max(GraphFrame.MIN_HEIGHT, snap(starts.get(0).y() + dy));
            }
            case WIRE -> catchPin();
            default -> { }
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (drag == Drag.NONE || button != dragButton) return false;
        sync();
        Drag done = drag;
        if (done == Drag.NONE) return true;
        if (moved && (mouseX != pointerX || mouseY != pointerY)) {
            pointerX = mouseX;
            pointerY = mouseY;
            applyDrag();
        }
        if (done == Drag.WIRE) {
            dropWire();
            return true;
        }
        drag = Drag.NONE;
        if (!moved) return true;
        if (done == Drag.MOVE) {
            List<GraphEdit.Position> positions = new ArrayList<>();
            for (Start start : starts) {
                NodeCard card = cards.get(start.id());
                Area area = frames.get(start.id());
                positions.add(new GraphEdit.Position(start.id(), card == null ? area.x : card.x, card == null ? area.y : card.y));
            }
            GraphEdit.Position first = positions.get(0);
            read = false;
            if (first.x() != starts.get(0).x() || first.y() != starts.get(0).y()) handler.edit(new GraphEdit.Move(positions));
        } else if (done == Drag.RESIZE) {
            Area area = frames.get(starts.get(0).id());
            read = false;
            if (area.width != starts.get(0).x() || area.height != starts.get(0).y()) {
                handler.edit(new GraphEdit.ResizeFrame(area.frame.id(), area.width, area.height));
            }
        }
        return true;
    }

    /** Leaves the drag in progress without changing the graph. */
    private void cancel() {
        if (drag == Drag.VIEW) view = startView;
        // What was moved goes back to where the graph has it.
        if (drag == Drag.MOVE || drag == Drag.RESIZE) read = false;
        drag = Drag.NONE;
        endPull();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!bounds().contains(mouseX, mouseY)) return false;
        if (drag != Drag.NONE && drag != Drag.WIRE) return true;
        fitIfWanted();
        sync();
        if (Math.signum(scrollY) != Math.signum(wheel)) wheel = 0;
        wheel += scrollY;
        int notches = (int) wheel;
        if (notches == 0) return true;
        wheel -= notches;
        Hit hit = hitAt(mouseX, mouseY);
        if (drag == Drag.NONE && hit.part() == Part.SLOT && hit.slot().kind() == NodeCard.Kind.FIELD && hit.slot().field().stepper()
                && anySelected && selected == hit.id() && !graph.readOnly()) {
            step(hit.id(), hit.slot().field(), Integer.signum(notches));
            return true;
        }
        zoomBy(Integer.signum(notches), mouseX, mouseY);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode != GLFW.GLFW_KEY_ESCAPE || drag == Drag.NONE) return false;
        cancel();
        return true;
    }

    // Pulling wires

    private void pull(PinRef pin) {
        loosened = null;
        if (!pin.output()) {
            for (WireShape shape : wires) if (shape.wire.to().equals(pin)) loosened = shape;
        }
        pulled = loosened == null ? pin : loosened.wire.from();
        drag = Drag.WIRE;
        caught = null;
        judgePins();
    }

    /** Asks once per pull which pins take the wire, and why the others do not. */
    private void judgePins() {
        refusals.clear();
        looks.clear();
        caught = null;
        for (NodeCard card : cards.values()) {
            for (int side = 0; side < 2; side++) {
                boolean output = side == 1;
                for (GraphPin pin : card.node.pins(output)) {
                    PinRef ref = new PinRef(card.node.id(), pin.id(), output);
                    if (ref.equals(pulled)) continue;
                    Component reason;
                    if (output == pulled.output()) reason = Component.translatable(output ? "r_ui_lib.graph.two_outputs" : "r_ui_lib.graph.two_inputs");
                    else if (loosened != null && ref.equals(loosened.wire.to())) reason = null;
                    else reason = output ? graph.refusal(ref, pulled) : graph.refusal(pulled, ref);
                    if (reason != null) refusals.put(ref, reason);
                    looks.put(ref, reason == null ? NodeCard.PinLook.OFFERED : NodeCard.PinLook.REFUSED);
                }
            }
        }
    }

    private void catchPin() {
        if (caught != null) looks.put(caught, NodeCard.PinLook.OFFERED);
        caught = null;
        if (far()) return;
        double x = placed().toInnerX(pointerX);
        double y = placed().toInnerY(pointerY);
        double closest = MAGNET / Math.min(1, view.scale());
        for (Map.Entry<PinRef, NodeCard.PinLook> each : looks.entrySet()) {
            if (each.getValue() == NodeCard.PinLook.REFUSED) continue;
            double[] center = pinCenter(each.getKey());
            double distance = Math.hypot(center[0] - x, center[1] - y);
            if (distance < closest) {
                closest = distance;
                caught = each.getKey();
            }
        }
        if (caught != null) looks.put(caught, NodeCard.PinLook.CAUGHT);
    }

    private GraphWire wireTo(PinRef other) {
        return pulled.output() ? new GraphWire(pulled, other) : new GraphWire(other, pulled);
    }

    private void dropWire() {
        PinRef target = caught;
        Component refusal = null;
        boolean inTheOpen = false;
        if (moved && target == null) {
            NodeCard card = null;
            PinRef under = null;
            double x = placed().toInnerX(pointerX);
            double y = placed().toInnerY(pointerY);
            for (NodeCard each : cards.values()) {
                PinRef pin = far() ? null : pinAt(each, x, y);
                if (pin != null || each.bounds().contains(x, y)) {
                    card = each;
                    under = pin;
                }
            }
            if (under != null && refusals.containsKey(under)) refusal = refusals.get(under);
            else if (card == null) inTheOpen = bounds().contains(pointerX, pointerY);
            else if (card.node.id() != pulled.node()) {
                target = firstThatTakes(card);
                if (target == null) refusal = reasonFor(card);
            }
        }
        boolean wasMoved = moved;
        PinRef from = pulled;
        WireShape old = loosened;
        GraphWire made = target == null ? null : wireTo(target);
        GraphPlace place = inTheOpen && old == null ? new GraphPlace(snap(placed().toInnerX(pointerX)), snap(placed().toInnerY(pointerY)),
                from, null, pointerX, pointerY) : null;
        if (place != null) loose = new Loose(from, placed().toInnerX(pointerX), placed().toInnerY(pointerY));
        drag = Drag.NONE;
        endPull();
        if (!wasMoved) return;
        if (refusal != null) {
            UiView screen = view();
            if (screen != null) screen.toastHost().warning(refusal);
        } else if (made != null) {
            if (old == null) handler.edit(new GraphEdit.Connect(made));
            else if (!made.equals(old.wire)) handler.edit(new GraphEdit.Reconnect(old.wire, made));
        } else if (old != null && inTheOpen) {
            handler.edit(new GraphEdit.Disconnect(old.wire));
        } else if (place != null) {
            handler.addRequested(place);
        }
    }

    /** The first free pin of a node that takes the wire, or else the first one that does. */
    private PinRef firstThatTakes(NodeCard card) {
        PinRef taken = null;
        for (GraphPin pin : card.node.pins(!pulled.output())) {
            PinRef ref = new PinRef(card.node.id(), pin.id(), !pulled.output());
            if (looks.get(ref) == NodeCard.PinLook.REFUSED) continue;
            if (ref.output() || !linked.contains(ref)) return ref;
            if (taken == null) taken = ref;
        }
        return taken;
    }

    /** Why no pin of a node takes the wire, by the one the player most likely meant. */
    private Component reasonFor(NodeCard card) {
        List<GraphPin> pins = card.node.pins(!pulled.output());
        if (pins.isEmpty()) return Component.translatable(pulled.output() ? "r_ui_lib.graph.no_inputs" : "r_ui_lib.graph.no_outputs");
        boolean flow = cards.get(pulled.node()).node.pin(pulled.pin(), pulled.output()).type().flow();
        GraphPin meant = pins.get(0);
        for (GraphPin pin : pins) {
            if (pin.type().flow() == flow) {
                meant = pin;
                break;
            }
        }
        return refusals.get(new PinRef(card.node.id(), meant.id(), !pulled.output()));
    }

    private void endPull() {
        pulled = null;
        loosened = null;
        caught = null;
        refusals.clear();
        looks.clear();
    }

    // Tooltips

    @Override
    public Tooltip tooltipAt(double mouseX, double mouseY) {
        Component tip = null;
        if (drag == Drag.WIRE) {
            Hit hit = hitAt(mouseX, mouseY);
            if (moved && caught == null && hit.part() == Part.PIN) tip = refusals.get(hit.pin());
        } else if (drag == Drag.NONE && bounds().contains(mouseX, mouseY)) {
            Hit hit = hitAt(mouseX, mouseY);
            NodeCard card = cards.get(hit.id());
            tip = switch (hit.part()) {
                case SLOT -> hit.slot().tip();
                case NODE -> card.headerTip(placed().toInnerX(mouseX), placed().toInnerY(mouseY));
                case PIN -> {
                    GraphPin pin = card.node.pin(hit.pin().pin(), hit.pin().output());
                    yield pin.label().getString().isEmpty() ? null : pin.label();
                }
                case NEXT -> Component.translatable("r_ui_lib.graph.next");
                case WIRE_ADD -> Component.translatable("r_ui_lib.graph.insert");
                case WIRE_REMOVE -> Component.translatable("r_ui_lib.graph.remove_wire");
                default -> null;
            };
        }
        return tip == null ? tooltip() : Tooltip.of(tip);
    }

    // Drawing

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(320, 180).constrain(maxWidth, maxHeight);
    }

    @Override
    public void render(UiContext context) {
        if (bounds().width() <= 0 || bounds().height() <= 0) return;
        double scale = UiTransform.of(context.graphics().pose()).scale() * Minecraft.getInstance().getWindow().getGuiScale();
        usePixels(Math.max(1, (int) Math.round(scale)));
        fitIfWanted();
        sync();
        UiView screen = view();
        if (loose != null && (screen == null || screen.overlays().isEmpty() || pinCenter(loose.pin()) == null)) loose = null;
        hover(context.mouseX(), context.mouseY());
        GraphStyle colors = style == null ? GraphStyle.of(context.theme()) : style;
        UiTransform placed = placed();
        var pose = context.graphics().pose();
        try (UiClip ignored = UiClip.push(context, bounds())) {
            UiPaint.rect(context, bounds(), colors.background());
            drawGrid(context, colors);
            pose.pushPose();
            try {
                placed.applyTo(pose);
                drawGraph(context.withPointer(placed.toInnerX(context.mouseX()), placed.toInnerY(context.mouseY())), colors,
                        placed.toInner(bounds()), hoveredSlot(context));
            } finally {
                pose.popPose();
            }
        }
    }

    private NodeCard.Slot hoveredSlot(UiContext context) {
        if (drag != Drag.NONE || !bounds().contains(context.mouseX(), context.mouseY())) return null;
        return hitAt(context.mouseX(), context.mouseY()).slot();
    }

    private void drawGrid(UiContext context, GraphStyle colors) {
        if (!view.equals(gridView) || !bounds().equals(gridBounds) || gridColor != colors.dot()) {
            gridView = view;
            gridBounds = bounds();
            gridColor = colors.dot();
            grid.clear();
            double every = GRID * Math.max(1, view.scale());
            double left = bounds().x() + (view.x() % every + every) % every;
            double top = bounds().y() + (view.y() % every + every) % every;
            for (double y = top; y < bounds().bottom(); y += every) {
                for (double x = left; x < bounds().right(); x += every) grid.rect(x, y, x + 1, y + 1, gridColor);
            }
        }
        grid.draw(context);
    }

    private void drawGraph(UiContext context, GraphStyle colors, Bounds seen, NodeCard.Slot hovered) {
        boolean far = far();
        boolean editable = !graph.readOnly();
        for (Area area : frames.values()) if (touches(seen, area.x, area.y - 60, area.width, area.height + 60)) drawFrame(context, colors, area);
        drawWires(context, colors, seen);
        for (NodeCard card : cards.values()) {
            // Pins and the button for the next step stick out.
            if (!touches(seen, card.x - 8, card.y - 2, card.width() + 36, card.height() + 4)) continue;
            card.update(context, colors, graph);
            boolean marked = anySelected && selected == card.node.id();
            // One batch for the texts of a card instead of one for each.
            context.graphics().drawManaged(() -> {
                if (far) card.paintFar(context, colors, quads, marked, farScale());
                else card.paint(context, colors, quads, marked, linked, NodeCard.looks(looks), hovered, editable && drag != Drag.WIRE);
            });
        }
        quads.clear();
        double perUnit = view.scale() * pixels;
        if (drag == Drag.WIRE && moved) {
            double[] end = caught == null ? new double[]{context.mouseX(), context.mouseY()} : pinCenter(caught);
            ghost(pulled, end[0], end[1], perUnit);
        } else if (loose != null) {
            ghost(loose.pin(), loose.x(), loose.y(), perUnit);
        }
        if (hoveredWire != null && !far && editable) {
            for (int i = 0; i < 2; i++) {
                Bounds button = wireButton(hoveredWire, i == 1);
                boolean over = button.contains(context.mouseX(), context.mouseY());
                int line = over ? colors.selected() : colors.link();
                quads.rect(button.x(), button.y(), button.right(), button.bottom(), line);
                quads.rect(button.x() + 1, button.y() + 1, button.right() - 1, button.bottom() - 1, colors.card());
                if (i == 0) NodeCard.plus(quads, button, line);
                else for (int at = -2; at <= 2; at++) {
                    int x = button.x() + 6 + at;
                    quads.rect(x, button.y() + 6 + at, x + 1, button.y() + 7 + at, line);
                    if (at != 0) quads.rect(x, button.y() + 6 - at, x + 1, button.y() + 7 - at, line);
                }
            }
        }
        quads.draw(context);
    }

    private static boolean touches(Bounds seen, int x, int y, int width, int height) {
        return x < seen.right() && y < seen.bottom() && x + width > seen.x() && y + height > seen.y();
    }

    private void drawFrame(UiContext context, GraphStyle colors, Area area) {
        int right = area.x + area.width;
        int bottom = area.y + area.height;
        int color = area.frame.color() | 0xFF000000;
        boolean marked = anySelected && selected == area.frame.id();
        int line = marked ? colors.selected() : UiPaint.mixColor(color, 0xFF000000, 0.2);
        Bounds bar = titleBar(area);
        quads.clear();
        quads.rect(area.x, area.y, right, bottom, UiPaint.withAlpha(color, 0.07));
        quads.rect(area.x, area.y, right, area.y + 1, line);
        quads.rect(area.x, bottom - 1, right, bottom, line);
        quads.rect(area.x, area.y + 1, area.x + 1, bottom - 1, line);
        quads.rect(right - 1, area.y + 1, right, bottom - 1, line);
        quads.rect(right - GRIP, bottom - 4, right - 1, bottom - 1, line);
        quads.rect(right - 4, bottom - GRIP, right - 1, bottom - 4, line);
        quads.rect(bar.x(), bar.y(), bar.right(), bar.bottom(), UiPaint.mixColor(color, 0xFF000000, 0.45));
        quads.draw(context);
        int scale = far() ? farScale() : 1;
        var title = UiText.ellipsize(context.font(), area.frame.title(), Math.max(1, (area.width - 12) / scale));
        NodeCard.scaled(context, bar.x() + 6, bar.y() + (bar.height() - 7 * scale) / 2, scale,
                () -> NodeCard.text(context, title, 0, 0, 0xFFF6EDD8));
    }

    private void drawWires(UiContext context, GraphStyle colors, Bounds seen) {
        quads.clear();
        double perUnit = view.scale() * pixels;
        boolean pulling = drag == Drag.WIRE && moved;
        for (WireShape shape : wires) {
            if (pulling && shape == loosened) continue;
            WireGeometry geometry = geometry(shape);
            Bounds around = geometry.bounds(4);
            if (!touches(seen, around.x(), around.y(), around.width(), around.height())) continue;
            GraphWire.Look look = graph.look(shape.wire);
            boolean flow = shape.pin.type().flow();
            boolean marked = shape == hoveredWire || shape.wire.equals(selectedWire);
            double units = marked || look == GraphWire.Look.FIRED && flow ? WirePainter.FIRED : flow ? WirePainter.FLOW : WirePainter.DATA;
            double thickness = WirePainter.thickness(units, perUnit);
            int color = look == GraphWire.Look.ERROR ? colors.error() : look == GraphWire.Look.FIRED && flow ? colors.fired() : shape.pin.type().color();
            double alpha = pulling ? 0.18 : marked ? 1 : look == GraphWire.Look.DIM ? 0.45 : look == GraphWire.Look.DRAFT ? 0.9 : 1;
            color = UiPaint.withAlpha(color, alpha);
            if (look == GraphWire.Look.DRAFT) WirePainter.dashed(quads, geometry, thickness, perUnit, 5, 3, color);
            else if (look == GraphWire.Look.ERROR) WirePainter.dashed(quads, geometry, thickness, perUnit, 2, 3, color);
            else WirePainter.solid(quads, geometry, thickness, perUnit, color);
        }
        quads.draw(context);
    }

    private void ghost(PinRef pin, double x, double y, double perUnit) {
        double[] at = pinCenter(pin);
        WireGeometry geometry = pin.output() ? WireGeometry.between(at[0], at[1], x, y) : WireGeometry.between(x, y, at[0], at[1]);
        PinType type = cards.get(pin.node()).node.pin(pin.pin(), pin.output()).type();
        WirePainter.dashed(quads, geometry, WirePainter.thickness(type.flow() ? WirePainter.FLOW : WirePainter.DATA, perUnit), perUnit,
                4, 2, type.color() | 0xFF000000);
    }
}
