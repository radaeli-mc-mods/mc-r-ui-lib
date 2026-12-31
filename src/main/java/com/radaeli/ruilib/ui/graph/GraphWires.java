package com.radaeli.ruilib.ui.graph;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** What happens to wires when nodes are copied or deleted, for whoever owns the graph. */
public final class GraphWires {
    private GraphWires() {
    }

    /** The wires with both ends in these nodes, which a copy takes along. */
    public static List<GraphWire> inside(Collection<GraphWire> wires, Set<Integer> nodes) {
        return wires.stream().filter(wire -> nodes.contains(wire.from().node()) && nodes.contains(wire.to().node())).toList();
    }

    /** The wires with no end in these nodes, which stay when the nodes go. */
    public static List<GraphWire> without(Collection<GraphWire> wires, Set<Integer> nodes) {
        return wires.stream().filter(wire -> !nodes.contains(wire.from().node()) && !nodes.contains(wire.to().node())).toList();
    }

    /** The same wire between the copies of its nodes. */
    public static GraphWire renamed(GraphWire wire, Map<Integer, Integer> ids) {
        return new GraphWire(PinRef.output(ids.get(wire.from().node()), wire.from().pin()), PinRef.input(ids.get(wire.to().node()), wire.to().pin()));
    }

    /**
     * New wires that keep the order of execution when these nodes are deleted: what ran before them runs
     * what ran after them. A node with several next steps leaves its place open, since none of them is
     * the obvious one.
     *
     * @param flow tells the wires that say what runs next from those that carry data
     */
    public static List<GraphWire> bridges(Collection<GraphWire> wires, Set<Integer> removed, Predicate<GraphWire> flow) {
        List<GraphWire> bridges = new ArrayList<>();
        for (GraphWire wire : wires) {
            if (!flow.test(wire) || removed.contains(wire.from().node()) || !removed.contains(wire.to().node())) continue;
            PinRef end = wire.to();
            Set<Integer> seen = new HashSet<>();
            while (end != null && removed.contains(end.node()) && seen.add(end.node())) {
                int node = end.node();
                List<GraphWire> next = wires.stream().filter(each -> each.from().node() == node && flow.test(each)).toList();
                end = next.size() == 1 ? next.get(0).to() : null;
            }
            if (end != null && !removed.contains(end.node())) bridges.add(new GraphWire(wire.from(), end));
        }
        return bridges;
    }
}
