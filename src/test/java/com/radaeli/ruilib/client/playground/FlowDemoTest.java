package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.graph.GraphEdit;
import com.radaeli.ruilib.ui.graph.GraphEdit.Position;
import com.radaeli.ruilib.ui.graph.GraphPlace;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.PinRef;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

/** Every edit there is, undone and done again. */
public class FlowDemoTest {
    private static List<Object> all(FlowDemo flow) {
        // The order of what is drawn first may differ only for wires, which overlap in no way that matters.
        return List.of(flow.nodes(), Set.copyOf(flow.wires()), flow.frames(), flow.notes());
    }

    private static List<GraphEdit> edits(FlowDemo flow) {
        int every = flow.find(FlowKind.EVERY).id, tank = flow.find(FlowKind.TANK).id, remap = flow.find(FlowKind.REMAP).id, tube = flow.find(FlowKind.TUBE).id;
        int frame = flow.frames().get(0).id(), note = flow.notes().get(0).id();
        GraphWire level = new GraphWire(PinRef.output(tank, "percent"), PinRef.input(remap, "value"));
        return List.of(
                new GraphEdit.Move(List.of(new Position(tank, 8, 8), new Position(frame, 0, 0), new Position(note, 16, 0)), false),
                new GraphEdit.Arrange(List.of(new Position(tank, 0, 96)), List.of(new GraphEdit.Resize(frame, 320, 160))),
                new GraphEdit.Resize(frame, 200, 100), new GraphEdit.Resize(note, 200, 100),
                new GraphEdit.SetText(frame, "Tank"), new GraphEdit.SetText(note, "Hello"),
                new GraphEdit.Disconnect(level), new GraphEdit.Connect(new GraphWire(PinRef.output(tank, "amount"), PinRef.input(remap, "value"))),
                new GraphEdit.Reconnect(level, new GraphWire(PinRef.output(tank, "percent"), PinRef.input(tube, "value"))),
                new GraphEdit.SetNumber(every, "ticks", 40.0), new GraphEdit.SetNumber(remap, "in_max", 50.0),
                new GraphEdit.SetChoice(remap, "in_min", "7"), new GraphEdit.RowAction(tank, "more"), new GraphEdit.SetFieldText(tank, "name", "Spare"),
                new GraphEdit.Delete(Set.of(remap)), new GraphEdit.Delete(Set.of(frame, note, tank)));
    }

    @Test public void eachEditIsUndoneAndDoneAgain() {
        for (int i = 0; i < edits(FlowDemo.tank()).size(); i++) {
            FlowDemo flow = FlowDemo.tank();
            GraphEdit edit = edits(flow).get(i);
            List<Object> before = all(flow);
            flow.edit(edit);
            List<Object> after = all(flow);
            assertNotEquals(edit.toString(), before, after);
            flow.undo();
            assertEquals(edit.toString(), before, all(flow));
            flow.redo();
            assertEquals(edit.toString(), after, all(flow));
        }
    }

    @Test public void theListHasEveryKindOfEdit() {
        Set<Class<?>> tried = new java.util.HashSet<>();
        for (GraphEdit edit : edits(FlowDemo.tank())) tried.add(edit.getClass());
        assertEquals(Set.of(GraphEdit.class.getPermittedSubclasses()), tried);
    }

    @Test public void fiftyStepsBackAndForward() {
        Random random = new Random(7);
        FlowDemo flow = FlowDemo.tank();
        List<List<Object>> states = new ArrayList<>(List.of(all(flow)));
        while (states.size() <= 50) {
            List<Integer> ids = flow.nodes().stream().map(node -> node.id()).toList();
            int id = ids.isEmpty() ? 0 : ids.get(random.nextInt(ids.size()));
            switch (random.nextInt(5)) {
                case 0 -> flow.edit(new GraphEdit.Move(List.of(new Position(id, random.nextInt(99) * 8, random.nextInt(99) * 8)), false));
                case 1 -> { if (ids.size() > 3) flow.edit(new GraphEdit.Delete(Set.of(id))); }
                case 2 -> flow.duplicate(Set.copyOf(ids.subList(0, Math.min(2, ids.size()))));
                case 3 -> {
                    flow.copy(Set.of(id));
                    flow.paste(random.nextInt(99) * 8, 0);
                }
                default -> flow.add(flow.everything().get(random.nextInt(9)), new GraphPlace(random.nextInt(99) * 8, 8, null, null, 0, 0));
            }
            // A move to where it was, or a delete that was skipped, changes nothing to compare.
            if (!all(flow).equals(states.get(states.size() - 1))) states.add(all(flow));
        }
        for (int i = 49; i >= 0; i--) {
            flow.undo();
            assertEquals("back to " + i, states.get(i), all(flow));
        }
        for (int i = 1; i <= 50; i++) {
            flow.redo();
            assertEquals("forward to " + i, states.get(i), all(flow));
        }
    }
}
