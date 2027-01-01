package com.radaeli.ruilib.ui.graph;

import com.mojang.blaze3d.platform.InputConstants;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.DropTarget;
import com.radaeli.ruilib.ui.Shortcut;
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
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * catches the closest pin that takes it. Dragging in the open selects what it goes over; Shift adds to the
 * selection.
 *
 * <p>With the keyboard: Tab adds after the selected node, or connects it to one that is there; Enter goes into
 * its pins, where the arrows choose one; Ctrl and an arrow goes to the node on that side. Arrows alone move the
 * selection. Copying, deleting, undoing and framing use the usual keys, and Shift, Alt and T tidy up.
 */
public class NodeCanvas extends UiComponent implements DropTarget {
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

    private static final long DOUBLE_CLICK_MILLIS = 350;
    private static final int RECENT = 8;
    private static final Shortcut ARRANGE = Shortcut.key(GLFW.GLFW_KEY_T).withShift().withAlt();
    private static final String EXISTING = "\0pin:";

    private enum Drag { NONE, VIEW, MINIMAP, MOVE, RESIZE, WIRE, LASSO }

    private static final class WireShape {
        final GraphWire wire;
        final GraphPin pin;
        WireGeometry geometry;
        /** When it last ran, or 0. */
        long firedAt;

        WireShape(GraphWire wire, GraphPin pin) {
            this.wire = wire;
            this.pin = pin;
        }
    }

    /** A frame or a note where it is shown, which differs from the graph while it is dragged. */
    private static final class Area {
        final int id;
        final Component text;
        final int color;
        final boolean note;
        int x;
        int y;
        int width;
        int height;

        Area(GraphFrame frame) { this(frame.id(), frame.title(), frame.color(), false, frame.bounds()); }

        Area(GraphNote note) { this(note.id(), note.text(), note.color(), true, note.bounds()); }

        private Area(int id, Component text, int color, boolean note, Bounds at) {
            this.id = id;
            this.text = text;
            this.color = color;
            this.note = note;
            x = at.x();
            y = at.y();
            width = at.width();
            height = at.height();
        }

        Bounds bounds() { return new Bounds(x, y, width, height); }
    }

    private record Start(int id, int x, int y) {
    }

    /** A wire dropped in the open, shown while the player chooses what goes there. */
    private record Loose(PinRef pin, double x, double y) {
    }

    /** Things on the way from where they were to where the graph has them now. */
    private record Glide(Map<Integer, Bounds> from, Map<Integer, Bounds> to, long start) {
    }

    private final UiQuads quads = new UiQuads();
    private final UiQuads grid = new UiQuads();
    private final Map<Integer, NodeCard> cards = new LinkedHashMap<>();
    /** Frames, then notes, from back to front. */
    private final Map<Integer, Area> frames = new LinkedHashMap<>();
    private final List<WireShape> wires = new ArrayList<>();
    private final Set<PinRef> linked = new HashSet<>();
    private GraphHandler handler;
    private GraphView graph;
    private GraphStyle style;
    private long revision;
    private boolean read;

    private UiTransform view = UiTransform.IDENTITY;
    private int pixels = 1;
    private double[] steps = ZoomSteps.of(1);
    private boolean fitWanted = true;
    private boolean fitSelection;
    private boolean fitReadable;
    private double wheel;
    private UiTransform gridView;
    private Bounds gridBounds;
    private int gridColor;

    private final Set<Integer> selection = new LinkedHashSet<>();
    private GraphWire selectedWire;
    /** The pin the keyboard is on, or null. */
    private PinRef cursor;
    private final List<String> recent = new ArrayList<>();
    private Bounds lastBounds = Bounds.EMPTY;
    private double mouseX = Double.NaN;
    private double mouseY = Double.NaN;
    private int clickedId;
    private long clickedAt;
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
    /** What a lasso adds to, and what comes back when it is given up. */
    private List<Integer> selectedBefore = List.of();
    private boolean lassoAdds;
    /** One of several selected was pressed: without a drag, only that one stays selected. */
    private boolean narrows;
    private PinRef pulled;
    private WireShape loosened;
    private PinRef caught;
    private final Map<PinRef, Component> refusals = new HashMap<>();
    private final Map<PinRef, NodeCard.PinLook> looks = new HashMap<>();
    private Loose loose;
    private Glide glide;
    private boolean minimap = true;
    /** While its map is dragged, so that it does not change under the pointer. */
    private Minimap heldMap;

