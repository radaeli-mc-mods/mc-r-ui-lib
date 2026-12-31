package com.radaeli.ruilib.ui.graph;

import net.minecraft.network.chat.Component;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class GraphEditingTest {
    private static GraphWire run(int from, int to) { return new GraphWire(PinRef.output(from, "then"), PinRef.input(to, "run")); }

    private static GraphWire data(int from, int to) { return new GraphWire(PinRef.output(from, "out"), PinRef.input(to, "in")); }

    private static List<GraphWire> bridges(List<GraphWire> wires, Integer... removed) {
        return GraphWires.bridges(wires, Set.of(removed), wire -> wire.from().pin().equals("then"));
    }

    @Test public void deletingJoinsTheOrder() {
        List<GraphWire> line = List.of(run(1, 2), run(2, 3), run(3, 4), data(1, 2), data(2, 3));
        assertEquals(List.of(run(1, 3)), bridges(line, 2));
        assertEquals(List.of(run(1, 4)), bridges(line, 2, 3));
        assertEquals(List.of(), bridges(line, 1));
        assertEquals(List.of(), bridges(line, 4));
        assertEquals(List.of(run(3, 4)), GraphWires.without(line, Set.of(2)));
    }

    @Test public void severalNextStepsStayOpen() {
        assertEquals(List.of(), bridges(List.of(run(1, 2), run(2, 3), run(2, 4)), 2));
        // What cannot happen in a flow must not hang either.
        assertEquals(List.of(), bridges(List.of(run(1, 2), run(2, 3), run(3, 2)), 2, 3));
    }

    @Test public void copiesTakeTheWiresBetweenThem() {
        List<GraphWire> wires = List.of(run(1, 2), data(2, 3), run(3, 4));
        assertEquals(List.of(data(2, 3)), GraphWires.inside(wires, Set.of(2, 3)));
        assertEquals(data(12, 13), GraphWires.renamed(data(2, 3), Map.of(2, 12, 3, 13)));
    }

    private static NodeChoice choice(String label, String keywords) {
        return NodeChoice.of(label, Component.literal(label), Component.literal("Valores")).withKeywords(keywords);
    }

    private static List<String> found(String query) {
        List<NodeChoice> all = List.of(choice("Nível do tanque", "fuel"), choice("Sequência", "ordem"), choice("Remapear", "escala nível"), choice("Tanque", ""));
        return ChoiceSearch.find(all, query).stream().map(NodeChoice::id).toList();
    }

    @Test public void searchForgivesAccentsAndCase() {
        assertEquals(List.of("Sequência"), found("SEQUENCIA"));
        assertEquals(List.of("Sequência"), found("sequê"));
        assertEquals(List.of("Nível do tanque", "Remapear"), found("nivel"));
        assertEquals(List.of("Tanque", "Nível do tanque"), found("tanque"));
        assertEquals(List.of("Nível do tanque"), found("tanque nivel"));
        assertEquals(List.of(), found("altitude"));
        assertEquals(4, found("valores").size());
    }
}