    public NodeCanvas(GraphView graph, GraphHandler handler) {
        this.graph = Objects.requireNonNull(graph, "graph");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    /** Shows another graph, fitted to the canvas, and tells its own handler what the player does. */
    public void setGraph(GraphView graph, GraphHandler handler) {
        setGraph(graph);
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    /** Shows another graph, fitted to the canvas. */
    public void setGraph(GraphView graph) {
        cancel();
        glide = null;
        this.graph = Objects.requireNonNull(graph, "graph");
        read = false;
        cards.clear();
        clearSelection();
        fitWanted = true;
    }

    /** Colors of its own; null, the default, takes them from the theme. */
    public NodeCanvas setStyle(GraphStyle style) {
        this.style = style;
        return this;
    }

    /**
     * Whether a map of the whole graph shows in the lower right corner while part of it is out of sight.
     * It does unless told otherwise. A canvas too small for it never shows it.
     */
    public NodeCanvas setMinimap(boolean minimap) {
        this.minimap = minimap;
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
        glide = null;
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
        for (GraphNote note : graph.notes()) frames.put(note.id(), new Area(note));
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
            if (old != null) {
                shape.geometry = old.geometry;
                shape.firedAt = old.firedAt;
            }
            wires.add(shape);
            linked.add(wire.from());
            linked.add(wire.to());
        }
        if (cursor != null && pinCenter(cursor) == null) cursor = null;
        List<Integer> kept = selection.stream().filter(id -> cards.containsKey(id) || frames.containsKey(id)).toList();
        setSelection(kept, selectedWire == null || shapeOf(selectedWire) == null ? null : selectedWire);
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
        fitSelection = false;
        fitReadable = false;
    }

    /**
     * As {@link #fit}, but never so far that the text takes effort to read: a graph too large for that is shown from
     * its start. For opening a graph, and after tidying one up.
     */
    public void fitReadable() {
        fit();
        fitReadable = true;
    }

    /** Shows everything selected, at 100% at most, or the whole graph when nothing is. */
    public void fitSelection() {
        fitWanted = true;
        fitSelection = true;
        fitReadable = false;
    }

    private void fitIfWanted() {
        if (!fitWanted || bounds().width() == 0) return;
        fitWanted = false;
        sync();
        Bounds shown = content(fitSelection && !selection.isEmpty());
        int normal = ZoomSteps.nearest(steps, 1);
        if (shown == null) {
            setView(new UiTransform(40, 40, steps[normal]));
            return;
        }
        int step = normal, last = 0;
        if (fitReadable) last = Math.min(normal, ZoomSteps.readable(steps, pixels));
        while (step > last && ((shown.width() + 44) * steps[step] > bounds().width() || (shown.height() + 48) * steps[step] > bounds().height())) step--;
        double x = (shown.x() + shown.right()) / 2.0, y = (shown.y() + shown.bottom()) / 2.0;
        double left = bounds().width() / 2.0 - x * steps[step], top = bounds().height() / 2.0 - y * steps[step];
        if (fitReadable && shown.width() * steps[step] > bounds().width()) left = 22 * steps[step] - shown.x() * steps[step];
        if (fitReadable && shown.height() * steps[step] > bounds().height()) top = 24 * steps[step] - shown.y() * steps[step];
        setView(new UiTransform(left, top, steps[step]));
    }

    /** What everything takes, or only the selection; null when there is nothing. */
    private Bounds content(boolean selected) {
        int left = Integer.MAX_VALUE, top = left, right = Integer.MIN_VALUE, bottom = right;
        for (NodeCard card : cards.values()) {
            if (selected && !selection.contains(card.node.id())) continue;
            left = Math.min(left, card.x);
            top = Math.min(top, card.y);
            right = Math.max(right, card.x + card.width());
            bottom = Math.max(bottom, card.y + card.height());
        }
        for (Area area : frames.values()) {
            if (selected && !selection.contains(area.id)) continue;
            Bounds at = withTitle(area);
            left = Math.min(left, at.x());
            top = Math.min(top, at.y());
            right = Math.max(right, at.right());
            bottom = Math.max(bottom, at.bottom());
        }
        return left > right ? null : new Bounds(left, top, right - left, bottom - top);
    }

    private static Bounds withTitle(Area area) {
        return area.note ? area.bounds() : new Bounds(area.x, area.y - FRAME_TITLE, area.width, area.height + FRAME_TITLE);
    }

    /** Moves the view just enough to show a node, a frame or a note. */
    public void reveal(int id) {
        fitIfWanted();
        sync();
        Bounds at = place(id);
        if (at == null || bounds().width() == 0) return;
        double x = view.x() + shift(view.toOuterX(at.x()), view.toOuterX(at.right()), bounds().width());
        double y = view.y() + shift(view.toOuterY(at.y()), view.toOuterY(at.bottom()), bounds().height());
        setView(new UiTransform(x, y, view.scale()));
    }

    private static double shift(double start, double end, int room) {
        double margin = Math.min(12, Math.max(0, (room - (end - start)) / 2));
        if (start < margin || end - start > room) return margin - start;
        return end > room - margin ? room - margin - end : 0;
    }

    private Bounds place(int id) {
        NodeCard card = cards.get(id);
        if (card != null) return card.bounds();
        Area area = frames.get(id);
        return area == null ? null : area.bounds();
    }

    /** When a panel at the left opens or folds, the graph stays where the player sees it. */
    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds now = bounds();
        if (lastBounds.width() > 0 && now.width() != lastBounds.width() && now.right() == lastBounds.right()) {
            setView(new UiTransform(view.x() + lastBounds.x() - now.x(), view.y(), view.scale()));
        }
        lastBounds = now;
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

    // Minimap

    private Minimap map() {
        if (heldMap != null) return heldMap;
        return minimap ? Minimap.of(content(false), bounds(), placed()) : null;
    }

    private boolean overMap(double x, double y) {
        Minimap map = map();
        return map != null && map.area.contains(x, y);
    }

    /** Where the minimap is on the screen, or null while it does not show. */
    public Bounds minimapArea() {
        fitIfWanted();
        sync();
        Minimap map = map();
        return map == null ? null : map.area;
    }

    /** Takes hold of the part in sight; anywhere else, that place comes to the middle first. */
    private void pressMap(Minimap map) {
        double x = map.map.toInnerX(startX), y = map.map.toInnerY(startY);
        if (x < map.left || y < map.top || x > map.right || y > map.bottom) {
            setView(new UiTransform(bounds().width() / 2.0 - x * view.scale(), bounds().height() / 2.0 - y * view.scale(), view.scale()));
        }
        heldMap = map;
        startView = view;
        drag = Drag.MINIMAP;
    }

    // Tidying up

    /**
     * Gives the selection a tidy place, or the whole graph when less than two are selected, as one
     * {@link GraphEdit.Arrange}. {@link GraphLayout} says where things go.
     */
    public void arrange() {
        if (graph.readOnly() || drag != Drag.NONE) return;
        sync();
        boolean some = selection.size() > 1 || selection.size() == 1 && !contents(selection.iterator().next()).isEmpty();
        GraphEdit.Arrange edit = GraphLayout.arrange(graph, some ? selection() : Set.of());
        if (edit.isEmpty()) return;
        gliding(() -> handler.edit(edit));
        if (!some) {
            Bounds all = placed().toOuter(content(false));
            Bounds room = bounds();
            if (all.x() < room.x() || all.y() < room.y() || all.right() > room.right() || all.bottom() > room.bottom()) fitReadable();
        }
        fitIfWanted();
        glide(1e-9);
    }

    /** Whatever this moves goes there little by little, if the theme has transitions. */
    private void gliding(Runnable change) {
        sync();
        endGlide();
        Map<Integer, Bounds> before = new HashMap<>();
        for (int id : cards.keySet()) before.put(id, place(id));
        for (int id : frames.keySet()) before.put(id, place(id));
        change.run();
        sync();
        Map<Integer, Bounds> from = new HashMap<>();
        Map<Integer, Bounds> to = new HashMap<>();
        before.forEach((id, old) -> {
            Bounds now = place(id);
            if (now == null || now.x() == old.x() && now.y() == old.y() && (cards.containsKey(id) || now.equals(old))) return;
            from.put(id, old);
            to.put(id, now);
        });
        if (!from.isEmpty()) glide = new Glide(from, to, Util.getNanos());
    }

    private void glide(double done) {
        if (glide == null) return;
        glide.to().forEach((id, to) -> {
            Bounds from = glide.from().get(id);
            NodeCard card = cards.get(id);
            int x = between(from.x(), to.x(), done), y = between(from.y(), to.y(), done);
            if (card != null) {
                card.x = x;
                card.y = y;
                return;
            }
            Area area = frames.get(id);
            area.x = x;
            area.y = y;
            area.width = between(from.width(), to.width(), done);
            area.height = between(from.height(), to.height(), done);
        });
        if (done >= 1) glide = null;
    }

    private static int between(int from, int to, double done) { return (int) Math.round(from + (to - from) * done); }

    /** Before the player does anything else, everything is where the graph has it. */
    private void endGlide() { glide(1); }

    private void glide(UiContext context) {
        if (glide == null) return;
        double millis = context.theme().tokens().motion().transitionDurationMillis() * 1.5;
        double done = millis == 0 ? 1 : (Util.getNanos() - glide.start()) / 1e6 / millis;
        glide(done >= 1 ? 1 : context.theme().tokens().motion().easing().apply(Math.max(0, done)));
    }

    // Selection

    /** The selected node, frame or note, when it is the only one. */
    public OptionalInt selected() { return selection.size() == 1 ? OptionalInt.of(selection.iterator().next()) : OptionalInt.empty(); }

    /** Every selected node, frame and note. */
    public Set<Integer> selection() { return Set.copyOf(selection); }

    /** The selected wire, or null. */
    public GraphWire selectedWire() { return selectedWire; }

    /** The pin the keyboard is on, or null. */
    public PinRef pinCursor() { return cursor; }

    /** Selects only this node, frame or note. */
    public void select(int id) { setSelection(List.of(id), null); }

    /** Selects these nodes, frames and notes and nothing else. */
    public void select(Collection<Integer> ids) { setSelection(ids, null); }

    public void selectAll() {
        sync();
        List<Integer> all = new ArrayList<>(cards.keySet());
        all.addAll(frames.keySet());
        setSelection(all, null);
    }

    public void clearSelection() { setSelection(List.of(), null); }

    private void setSelection(Collection<Integer> ids, GraphWire wire) {
        Set<Integer> wanted = new LinkedHashSet<>(ids);
        if (wanted.equals(selection) && Objects.equals(wire, selectedWire)) return;
        selection.clear();
        selection.addAll(wanted);
        selectedWire = wire;
        if (cursor != null && !(selection.size() == 1 && selection.contains(cursor.node()))) cursor = null;
        handler.selectionChanged();
    }

    /** What starts inside a frame, which goes where the frame goes. */
    private List<Integer> contents(int frame) {
        Area area = frames.get(frame);
        if (area == null || area.note) return List.of();
        Bounds inside = area.bounds();
        List<Integer> found = new ArrayList<>();
        for (NodeCard card : cards.values()) if (inside.contains(card.x, card.y)) found.add(card.node.id());
        for (Area other : frames.values()) if (other != area && inside.contains(other.x, other.y)) found.add(other.id);
        return found;
    }

    private Set<Integer> withContents() {
        Set<Integer> all = new LinkedHashSet<>(selection);
        for (int id : selection) all.addAll(contents(id));
        return all;
    }

    // Commands, also for buttons and menus of whoever shows the canvas

    public boolean isReadOnly() { return graph.readOnly(); }

    /** Frames go with what is inside them. */
    public void copySelection() { if (!selection.isEmpty()) handler.copy(withContents()); }

    public void cutSelection() {
        if (selection.isEmpty() || graph.readOnly()) return;
        Set<Integer> all = withContents();
        handler.copy(all);
        handler.edit(new GraphEdit.Delete(all));
    }

    /** Under the pointer, or in the middle while it is elsewhere. */
    public void paste() {
        if (graph.readOnly()) return;
        double[] at = pointerOrMiddle();
        added(handler.paste(snap(at[0]), snap(at[1])));
    }

    public void duplicateSelection() { if (!selection.isEmpty() && !graph.readOnly()) added(handler.duplicate(withContents())); }

    private void added(Set<Integer> ids) {
        sync();
        if (!ids.isEmpty()) setSelection(ids, null);
    }

    /** Deletes what is selected, a wire too. */
    public void deleteSelection() {
        if (graph.readOnly()) return;
        if (selectedWire != null) handler.edit(new GraphEdit.Disconnect(selectedWire));
        else if (!selection.isEmpty()) handler.edit(new GraphEdit.Delete(selection));
    }

    /** Puts a frame around the selection. */
    public void frameSelection() {
        if (selection.isEmpty() || graph.readOnly()) return;
        int left = Integer.MAX_VALUE, top = left, right = Integer.MIN_VALUE, bottom = right;
        for (int id : selection) {
            Bounds at = frames.containsKey(id) ? withTitle(frames.get(id)) : place(id);
            left = Math.min(left, at.x());
            top = Math.min(top, at.y());
            right = Math.max(right, at.right());
            bottom = Math.max(bottom, at.bottom());
        }
        left = Math.floorDiv(left, SNAP) * SNAP - 2 * SNAP;
        top = Math.floorDiv(top, SNAP) * SNAP - 2 * SNAP;
        OptionalInt id = handler.frame(new Bounds(left, top, Math.floorDiv(right + SNAP - 1, SNAP) * SNAP + 2 * SNAP - left,
                Math.floorDiv(bottom + SNAP - 1, SNAP) * SNAP + 2 * SNAP - top));
        if (id.isPresent()) added(Set.of(id.getAsInt()));
    }

    /** Adds this where there is room, near the middle of what is in sight. */
    public void add(NodeChoice choice) {
        if (graph.readOnly()) return;
        fitIfWanted();
        sync();
        put(choice, freePlace(null, middle()), true);
    }

    /** Ids of what was added last, the latest first, to remember for the next time. */
    public List<String> recent() { return List.copyOf(recent); }

    public void setRecent(List<String> ids) {
        recent.clear();
        recent.addAll(ids);
    }

    private void put(NodeChoice choice, GraphPlace place, boolean show) {
        recent.remove(choice.id());
        recent.add(0, choice.id());
        if (recent.size() > RECENT) recent.remove(RECENT);
        OptionalInt id = handler.add(choice, place);
        if (id.isEmpty()) return;
        added(Set.of(id.getAsInt()));
        if (show) reveal(id.getAsInt());
    }

    private double[] middle() {
        return new double[]{placed().toInnerX(bounds().x() + bounds().width() / 2.0) - 64, placed().toInnerY(bounds().y() + bounds().height() / 2.0) - 32};
    }

    private double[] pointerOrMiddle() {
        return bounds().contains(mouseX, mouseY) ? new double[]{placed().toInnerX(mouseX), placed().toInnerY(mouseY)} : middle();
    }

    /** The place itself, or the first one below where a node covers no other. */
    private GraphPlace freePlace(PinRef pin, double[] at) {
        int x = snap(at[0]);
        int y = snap(at[1]);
        int left = pin != null && !pin.output() ? x - 140 : x;
        for (int tries = 0; tries < 60; tries++) {
            boolean free = true;
            for (NodeCard card : cards.values()) free &= !touches(card.bounds(), left - 8, y - 24, 156, 96);
            if (free) break;
            y += 2 * SNAP;
        }
        return new GraphPlace(x, y, pin, null, placed().toOuterX(x), placed().toOuterY(y));
    }

    // Places on the screen

    /** Where a node is on the screen, or null. */
    public Bounds nodeArea(int id) {
        sync();
        NodeCard card = cards.get(id);
        return card == null ? null : placed().toOuter(card.bounds());
    }

    /** Where a frame or a note is on the screen, the title of the frame left out, or null. */
    public Bounds frameArea(int id) {
        sync();
        Area area = frames.get(id);
        return area == null ? null : placed().toOuter(area.bounds());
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
            if (!graph.readOnly() && grip(area).contains(x, y)) return Hit.of(Part.FRAME_GRIP, area.id);
            if ((area.note ? area.bounds() : titleBar(area)).contains(x, y)) return Hit.of(Part.FRAME, area.id);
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
        int text = Minecraft.getInstance().font.width(area.text) * scale + 12;
        return new Bounds(area.x, area.y - height, Math.min(area.width, text), height);
    }

    private void hover(double x, double y) {
        if (drag != Drag.NONE || !bounds().contains(x, y) || overMap(x, y)) {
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
    public boolean capturesTab() { return !graph.readOnly(); }

    /** Whether Shift is down, which adds to the selection. */
    protected boolean shiftDown() { return Screen.hasShiftDown(); }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!bounds().contains(mouseX, mouseY)) return false;
        if (drag != Drag.NONE) return true;
        fitIfWanted();
        sync();
        endGlide();
        loose = null;
        hover(mouseX, mouseY);
        startX = pointerX = mouseX;
        startY = pointerY = mouseY;
        moved = false;
        dragButton = button;
        Minimap map = map();
        if (map != null && map.area.contains(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) pressMap(map);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || button == GLFW.GLFW_MOUSE_BUTTON_LEFT && spaceDown()) {
            drag = Drag.VIEW;
            startView = view;
            return true;
        }
        Hit hit = hitAt(mouseX, mouseY);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            openMenu(hit);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) press(hit);
        return true;
    }

    private static boolean spaceDown() {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_SPACE);
    }

    private void openMenu(Hit hit) {
        boolean editable = !graph.readOnly();
        UiView screen = view();
        if (hit.part() == Part.BACKGROUND) {
            if (editable) request(placeAt(null, null, startX, startY), false);
            return;
        }
        List<ContextMenu.Item> items = new ArrayList<>();
        if (hit.wire() != null) {
            setSelection(List.of(), hit.wire().wire);
            if (editable) items.add(item("remove_wire", Shortcut.key(GLFW.GLFW_KEY_DELETE), this::deleteSelection));
        } else {
            if (!selection.contains(hit.id())) select(hit.id());
            items.addAll(handler.menu(selection()));
            if (!items.isEmpty()) items.add(ContextMenu.Item.SEPARATOR);
            if (editable && frames.containsKey(hit.id()) && selection.size() == 1) {
                items.add(item("edit_text", Shortcut.key(GLFW.GLFW_KEY_F2), () -> editText(hit.id())));
            }
            items.add(item("copy", Shortcut.command(GLFW.GLFW_KEY_C), this::copySelection));
            if (editable) {
                items.add(item("cut", Shortcut.command(GLFW.GLFW_KEY_X), this::cutSelection));
                items.add(item("duplicate", Shortcut.command(GLFW.GLFW_KEY_D), this::duplicateSelection));
                items.add(item("frame", Shortcut.command(GLFW.GLFW_KEY_G), this::frameSelection));
                if (selection.size() > 1 || !contents(hit.id()).isEmpty()) items.add(item("arrange", ARRANGE, this::arrange));
                items.add(ContextMenu.Item.SEPARATOR);
                items.add(item("delete", Shortcut.key(GLFW.GLFW_KEY_DELETE), this::deleteSelection));
            }
        }
        if (screen != null && !items.isEmpty()) screen.showOverlay(new ContextMenu(startX, startY, items));
    }

    private static ContextMenu.Item item(String name, Shortcut shortcut, Runnable action) {
        return ContextMenu.Item.action(Component.translatable("r_ui_lib.graph." + name), action).withShortcut(shortcut);
    }

    /** The title of a frame or the text of a note, typed in its place. */
    private void editText(int id) {
        UiView screen = view();
        Area area = frames.get(id);
        if (screen == null || area == null || graph.readOnly()) return;
        Bounds at = placed().toOuter(area.note ? area.bounds() : titleBar(area));
        Bounds over = new Bounds(at.x(), at.y(), Math.max(area.note ? 180 : 120, at.width()), at.height());
        screen.showOverlay(new FieldEditor(area.text.getString(), area.note ? 200 : 48, over, view.scale(), text -> !text.isBlank(),
                text -> handler.edit(new GraphEdit.SetText(id, text.strip()))));
    }

    private void press(Hit hit) {
        boolean editable = !graph.readOnly();
        boolean shift = shiftDown();
        narrows = false;
        long now = Util.getMillis();
        boolean twice = hit.part() == Part.FRAME && hit.id() == clickedId && now - clickedAt <= DOUBLE_CLICK_MILLIS;
        clickedId = hit.part() == Part.FRAME ? hit.id() : 0;
        clickedAt = twice ? 0 : now;
        if (twice && editable && !shift) {
            select(hit.id());
            editText(hit.id());
            return;
        }
        if (shift && (hit.part() == Part.NODE || hit.part() == Part.SLOT || hit.part() == Part.FRAME)) {
            Set<Integer> wanted = new LinkedHashSet<>(selection);
            if (!wanted.remove(hit.id())) wanted.add(hit.id());
            setSelection(wanted, null);
            if (editable && wanted.contains(hit.id())) grab(hit.id());
            return;
        }
        switch (hit.part()) {
            case BACKGROUND -> {
                selectedBefore = List.copyOf(selection);
                lassoAdds = shift;
                if (!shift) clearSelection();
                drag = Drag.LASSO;
            }
            case WIRE -> setSelection(List.of(), hit.wire().wire);
            case WIRE_ADD -> request(placeAt(null, hit.wire().wire, startX, startY), false);
            case WIRE_REMOVE -> {
                hoveredWire = null;
                handler.edit(new GraphEdit.Disconnect(hit.wire().wire));
            }
            case NEXT -> request(placeAt(hit.pin(), null, startX, startY), false);
            case PIN -> { if (editable) pull(hit.pin()); }
            case SLOT -> {
                if (!editable || !use(hit.id(), hit.slot())) take(hit.id(), editable);
            }
            case NODE, FRAME -> take(hit.id(), editable);
            case FRAME_GRIP -> {
                select(hit.id());
                Area area = frames.get(hit.id());
                starts.clear();
                starts.add(new Start(hit.id(), area.width, area.height));
                drag = Drag.RESIZE;
            }
        }
    }

    private void take(int id, boolean movable) {
        narrows = selection.contains(id) && selection.size() > 1;
        if (!narrows) select(id);
        if (movable) grab(id);
        else if (narrows) select(id);
    }

    /** Holds the selection by one of its parts, for a drag. */
    private void grab(int id) {
        Set<Integer> held = new LinkedHashSet<>();
        held.add(id);
        held.addAll(withContents());
        starts.clear();
        for (int each : held) {
            Bounds at = place(each);
            starts.add(new Start(each, at.x(), at.y()));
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
        if (field.text() != null) {
            screen.showOverlay(new FieldEditor(field.text(), field.maxLength(), over, view.scale(), text -> true,
                    text -> handler.edit(new GraphEdit.SetFieldText(node, field.id(), text))));
            return;
        }
        if (field.options().isEmpty()) {
            screen.showOverlay(FieldEditor.number(field, over, view.scale(), value -> handler.edit(new GraphEdit.SetNumber(node, field.id(), value))));
            return;
        }
        List<ContextMenu.Item> items = new ArrayList<>();
        for (GraphField.Option option : field.options()) {
            items.add(ContextMenu.Item.action(option.label(), () -> handler.edit(new GraphEdit.SetChoice(node, field.id(), option.value()))));
        }
        screen.showOverlay(new ContextMenu(over, items));
    }

    /** Lets the player choose what goes there. With the keyboard, pins of nodes that are there can be chosen too. */
    private void request(GraphPlace place, boolean keyboard) {
        UiView screen = view();
        if (screen == null || graph.readOnly()) return;
        List<NodeChoice> choices = new ArrayList<>(handler.choices(place));
        Map<String, PinRef> existing = new HashMap<>();
        if (keyboard && place.pin() != null) addExisting(place.pin(), choices, existing);
        if (choices.isEmpty()) {
            loose = null;
            screen.toastHost().info(Component.translatable("r_ui_lib.graph.none_fits"));
            return;
        }
        screen.showOverlay(new NodePicker(place.screenX(), place.screenY(), choices, choice -> {
            PinRef end = existing.get(choice.id());
            if (end == null) {
                put(choice, place, keyboard);
                return;
            }
            handler.edit(new GraphEdit.Connect(place.pin().output() ? new GraphWire(place.pin(), end) : new GraphWire(end, place.pin())));
            sync();
            select(end.node());
            reveal(end.node());
        }).setRecent(recent));
    }

    private void addExisting(PinRef pin, List<NodeChoice> choices, Map<String, PinRef> existing) {
        for (NodeCard card : cards.values()) {
            for (GraphPin each : card.node.pins(!pin.output())) {
                PinRef end = new PinRef(card.node.id(), each.id(), !pin.output());
                // An input that has a wire would lose it without a word.
                if (!end.output() && linked.contains(end) || each.missing()) continue;
                if ((pin.output() ? graph.refusal(pin, end) : graph.refusal(end, pin)) != null) continue;
                String id = EXISTING + end.node() + ':' + end.pin();
                existing.put(id, end);
                choices.add(NodeChoice.of(id, card.node.title(), Component.translatable("r_ui_lib.graph.existing"))
                        .withDetail(each.label().getString().isEmpty() ? Component.empty() : Component.literal("\u2192 ").append(each.label()))
                        .withIcon(card.node.icon(), card.node.iconColor()));
            }
        }
    }

    /** The id under which a {@link NodePicker} opened with the keyboard lists a pin that is there. */
    public static String choiceOf(PinRef pin) { return EXISTING + pin.node() + ':' + pin.pin(); }

    private GraphPlace placeAt(PinRef pin, GraphWire wire, double x, double y) {
        double canvasX = placed().toInnerX(x);
        double canvasY = placed().toInnerY(y);
        // Beside the pin there is no room for a node; it goes where the next column starts.
        if (pin != null) canvasX = pinCenter(pin)[0] + 40;
        if (pin != null) canvasY = pinCenter(pin)[1];
        return new GraphPlace(snap(canvasX), snap(canvasY), pin, wire, x, y);
    }

    static int snap(double value) { return (int) Math.round(value / SNAP) * SNAP; }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drag == Drag.NONE || button != dragButton) return false;
        sync();
        if (drag == Drag.NONE) return true;
        pointerX = mouseX;
        pointerY = mouseY;
        double threshold = drag == Drag.VIEW || drag == Drag.MINIMAP ? 0 : drag == Drag.WIRE ? PULL_THRESHOLD : MOVE_THRESHOLD;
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
            case MINIMAP -> {
                double by = view.scale() / heldMap.map.scale();
                setView(new UiTransform(startView.x() - (pointerX - startX) * by, startView.y() - (pointerY - startY) * by, view.scale()));
            }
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
            case LASSO -> {
                Set<Integer> caught = new LinkedHashSet<>(lassoAdds ? selectedBefore : List.of());
                Bounds area = placed().toInner(lasso());
                for (NodeCard card : cards.values()) if (touches(area, card.x, card.y, card.width(), card.height())) caught.add(card.node.id());
                for (Area each : frames.values()) {
                    // A frame is caught whole, so that its nodes can be selected without it.
                    Bounds at = each.bounds();
                    boolean whole = area.contains(at.x(), at.y()) && area.contains(at.right() - 1, at.bottom() - 1);
                    if (each.note ? touches(area, at.x(), at.y(), at.width(), at.height()) : whole) caught.add(each.id);
                }
                setSelection(caught, null);
            }
            default -> { }
        }
    }

    /** The area of the lasso on the screen, at least a unit wide. */
    private Bounds lasso() {
        int left = (int) Math.floor(Math.min(startX, pointerX));
        int top = (int) Math.floor(Math.min(startY, pointerY));
        return new Bounds(left, top, (int) Math.ceil(Math.max(startX, pointerX)) - left + 1, (int) Math.ceil(Math.max(startY, pointerY)) - top + 1);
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
        heldMap = null;
        if (!moved) {
            if (done == Drag.MOVE && narrows) select(starts.get(0).id());
            return true;
        }
        if (done == Drag.MOVE) {
            List<GraphEdit.Position> positions = new ArrayList<>();
            for (Start start : starts) {
                NodeCard card = cards.get(start.id());
                Area area = frames.get(start.id());
                positions.add(new GraphEdit.Position(start.id(), card == null ? area.x : card.x, card == null ? area.y : card.y));
            }
            GraphEdit.Position first = positions.get(0);
            read = false;
            if (first.x() != starts.get(0).x() || first.y() != starts.get(0).y()) handler.edit(new GraphEdit.Move(positions, false));
        } else if (done == Drag.RESIZE) {
            Area area = frames.get(starts.get(0).id());
            read = false;
            if (area.width != starts.get(0).x() || area.height != starts.get(0).y()) {
                handler.edit(new GraphEdit.Resize(area.id, area.width, area.height));
            }
        }
        return true;
    }

    /** Leaves the drag in progress without changing the graph. */
    private void cancel() {
        if (drag == Drag.VIEW || drag == Drag.MINIMAP) view = startView;
        heldMap = null;
        // What was moved goes back to where the graph has it.
        if (drag == Drag.MOVE || drag == Drag.RESIZE) read = false;
        boolean lasso = drag == Drag.LASSO;
        drag = Drag.NONE;
        if (lasso) setSelection(selectedBefore, null);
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
        if (overMap(mouseX, mouseY)) {
            zoomBy(Integer.signum(notches));
            return true;
        }
        Hit hit = hitAt(mouseX, mouseY);
        if (drag == Drag.NONE && hit.part() == Part.SLOT && hit.slot().kind() == NodeCard.Kind.FIELD && hit.slot().field().stepper()
                && selection.contains(hit.id()) && !graph.readOnly()) {
            step(hit.id(), hit.slot().field(), Integer.signum(notches));
            return true;
        }
        zoomBy(Integer.signum(notches), mouseX, mouseY);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (drag != Drag.NONE) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) cancel();
            return true;
        }
        fitIfWanted();
        sync();
        endGlide();
        if (Shortcut.command(GLFW.GLFW_KEY_A).matches(keyCode, modifiers)) selectAll();
        else if (Shortcut.command(GLFW.GLFW_KEY_C).matches(keyCode, modifiers)) copySelection();
        else if (Shortcut.command(GLFW.GLFW_KEY_X).matches(keyCode, modifiers)) cutSelection();
        else if (Shortcut.command(GLFW.GLFW_KEY_V).matches(keyCode, modifiers)) paste();
        else if (Shortcut.command(GLFW.GLFW_KEY_D).matches(keyCode, modifiers)) duplicateSelection();
        else if (Shortcut.command(GLFW.GLFW_KEY_G).matches(keyCode, modifiers)) frameSelection();
        else if (Shortcut.command(GLFW.GLFW_KEY_Z).matches(keyCode, modifiers)) { if (!graph.readOnly()) gliding(handler::undo); }
        else if (Shortcut.command(GLFW.GLFW_KEY_Y).matches(keyCode, modifiers)
                || Shortcut.command(GLFW.GLFW_KEY_Z).withShift().matches(keyCode, modifiers)) { if (!graph.readOnly()) gliding(handler::redo); }
        else if (ARRANGE.matches(keyCode, modifiers)) arrange();
        else if (Shortcut.key(GLFW.GLFW_KEY_1).matches(keyCode, modifiers)) fit();
        else if (Shortcut.key(GLFW.GLFW_KEY_2).matches(keyCode, modifiers)) fitSelection();
        else {
            int dx = keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 0;
            int dy = keyCode == GLFW.GLFW_KEY_DOWN ? 1 : keyCode == GLFW.GLFW_KEY_UP ? -1 : 0;
            if (dx != 0 || dy != 0) return arrow(dx, dy, modifiers);
            return plainKey(keyCode, modifiers);
        }
        return true;
    }

    private boolean plainKey(int keyCode, int modifiers) {
        if ((modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER | GLFW.GLFW_MOD_SHIFT)) != 0) return false;
        boolean editable = !graph.readOnly();
        switch (keyCode) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (cursor != null) cursor = null;
                else if (selection.isEmpty() && selectedWire == null) return false;
                else clearSelection();
            }
            case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor == null) deleteSelection();
                else if (editable) dropWireOf(cursor);
            }
            case GLFW.GLFW_KEY_TAB -> addWithKeyboard();
            case GLFW.GLFW_KEY_F2 -> { if (selection.size() == 1) editText(selection.iterator().next()); }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (cursor != null) addWithKeyboard();
                else if (selection.size() != 1) return false;
                else if (cards.containsKey(selection.iterator().next())) cursor = firstPin(cards.get(selection.iterator().next()));
                else editText(selection.iterator().next());
            }
            default -> { return false; }
        }
        return true;
    }

    /** The next step, or else the first value it gives, or else what it takes. */
    private PinRef firstPin(NodeCard card) {
        PinRef flow = card.freeFlow(linked);
        if (flow != null) return flow;
        for (int side = 1; side >= 0; side--) {
            for (GraphPin pin : card.node.pins(side == 1)) {
                PinRef ref = new PinRef(card.node.id(), pin.id(), side == 1);
                if (!pin.type().flow() || !linked.contains(ref)) return ref;
            }
        }
        return null;
    }

    private void addWithKeyboard() {
        if (graph.readOnly()) return;
        PinRef pin = cursor;
        if (pin == null && selection.size() == 1 && cards.containsKey(selection.iterator().next())) pin = firstPin(cards.get(selection.iterator().next()));
        if (pin == null) {
            GraphPlace place = freePlace(null, pointerOrMiddle());
            request(place, true);
            return;
        }
        double[] center = pinCenter(pin);
        GraphPlace place = freePlace(pin, new double[]{center[0] + (pin.output() ? 40 : -40), center[1]});
        request(new GraphPlace(place.x(), place.y(), pin, null, placed().toOuterX(center[0] + (pin.output() ? 12 : -12)), placed().toOuterY(center[1])), true);
        if (view() != null && !view().overlays().isEmpty()) loose = new Loose(pin, place.x(), place.y());
    }

    /** An output with several wires keeps them: which one is meant is not clear. */
    private void dropWireOf(PinRef pin) {
        List<WireShape> held = wires.stream().filter(shape -> shape.wire.from().equals(pin) || shape.wire.to().equals(pin)).toList();
        if (held.size() == 1) handler.edit(new GraphEdit.Disconnect(held.get(0).wire));
    }

    private boolean arrow(int dx, int dy, int modifiers) {
        boolean command = (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        if (command) {
            goTo(dx, dy);
        } else if (cursor != null) {
            movePin(dx, dy);
        } else if (selection.isEmpty()) {
            return false;
        } else if (!graph.readOnly()) {
            List<GraphEdit.Position> positions = new ArrayList<>();
            for (int id : withContents()) {
                Bounds at = place(id);
                positions.add(new GraphEdit.Position(id, at.x() + dx * SNAP, at.y() + dy * SNAP));
            }
            handler.edit(new GraphEdit.Move(positions, true));
        }
        return true;
    }

    private void movePin(int dx, int dy) {
        NodeCard card = cards.get(cursor.node());
        List<GraphPin> pins = card.node.pins(cursor.output());
        if (dy != 0) {
            int index = 0;
            while (!pins.get(index).id().equals(cursor.pin())) index++;
            cursor = new PinRef(cursor.node(), pins.get(Math.floorMod(index + dy, pins.size())).id(), cursor.output());
        } else if (cursor.output() != dx > 0) {
            PinRef closest = null;
            for (GraphPin pin : card.node.pins(dx > 0)) {
                PinRef each = new PinRef(cursor.node(), pin.id(), dx > 0);
                if (closest == null || Math.abs(pinCenter(each)[1] - pinCenter(cursor)[1]) < Math.abs(pinCenter(closest)[1] - pinCenter(cursor)[1])) closest = each;
            }
            if (closest != null) cursor = closest;
        }
    }

    /** Selects the closest node on that side of the selected one, or the first of all. */
    private void goTo(int dx, int dy) {
        if (cards.isEmpty()) return;
        NodeCard from = selection.size() == 1 ? cards.get(selection.iterator().next()) : null;
        NodeCard best = from == null ? cards.values().iterator().next() : null;
        double closest = Double.MAX_VALUE;
        for (NodeCard card : cards.values()) {
            if (from == null || card == from) continue;
            double x = card.x + card.width() / 2.0 - from.x - from.width() / 2.0;
            double y = card.y + card.height() / 2.0 - from.y - from.height() / 2.0;
            double ahead = x * dx + y * dy;
            double distance = ahead + 2 * Math.abs(dx != 0 ? y : x);
            if (ahead > 0 && distance < closest) {
                closest = distance;
                best = card;
            }
        }
        if (best == null) return;
        select(best.node.id());
        reveal(best.node.id());
    }

    // Dropping from a palette

    @Override
    public boolean drop(Object payload, double mouseX, double mouseY) {
        if (!(payload instanceof NodeChoice choice) || graph.readOnly() || !bounds().contains(mouseX, mouseY)) return false;
        fitIfWanted();
        sync();
        Hit hit = hitAt(mouseX, mouseY);
        if (hit.wire() != null) {
            GraphPlace onWire = placeAt(null, hit.wire().wire, mouseX, mouseY);
            for (NodeChoice each : handler.choices(onWire)) {
                if (each.id().equals(choice.id())) {
                    put(each, onWire, false);
                    return true;
                }
            }
        }
        put(choice, new GraphPlace(snap(placed().toInnerX(mouseX) - 16), snap(placed().toInnerY(mouseY) - 12), null, null, mouseX, mouseY), false);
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
        PinRef refused = null;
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
            if (under != null && refusals.containsKey(under)) refused = under;
            else if (card == null) inTheOpen = bounds().contains(pointerX, pointerY);
            else if (card.node.id() != pulled.node()) {
                target = firstThatTakes(card);
                if (target == null) refused = meantIn(card);
                if (target == null && refused == null) {
                    refusal = Component.translatable(pulled.output() ? "r_ui_lib.graph.no_inputs" : "r_ui_lib.graph.no_outputs");
                }
            }
            if (refused != null) refusal = refusals.get(refused);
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
        if (refused != null && refused.output() != from.output() && !graph.readOnly() && handler.refused(
                from.output() ? from : refused, from.output() ? refused : from, pointerX, pointerY)) return;
        if (refusal != null) {
            UiView screen = view();
            if (screen != null) screen.toastHost().warning(refusal);
        } else if (made != null) {
            if (old == null) handler.edit(new GraphEdit.Connect(made));
            else if (!made.equals(old.wire)) handler.edit(new GraphEdit.Reconnect(old.wire, made));
        } else if (old != null && inTheOpen) {
            handler.edit(new GraphEdit.Disconnect(old.wire));
        } else if (place != null) {
            request(place, false);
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

    /** The pin the player most likely meant on a node where none takes the wire, or null when it has none on that side. */
    private PinRef meantIn(NodeCard card) {
        List<GraphPin> pins = card.node.pins(!pulled.output());
        if (pins.isEmpty()) return null;
        boolean flow = cards.get(pulled.node()).node.pin(pulled.pin(), pulled.output()).type().flow();
        GraphPin meant = pins.get(0);
        for (GraphPin pin : pins) {
            if (pin.type().flow() == flow) {
                meant = pin;
                break;
            }
        }
        return new PinRef(card.node.id(), meant.id(), !pulled.output());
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
        } else if (drag == Drag.NONE && bounds().contains(mouseX, mouseY) && !overMap(mouseX, mouseY)) {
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
        glide(context);
        UiView screen = view();
        if (loose != null && (screen == null || screen.overlays().isEmpty() || pinCenter(loose.pin()) == null)) loose = null;
        mouseX = context.mouseX();
        mouseY = context.mouseY();
        hover(mouseX, mouseY);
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
            if (drag == Drag.LASSO && moved) {
                UiPaint.rect(context, lasso(), UiPaint.withAlpha(colors.selected(), 0.13));
                UiPaint.outline(context, lasso(), colors.selected());
            }
            drawMap(context, colors);
        }
    }

    private void drawMap(UiContext context, GraphStyle colors) {
        // While dragged the map stays, and only the part in sight moves over it.
        Minimap map = map();
        if (map == null) return;
        Bounds area = map.area;
        UiTransform to = map.map;
        quads.clear();
        quads.rect(area.x(), area.y(), area.right(), area.bottom(), colors.border());
        quads.rect(area.x() + 1, area.y() + 1, area.right() - 1, area.bottom() - 1, colors.background());
        double pixel = 1.0 / pixels;
        for (Area each : frames.values()) {
            double left = to.toOuterX(each.x), top = to.toOuterY(each.y), right = to.toOuterX(each.x + each.width), bottom = to.toOuterY(each.y + each.height);
            int color = selection.contains(each.id) ? colors.selected() : UiPaint.mixColor(each.color | 0xFF000000, colors.background(), 0.5);
            quads.rect(left, top, right, bottom, each.note ? color : UiPaint.withAlpha(color, 0.35));
        }
        for (NodeCard card : cards.values()) {
            double left = to.toOuterX(card.x), top = to.toOuterY(card.y);
            quads.rect(left, top, Math.max(left + 1.5, to.toOuterX(card.x + card.width())), Math.max(top + 1.5, to.toOuterY(card.y + card.height())),
                    selection.contains(card.node.id()) ? colors.selected() : card.node.iconColor() | 0xFF000000);
        }
        UiTransform now = placed();
        double left = Math.max(area.x() + 1, to.toOuterX(now.toInnerX(bounds().x()))), top = Math.max(area.y() + 1, to.toOuterY(now.toInnerY(bounds().y())));
        double right = Math.min(area.right() - 1, to.toOuterX(now.toInnerX(bounds().right()))), bottom = Math.min(area.bottom() - 1, to.toOuterY(now.toInnerY(bounds().bottom())));
        double line = Math.max(1, Math.round(pixels / 2.0)) * pixel;
        quads.rect(left, top, right, bottom, UiPaint.withAlpha(colors.text(), 0.08));
        quads.rect(left, top, right, top + line, colors.text());
        quads.rect(left, bottom - line, right, bottom, colors.text());
        quads.rect(left, top + line, left + line, bottom - line, colors.text());
        quads.rect(right - line, top + line, right, bottom - line, colors.text());
        quads.draw(context);
    }

    private NodeCard.Slot hoveredSlot(UiContext context) {
        if (drag != Drag.NONE || !bounds().contains(context.mouseX(), context.mouseY()) || overMap(context.mouseX(), context.mouseY())) return null;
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
        Map<PinRef, NodeCard.PinLook> shown = cursor == null || drag == Drag.WIRE ? looks : Map.of(cursor, NodeCard.PinLook.CAUGHT);
        for (Area area : frames.values()) if (touches(seen, area.x, area.y - 60, area.width, area.height + 60)) {
            if (area.note) drawNote(context, colors, area);
            else drawFrame(context, colors, area);
        }
        drawWires(context, colors, seen);
        for (NodeCard card : cards.values()) {
            // Pins and the button for the next step stick out.
            if (!touches(seen, card.x - 8, card.y - 2, card.width() + 36, card.height() + 4)) continue;
            card.update(context, colors, graph);
            boolean marked = selection.contains(card.node.id());
            // One batch for the texts of a card instead of one for each.
            context.graphics().drawManaged(() -> {
                if (far) card.paintFar(context, colors, quads, marked, farScale());
                else card.paint(context, colors, quads, marked, linked, NodeCard.looks(shown), hovered, editable && drag != Drag.WIRE);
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
        int color = area.color | 0xFF000000;
        boolean marked = selection.contains(area.id);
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
        var title = UiText.ellipsize(context.font(), area.text, Math.max(1, (area.width - 12) / scale));
        NodeCard.scaled(context, bar.x() + 6, bar.y() + (bar.height() - 7 * scale) / 2, scale,
                () -> NodeCard.text(context, title, 0, 0, 0xFFF6EDD8));
    }

    private void drawNote(UiContext context, GraphStyle colors, Area area) {
        int right = area.x + area.width;
        int bottom = area.y + area.height;
        int paper = area.color | 0xFF000000;
        int ink = UiPaint.mixColor(paper, 0xFF000000, 0.78);
        boolean marked = selection.contains(area.id);
        int edge = marked ? 2 : 1;
        quads.clear();
        quads.rect(area.x + 2, area.y + 2, right + 2, bottom + 2, colors.shadow());
        quads.rect(area.x, area.y, right, bottom, marked ? colors.selected() : UiPaint.mixColor(paper, 0xFF000000, 0.35));
        quads.rect(area.x + edge, area.y + edge, right - edge, bottom - edge, paper);
        for (int i = 0; i < 3; i++) quads.rect(right - 3 - 2 * i, bottom - 4, right - 2 - 2 * i, bottom - 3, ink);
        quads.draw(context);
        // From far away it is only a color, as the rows of a node are.
        if (far()) return;
        var lines = context.font().split(area.text, area.width - 14);
        int room = Math.max(1, (area.height - 10) / 10);
        for (int i = 0; i < Math.min(room, lines.size()); i++) NodeCard.text(context, lines.get(i), area.x + 7, area.y + 6 + i * 10, ink);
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
            double glow = flow ? glow(shape, look, context) : 0;
            double units = marked || glow > 0.5 ? WirePainter.FIRED : flow ? WirePainter.FLOW : WirePainter.DATA;
            double thickness = WirePainter.thickness(units, perUnit);
            int color = look == GraphWire.Look.ERROR ? colors.error() : UiPaint.mixColor(shape.pin.type().color() | 0xFF000000, colors.fired(), glow);
            double alpha = pulling ? 0.18 : marked ? 1 : look == GraphWire.Look.DIM ? 0.45 : look == GraphWire.Look.DRAFT ? 0.9 : 1;
            color = UiPaint.withAlpha(color, alpha);
            if (look == GraphWire.Look.DRAFT) WirePainter.dashed(quads, geometry, thickness, perUnit, 5, 3, color);
            else if (look == GraphWire.Look.ERROR) WirePainter.dashed(quads, geometry, thickness, perUnit, 2, 3, color);
            else WirePainter.solid(quads, geometry, thickness, perUnit, color);
        }
        quads.draw(context);
    }

    /**
     * From 1 when what runs has just gone through the wire, down to 0. A player who asked the game for fewer
     * flashes gets none, and a theme without transitions has no fading.
     */
    private double glow(WireShape shape, GraphWire.Look look, UiContext context) {
        if (Minecraft.getInstance().options.hideLightningFlash().get()) return 0;
        long now = Util.getNanos();
        if (look == GraphWire.Look.FIRED) {
            shape.firedAt = now;
            return 1;
        }
        double millis = context.theme().tokens().motion().transitionDurationMillis() * 2.0;
        if (shape.firedAt == 0 || millis == 0) return 0;
        return Math.max(0, 1 - (now - shape.firedAt) / 1e6 / millis);
    }

    private void ghost(PinRef pin, double x, double y, double perUnit) {
        double[] at = pinCenter(pin);
        WireGeometry geometry = pin.output() ? WireGeometry.between(at[0], at[1], x, y) : WireGeometry.between(x, y, at[0], at[1]);
        PinType type = cards.get(pin.node()).node.pin(pin.pin(), pin.output()).type();
        WirePainter.dashed(quads, geometry, WirePainter.thickness(type.flow() ? WirePainter.FLOW : WirePainter.DATA, perUnit), perUnit,
                4, 2, type.color() | 0xFF000000);
    }
}
