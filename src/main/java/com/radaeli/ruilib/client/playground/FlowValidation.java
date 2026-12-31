package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.Shortcut;
import com.radaeli.ruilib.ui.SidePanel;
import com.radaeli.ruilib.ui.SidePanels;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTransform;
import com.radaeli.ruilib.ui.UiView;
import com.radaeli.ruilib.ui.graph.GraphEdit;
import com.radaeli.ruilib.ui.graph.GraphFrame;
import com.radaeli.ruilib.ui.graph.GraphNote;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.NodeChoice;
import com.radaeli.ruilib.ui.graph.NodePalette;
import com.radaeli.ruilib.ui.graph.NodePicker;
import com.radaeli.ruilib.ui.graph.PinRef;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.function.BiConsumer;

/** Builds the first scene of the flow editor with the mouse alone, tries every gesture, and takes pictures. */
final class FlowValidation extends UiScreen {
    /** Stands for the Shift key of a real keyboard. */
    private static boolean shift;
    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int MIDDLE = 2;

    private final int ownScale;
    private final Path folder;
    private final String name;
    private final BiConsumer<Boolean, String> check;
    private final FlowDemo flow;
    private final NodeCanvas canvas;
    private GuiGraphics graphics;
    private boolean done;

    private FlowValidation(FlowDemo flow, NodeCanvas canvas, UiTheme theme, int ownScale, Path folder, String name, BiConsumer<Boolean, String> check) {
        super(Component.literal("Flow validation"), canvas, theme);
        this.flow = flow;
        this.canvas = canvas;
        this.ownScale = ownScale;
        this.folder = folder;
        this.name = name;
        this.check = check;
    }

    static FlowValidation of(UiTheme theme, int ownScale, Path folder, String name, BiConsumer<Boolean, String> check) {
        FlowDemo flow = new FlowDemo();
        flow.frozen = 203L;
        NodeCanvas canvas = new NodeCanvas(flow, flow) {
            @Override protected boolean shiftDown() { return shift; }
        };
        return new FlowValidation(flow, canvas, theme, ownScale, folder, name, check);
    }

    boolean done() { return done; }

    @Override protected int uiPixelScale(int windowWidth, int windowHeight) { return ownScale; }

    /** The example layout inside the playground, whose preview hands the input on by itself. */
    static void inPlayground(BiConsumer<Boolean, String> check) {
        UiPlaygroundScreen playground = new UiPlaygroundScreen();
        net.minecraft.client.Minecraft.getInstance().setScreen(playground);
        check.accept(playground.loadBuiltInLayout("flow"), "playground opens the flow layout");
        playground.toggleMode();
        NodeCanvas[] found = {null};
        playground.root().visitComponents(component -> { if (component instanceof NodeCanvas canvas) found[0] = canvas; });
        NodeCanvas canvas = found[0];
        canvas.nodeArea(1);
        canvas.mouseScrolled(canvas.bounds().centerX(), canvas.bounds().centerY(), 0, 0.5);
        Bounds node = canvas.nodeArea(1);
        double x = node.x() + 20, y = node.y() + 5;
        playground.mouseClicked(x, y, LEFT);
        playground.mouseDragged(x + 40, y, LEFT, 40, 0);
        playground.mouseReleased(x + 40, y, LEFT);
        check.accept(canvas.nodeArea(1).x() > node.x(), "playground preview drags a node");
        double before = canvas.canvasTransform().x();
        double emptyX = canvas.bounds().right() - 4, emptyY = canvas.bounds().bottom() - 4;
        playground.mouseClicked(emptyX, emptyY, MIDDLE);
        playground.mouseDragged(emptyX - 24, emptyY, MIDDLE, -24, 0);
        playground.mouseReleased(emptyX - 24, emptyY, MIDDLE);
        check.accept(Math.abs(canvas.canvasTransform().x() - before + 24) < 1, "playground preview leaves the middle button to the canvas");
        double zoom = canvas.zoom();
        playground.mouseScrolled(emptyX, emptyY, 0, zoom < 1 ? 1 : -1);
        check.accept(canvas.zoom() != zoom, "playground preview zooms the canvas");
        playground.mouseClicked(emptyX, emptyY, RIGHT);
        playground.mouseReleased(emptyX, emptyY, RIGHT);
        check.accept(playground.overlays().size() == 1, "playground preview opens the menu of nodes");
        playground.closeOverlays();
    }

    private void verify(boolean success, String what) { check.accept(success, name + ": " + what); }

    private void frame(double x, double y) {
        // Many frames share one frame of the game; without this what floated in the last one hides this one.
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, false);
        Bounds at = toGui(new Bounds((int) x, (int) y, 1, 1));
        super.render(graphics, at.x(), at.y(), 0);
    }

    private void frame() { frame(-1000, -1000); }

    private void picture(String what, double x, double y) {
        frame(x, y);
        UiLayoutShots.save(graphics, folder.resolve(name + "-" + what + ".png")).close();
    }

    private void press(double x, double y, int button) { mouseClicked(uiTransform().toOuterX(x), uiTransform().toOuterY(y), button); }

    private void move(double x, double y, int button) { mouseDragged(uiTransform().toOuterX(x), uiTransform().toOuterY(y), button, 0, 0); }

    private void release(double x, double y, int button) {
        mouseReleased(uiTransform().toOuterX(x), uiTransform().toOuterY(y), button);
        frame();
    }

    private void click(double x, double y, int button) {
        press(x, y, button);
        release(x, y, button);
    }

    private void click(Bounds area) { click(area.centerX(), area.centerY(), LEFT); }

    private void drag(double x0, double y0, double x1, double y1, int button) {
        press(x0, y0, button);
        move((x0 + x1) / 2, (y0 + y1) / 2, button);
        move(x1, y1, button);
        frame(x1, y1);
        release(x1, y1, button);
    }

    private void drag(Bounds from, Bounds to) { drag(from.centerX(), from.centerY(), to.centerX(), to.centerY(), LEFT); }

    private void wheel(double x, double y, int notches) {
        mouseScrolled(uiTransform().toOuterX(x), uiTransform().toOuterY(y), 0, notches);
        frame();
    }

    private void type(String text) { for (char each : text.toCharArray()) charTyped(each, 0); }

    private void choose(String label) {
        UiOverlay top = overlays().isEmpty() ? null : overlays().get(overlays().size() - 1);
        if (top instanceof NodePicker picker) {
            for (NodeChoice choice : picker.choices()) {
                if (!choice.label().getString().equals(label)) continue;
                click(picker.choiceArea(choice.id()));
                return;
            }
        }
        verify(top instanceof ContextMenu, "a menu opens to choose " + label);
        ContextMenu menu = (ContextMenu) top;
        for (int i = 0; i < menu.items().size(); i++) {
            if (!menu.items().get(i).label().getString().equals(label)) continue;
            click(menu.itemBounds(i));
            return;
        }
        verify(false, "the menu offers " + label);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (done) {
            super.render(graphics, -1000, -1000, 0);
            return;
        }
        this.graphics = graphics;
        frame();
        buildScene();
        view();
        fields();
        wires();
        frames();
        editing();
        keyboard();
        tidy();
        branches();
        minimap();
        if (name.equals("dark-gui1-own1") || name.equals("brass-gui2-own2")) large();
        panels();
        states();
        done = true;
    }

    private double x(double canvasX) { return canvas.canvasTransform().toOuterX(canvasX); }

    private double y(double canvasY) { return canvas.canvasTransform().toOuterY(canvasY); }

    private int id(FlowKind kind) { return flow.find(kind).id; }

    private Bounds pin(FlowKind kind, String pin, boolean output) { return canvas.pinArea(new PinRef(id(kind), pin, output)); }

    private boolean has(FlowKind from, String output, FlowKind to, String input) {
        return flow.wires().contains(new GraphWire(PinRef.output(id(from), output), PinRef.input(id(to), input)));
    }

    /** Scene 1 of the plan, from an empty canvas. */
    private void buildScene() {
        while (560 * canvas.zoom() > uiWidth() && canvas.zoom() > 0.5) wheel(40, 40, -1);
        double zoom = canvas.zoom();
        drag(uiWidth() - 20, uiHeight() - 20, uiWidth() - 20 - x(0) + 8, uiHeight() - 20 - y(0) + 24, MIDDLE);
        verify(Math.abs(x(0) - 8) < 1 && Math.abs(y(0) - 24) < 1, "the middle button moves the view");
        click(x(0), y(0), RIGHT);
        choose("Every X ticks");
        click(x(0), y(72), RIGHT);
        choose("Fuel tank");
        verify(flow.size() == 2 && flow.find(FlowKind.TANK).x == 0 && flow.find(FlowKind.TANK).y == 72, "a right click adds a node there");
        click(canvas.nextArea(id(FlowKind.EVERY)));
        choose("Panel tube");
        verify(has(FlowKind.EVERY, "then", FlowKind.TUBE, "run"), "the plus of a free pin adds the next step, already connected");
        verify(canvas.nextArea(id(FlowKind.EVERY)) == null, "the plus leaves when the pin has a wire");
        Bounds tube = canvas.nodeArea(id(FlowKind.TUBE));
        FlowDemo.Node node = flow.find(FlowKind.TUBE);
        double grabX = tube.x() + 40 * zoom, grabY = tube.y() + 12 * zoom;
        drag(grabX, grabY, grabX + (360 - node.x) * zoom, grabY - node.y * zoom, LEFT);
        verify(node.x == 360 && node.y == 0, "dragging a node moves it, in steps of eight");
        Bounds level = pin(FlowKind.TANK, "percent", true);
        drag(level.centerX(), level.centerY(), x(184), y(95), LEFT);
        choose("Remap");
        verify(has(FlowKind.TANK, "percent", FlowKind.REMAP, "value"), "a wire dropped in the open connects to what is chosen");
        Bounds result = pin(FlowKind.REMAP, "result", true);
        Bounds shown = pin(FlowKind.TUBE, "value", false);
        press(result.centerX(), result.centerY(), LEFT);
        move(shown.centerX() - 30, shown.centerY() + 20, LEFT);
        move(shown.centerX() - 8, shown.centerY() + 5, LEFT);
        picture("pulling", shown.centerX() - 8, shown.centerY() + 5);
        release(shown.centerX() - 8, shown.centerY() + 5, LEFT);
        verify(has(FlowKind.REMAP, "result", FlowKind.TUBE, "value"), "a wire catches the closest pin that takes it");
        verify(flow.size() == 4 && flow.wires().size() == 3, "scene 1 is built with the mouse alone");
        click(uiWidth() - 3, uiHeight() - 3, LEFT);
        picture("scene", x(230), y(13));
    }

    private void view() {
        UiTransform before = canvas.canvasTransform();
        double px = uiWidth() * 0.4, py = uiHeight() * 0.4;
        double unit = ownScale == 0 ? net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale() : ownScale;
        double last = 0;
        wheel(px, py, -1);
        for (int i = 0; i < 5; i++) wheel(px, py, -1);
        picture("far", -1000, -1000);
        for (int i = 0; i < 6; i++) {
            double anchorX = canvas.canvasTransform().toInnerX(px);
            double pixels = canvas.zoom() * unit;
            verify(Math.abs(pixels - Math.rint(pixels)) < 1e-9 || pixels == 0.5, "a unit covers whole pixels at " + canvas.zoom());
            verify(canvas.zoom() >= last, "the wheel goes closer");
            last = canvas.zoom();
            wheel(px, py, 1);
            verify(Math.abs(canvas.canvasTransform().toInnerX(px) - anchorX) <= 1 / unit / Math.min(canvas.zoom(), last) + 1e-6, "zooming keeps what is under the pointer");
        }
        picture("near", -1000, -1000);
        canvas.fit();
        frame();
        for (FlowKind kind : new FlowKind[]{FlowKind.EVERY, FlowKind.TANK, FlowKind.REMAP, FlowKind.TUBE}) {
            Bounds at = canvas.nodeArea(id(kind));
            verify(at.x() >= 0 && at.y() >= 0 && at.right() <= uiWidth() && at.bottom() <= uiHeight(), "fit shows " + kind);
        }
        while (canvas.zoom() < before.scale() - 1e-9) canvas.zoomBy(1);
        frame();
    }

    /** Moves the view until a node is well inside, for screens too small to show them all. */
    private void bring(FlowKind kind) {
        Bounds at = canvas.nodeArea(id(kind));
        double dx = uiWidth() / 2.0 - at.centerX(), dy = uiHeight() / 2.0 - at.centerY();
        drag(uiWidth() / 2.0, uiHeight() / 2.0, uiWidth() / 2.0 + dx, uiHeight() / 2.0 + dy, MIDDLE);
    }

    private void fields() {
        bring(FlowKind.REMAP);
        FlowDemo.Node remap = flow.find(FlowKind.REMAP);
        click(canvas.fieldArea(remap.id, "in_max"));
        verify(overlays().size() == 1, "a click on a number opens its editor");
        type("12,5");
        picture("editing", -1000, -1000);
        keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        verify(overlays().isEmpty() && remap.numbers.get("in_max") == 12.5, "typing replaces the number, with a comma too");
        frame();
        click(canvas.fieldArea(remap.id, "in_max"));
        type("7");
        keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        verify(overlays().isEmpty() && remap.numbers.get("in_max") == 12.5, "Escape keeps the number as it was");
        frame();
        click(canvas.fieldArea(remap.id, "in_max"));
        type("x");
        keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        verify(overlays().size() == 1, "text that is no number is not taken");
        keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0);
        type("100");
        click(uiWidth() - 3, uiHeight() - 3, LEFT);
        verify(overlays().isEmpty() && remap.numbers.get("in_max") == 100, "a click outside takes the number");

        double far = canvas.zoom();
        canvas.zoomBy(2);
        frame();
        bring(FlowKind.REMAP);
        Bounds number = canvas.fieldArea(remap.id, "in_max");
        click(number);
        Bounds editor = overlays().get(0).bounds();
        double times = Math.max(1, canvas.zoom());
        verify(canvas.zoom() > far && editor.width() >= number.width() && editor.height() >= Math.max(number.height(), 13 * times), "the editor is as large as the node");
        type("90");
        press(editor.x() + 21 * times, editor.centerY(), LEFT);
        move(editor.x() + 5 * times, editor.centerY(), LEFT);
        release(editor.x() + 5 * times, editor.centerY(), LEFT);
        picture("editing-near", -1000, -1000);
        type("100");
        keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        verify(remap.numbers.get("in_max") == 100, "the pointer selects what it covers in the editor");
        while (canvas.zoom() > far) canvas.zoomBy(-1);
        frame();

        bring(FlowKind.EVERY);
        FlowDemo.Node every = flow.find(FlowKind.EVERY);
        Bounds ticks = canvas.fieldArea(every.id, "ticks");
        double zoom = canvas.zoom();
        canvas.clearSelection();
        click(ticks.right() + 3 * zoom, ticks.centerY(), LEFT);
        verify(every.numbers.get("ticks") == 11, "an arrow changes the number by a step");
        click(canvas.nodeArea(every.id).x() + 40 * zoom, canvas.nodeArea(every.id).y() + 10 * zoom, LEFT);
        verify(canvas.selected().orElse(0) == every.id, "a click selects a node");
        ticks = canvas.fieldArea(every.id, "ticks");
        wheel(ticks.centerX(), ticks.centerY(), -1);
        verify(every.numbers.get("ticks") == 10 && canvas.zoom() == zoom, "the wheel changes the number of the selected node");
        canvas.clearSelection();
        wheel(ticks.centerX(), ticks.centerY(), -1);
        verify(every.numbers.get("ticks") == 10, "and zooms over any other");
        canvas.zoomBy(1);
        frame();

        bring(FlowKind.TANK);
        int height = canvas.nodeArea(id(FlowKind.TANK)).height();
        click(canvas.actionArea(id(FlowKind.TANK), "more"));
        verify(canvas.nodeArea(id(FlowKind.TANK)).height() > height, "a link of the node answers, and the node grows");
        click(canvas.actionArea(id(FlowKind.TANK), "more"));

        FlowDemo.Node clutch = flow.add(FlowKind.CLUTCH, 184, 184);
        frame();
        bring(FlowKind.CLUTCH);
        click(canvas.fieldArea(clutch.id, "powered"));
        choose("Yes");
        verify(clutch.numbers.get("powered") == 1, "a choice opens a menu");
    }

    private void wires() {
        // The pins are apart by less than the screen at the zoom of the scene.
        bring(FlowKind.REMAP);
        Bounds value = pin(FlowKind.REMAP, "value", false);
        int before = flow.wires().size();
        click(value);
        verify(flow.wires().size() == before, "a click on a pin leaves its wire");
        drag(value.centerX(), value.centerY(), value.centerX() - 14 * canvas.zoom(), value.centerY() - 60 * canvas.zoom(), LEFT);
        verify(flow.wires().size() == before - 1 && overlays().isEmpty(), "the end of a wire comes loose");
        Bounds level = pin(FlowKind.TANK, "percent", true);
        Bounds body = canvas.nodeArea(id(FlowKind.REMAP));
        drag(level.centerX(), level.centerY(), body.centerX() + 20 * canvas.zoom(), body.y() + 10 * canvas.zoom(), LEFT);
        verify(has(FlowKind.TANK, "percent", FlowKind.REMAP, "value"), "a wire dropped on a node takes its first free pin");

        Bounds run = pin(FlowKind.TUBE, "run", false);
        drag(run, pin(FlowKind.CLUTCH, "run", false));
        verify(has(FlowKind.EVERY, "then", FlowKind.CLUTCH, "run") && !has(FlowKind.EVERY, "then", FlowKind.TUBE, "run"), "the end of a wire moves to another node");
        drag(pin(FlowKind.CLUTCH, "run", false), pin(FlowKind.TUBE, "run", false));

        Bounds from = pin(FlowKind.TANK, "percent", true);
        Bounds to = pin(FlowKind.REMAP, "value", false);
        double middleX = (from.centerX() + to.centerX()) / 2.0, middleY = (from.centerY() + to.centerY()) / 2.0;
        frame(middleX, middleY);
        press(middleX + 7 * canvas.zoom(), middleY, LEFT);
        release(middleX + 7 * canvas.zoom(), middleY, LEFT);
        verify(!has(FlowKind.TANK, "percent", FlowKind.REMAP, "value"), "the button on a wire removes it");
        drag(pin(FlowKind.TANK, "percent", true), pin(FlowKind.REMAP, "value", false));
        frame(middleX, middleY);
        press(middleX - 7 * canvas.zoom(), middleY, LEFT);
        release(middleX - 7 * canvas.zoom(), middleY, LEFT);
        verify(overlays().size() == 1 && ((NodePicker) overlays().get(0)).choices().size() == 1, "the plus on a wire offers only what fits between");
        keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);

        FlowDemo.Node remap = flow.find(FlowKind.REMAP);
        int homeX = remap.x;
        Bounds at = canvas.nodeArea(remap.id);
        press(at.centerX(), at.y() + 8 * canvas.zoom(), LEFT);
        move(at.centerX() + 40, at.y() + 40, LEFT);
        verify(canvas.nodeArea(remap.id).x() != at.x(), "a node follows the pointer before it is dropped");
        keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        release(at.centerX() + 40, at.y() + 40, LEFT);
        verify(remap.x == homeX && canvas.nodeArea(remap.id).equals(at), "Escape gives up a drag");

        flow.readOnly = true;
        before = flow.wires().size();
        drag(at.centerX(), at.y() + 8 * canvas.zoom(), at.centerX() + 40, at.y() + 40, LEFT);
        drag(pin(FlowKind.REMAP, "value", false).centerX(), pin(FlowKind.REMAP, "value", false).centerY(), 3, 3, LEFT);
        click(uiWidth() - 3, uiHeight() - 3, RIGHT);
        verify(remap.x == homeX && flow.wires().size() == before && overlays().isEmpty(), "nothing changes while it is read only");
        flow.readOnly = false;

        level = pin(FlowKind.TANK, "percent", true);
        Bounds powered = pin(FlowKind.CLUTCH, "powered", false);
        press(level.centerX(), level.centerY(), LEFT);
        move(powered.centerX(), powered.centerY(), LEFT);
        frame(powered.centerX(), powered.centerY());
        verify(canvas.tooltipAt(powered.centerX(), powered.centerY()) != null, "a pin that does not fit says why");
        picture("refused", powered.centerX(), powered.centerY());
        release(powered.centerX(), powered.centerY(), LEFT);
        verify(flow.wires().size() == before && overlays().isEmpty(), "a pin that does not fit takes no wire");
    }

    private void frames() {
        FlowDemo whole = FlowDemo.tank();
        whole.frozen = 203L;
        NodeCanvas other = new NodeCanvas(whole, whole);
        other.layout(font, theme(), new Bounds(0, 0, uiWidth(), uiHeight()));
        other.canvasTransform();
        FlowDemo.Node tank = whole.find(FlowKind.TANK);
        other.mouseScrolled(1, 1, 0, 0.5);
        UiTransform at = other.canvasTransform();
        double x = at.toOuterX(-8), y = at.toOuterY(-22);
        other.mouseClicked(x, y, LEFT);
        other.mouseDragged(x + 40 * at.scale(), y + 24 * at.scale(), LEFT, 0, 0);
        other.mouseReleased(x + 40 * at.scale(), y + 24 * at.scale(), LEFT);
        verify(whole.frame().x() == 24 && whole.frame().y() == 8 && tank.x == 40 && tank.y == 96, "a frame takes along what is inside");
        x = at.toOuterX(whole.frame().bounds().right() - 3);
        y = at.toOuterY(whole.frame().bounds().bottom() - 3);
        other.mouseClicked(x, y, LEFT);
        other.mouseDragged(x + 33 * at.scale(), y - 900, LEFT, 0, 0);
        other.mouseReleased(x + 33 * at.scale(), y - 900, LEFT);
        verify(whole.frame().width() == 568 && whole.frame().height() == 32 && tank.x == 40, "the corner of a frame resizes it, down to a limit");
    }

    private void key(int key, int modifiers) {
        keyPressed(key, 0, modifiers);
        frame();
    }

    private void command(int key) { key(key, Shortcut.command(key).modifiers()); }

    private void show(FlowDemo shown) {
        shown.frozen = 203L;
        canvas.setGraph(shown, shown);
        frame();
    }

    /** Selecting, copying, deleting and undoing. The gestures go to a canvas of its own, large enough for every screen. */
    private void editing() {
        FlowDemo whole = FlowDemo.tank();
        whole.frozen = 203L;
        NodeCanvas other = new NodeCanvas(whole, whole) {
            @Override protected boolean shiftDown() { return shift; }
        };
        other.layout(font, theme(), new Bounds(0, 0, 900, 500));
        other.nodeArea(1);
        other.mouseScrolled(1, 1, 0, 0.5);
        UiTransform at = other.canvasTransform();
        var start = whole.nodes();
        int every = whole.find(FlowKind.EVERY).id, tank = whole.find(FlowKind.TANK).id, remap = whole.find(FlowKind.REMAP).id, tube = whole.find(FlowKind.TUBE).id;

        pull(other, at, 330, 60, 170, 190);
        verify(other.selection().equals(java.util.Set.of(remap)), "a lasso selects what it touches, and the frame only when whole");
        shift = true;
        tap(other, at, 40, 10);
        verify(other.selection().equals(java.util.Set.of(every, remap)), "Shift adds to the selection");
        tap(other, at, 40, 10);
        verify(other.selection().equals(java.util.Set.of(remap)), "Shift takes away from the selection");
        tap(other, at, 40, 10);
        shift = false;
        pull(other, at, 40, 10, 40, 26);
        verify(whole.find(FlowKind.EVERY).y == 16 && whole.find(FlowKind.REMAP).y == 88 && whole.find(FlowKind.TANK).y == 72, "the selection moves together");
        tap(other, at, 40, 26);
        verify(other.selection().equals(java.util.Set.of(every)), "a click without a drag keeps only what it hit");
        whole.undo();
        verify(whole.nodes().equals(start), "one undo takes back a whole drag");
        whole.redo();
        verify(whole.find(FlowKind.REMAP).y == 88, "redo does it again");
        whole.undo();

        other.select(java.util.List.of(tank, remap));
        press(other, GLFW.GLFW_KEY_RIGHT, 0);
        press(other, GLFW.GLFW_KEY_RIGHT, 0);
        verify(whole.find(FlowKind.TANK).x == 16 && whole.find(FlowKind.REMAP).x == 200, "arrows move the selection by eight");
        whole.undo();
        verify(whole.nodes().equals(start), "arrows in a row are one step");

        int wires = whole.wires().size();
        press(other, GLFW.GLFW_KEY_C, Shortcut.command(GLFW.GLFW_KEY_C).modifiers());
        press(other, GLFW.GLFW_KEY_V, Shortcut.command(GLFW.GLFW_KEY_V).modifiers());
        verify(whole.size() == 6 && whole.wires().size() == wires + 1 && other.selection().size() == 2, "a copy has new nodes, the wire between them, and is selected");
        press(other, GLFW.GLFW_KEY_X, Shortcut.command(GLFW.GLFW_KEY_X).modifiers());
        verify(whole.size() == 4 && whole.wires().size() == wires, "cutting takes it away");
        press(other, GLFW.GLFW_KEY_A, Shortcut.command(GLFW.GLFW_KEY_A).modifiers());
        verify(other.selection().size() == 6, "everything, with the frame and the note");
        press(other, GLFW.GLFW_KEY_D, Shortcut.command(GLFW.GLFW_KEY_D).modifiers());
        verify(whole.size() == 8 && whole.wires().size() == wires * 2 && whole.frames().size() == 2 && whole.notes().size() == 2, "duplicating takes frames and notes too");
        press(other, GLFW.GLFW_KEY_DELETE, 0);
        verify(whole.nodes().equals(start) && whole.frames().size() == 1, "Delete removes the selection");

        FlowDemo.Node clutch = whole.add(FlowKind.CLUTCH, 560, 0);
        whole.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(tube, "then"), PinRef.input(clutch.id, "run"))));
        other.nodeArea(1);
        other.select(tube);
        other.deleteSelection();
        verify(whole.wires().contains(new GraphWire(PinRef.output(every, "then"), PinRef.input(clutch.id, "run"))), "deleting from the middle joins what is left");
        whole.undo();
        other.nodeArea(1);
        other.select(java.util.List.of(tank, remap));
        other.frameSelection();
        GraphFrame made = whole.frames().get(1);
        Bounds inside = made.bounds();
        verify(inside.x() == -16 && inside.y() == 56 && inside.right() >= 184 + 128 + 16 && other.selected().orElse(0) == made.id(), "a frame goes around the selection");
        whole.readOnly = true;
        var before = whole.nodes();
        press(other, GLFW.GLFW_KEY_DELETE, 0);
        press(other, GLFW.GLFW_KEY_RIGHT, 0);
        press(other, GLFW.GLFW_KEY_Z, Shortcut.command(GLFW.GLFW_KEY_Z).modifiers());
        press(other, GLFW.GLFW_KEY_V, Shortcut.command(GLFW.GLFW_KEY_V).modifiers());
        verify(whole.nodes().equals(before) && whole.frames().size() == 2, "the keyboard changes nothing while it is read only");

        FlowDemo noted = FlowDemo.tank();
        show(noted);
        GraphNote note = noted.notes().get(0);
        canvas.reveal(note.id());
        frame();
        Bounds paper = canvas.frameArea(note.id());
        click(paper);
        click(paper);
        verify(overlays().size() == 1, "a double click on a note writes on it");
        verify(overlays().get(0).bounds().height() >= paper.height(), "the old text of the note is hidden");
        type("Tank to tube");
        picture("writing", -1000, -1000);
        key(GLFW.GLFW_KEY_ENTER, 0);
        verify(noted.notes().get(0).text().getString().equals("Tank to tube"), "the note keeps what was typed");
        canvas.fit();
        frame();
        Bounds first = canvas.nodeArea(noted.find(FlowKind.TANK).id);
        click(first.x() + 30 * canvas.zoom(), first.y() + 6 * canvas.zoom(), RIGHT);
        picture("menu", -1000, -1000);
        choose(Component.translatable("r_ui_lib.graph.duplicate").getString());
        verify(noted.size() == 5, "the right button has a menu for a node");
        canvas.clearSelection();
        press(3, 3, LEFT);
        move(uiWidth() * 0.6, uiHeight() * 0.6, LEFT);
        picture("lasso", uiWidth() * 0.6, uiHeight() * 0.6);
        key(GLFW.GLFW_KEY_ESCAPE, 0);
        verify(canvas.selection().isEmpty(), "Escape gives up a lasso");
        release(uiWidth() * 0.6, uiHeight() * 0.6, LEFT);
    }

    private static void press(NodeCanvas canvas, int key, int modifiers) { canvas.keyPressed(key, 0, modifiers); }

    /** In coordinates of the graph. */
    private static void pull(NodeCanvas canvas, UiTransform at, double x0, double y0, double x1, double y1) {
        canvas.mouseClicked(at.toOuterX(x0), at.toOuterY(y0), LEFT);
        canvas.mouseDragged(at.toOuterX(x1), at.toOuterY(y1), LEFT, 0, 0);
        canvas.mouseReleased(at.toOuterX(x1), at.toOuterY(y1), LEFT);
    }

    private static void tap(NodeCanvas canvas, UiTransform at, double x, double y) {
        canvas.mouseClicked(at.toOuterX(x), at.toOuterY(y), LEFT);
        canvas.mouseReleased(at.toOuterX(x), at.toOuterY(y), LEFT);
    }

    private void pick(String query, String id) {
        verify(!overlays().isEmpty() && overlays().get(0) instanceof NodePicker, "Tab opens the search");
        type(query);
        NodePicker picker = (NodePicker) overlays().get(0);
        verify(picker.highlighted() != null && picker.highlighted().id().equals(id), "typing " + query + " finds " + id);
        if (query.equals("remap")) picture("picker", -1000, -1000);
        key(GLFW.GLFW_KEY_ENTER, 0);
    }

    /** Scene 1 again, without touching the mouse. */
    private void keyboard() {
        FlowDemo typed = new FlowDemo();
        show(typed);
        focusComponent(canvas);
        key(GLFW.GLFW_KEY_TAB, 0);
        pick("every", "EVERY");
        key(GLFW.GLFW_KEY_TAB, 0);
        picture("search", -1000, -1000);
        pick("tube", "TUBE");
        key(GLFW.GLFW_KEY_ESCAPE, 0);
        key(GLFW.GLFW_KEY_TAB, 0);
        pick("tank", "TANK");
        key(GLFW.GLFW_KEY_TAB, 0);
        pick("remap", "REMAP");
        key(GLFW.GLFW_KEY_TAB, 0);
        int every = typed.find(FlowKind.EVERY).id, tank = typed.find(FlowKind.TANK).id, remap = typed.find(FlowKind.REMAP).id, tube = typed.find(FlowKind.TUBE).id;
        // The name alone is that of a new tube first; the pin is what tells the one that is there.
        pick("shown " + Component.translatable("r_ui_lib.graph.existing").getString(), NodeCanvas.choiceOf(PinRef.input(tube, "value")));
        verify(typed.size() == 4 && java.util.Set.copyOf(typed.wires()).equals(java.util.Set.of(
                new GraphWire(PinRef.output(every, "then"), PinRef.input(tube, "run")),
                new GraphWire(PinRef.output(tank, "percent"), PinRef.input(remap, "value")),
                new GraphWire(PinRef.output(remap, "result"), PinRef.input(tube, "value")))), "scene 1 is built with the keyboard alone");
        verify(canvas.selected().orElse(0) == tube, "the node a wire went to is selected");
        Bounds shown = canvas.nodeArea(tube);
        verify(shown.x() >= 0 && shown.y() >= 0 && shown.x() < uiWidth() && shown.y() < uiHeight(), "what is selected is in sight");
        java.util.List<Bounds> cards = typed.nodes().stream().map(node -> canvas.nodeArea(node.id())).toList();
        for (int i = 0; i < cards.size(); i++) {
            for (int j = 0; j < i; j++) {
                Bounds a = cards.get(i), b = cards.get(j);
                verify(a.x() >= b.right() || b.x() >= a.right() || a.y() >= b.bottom() || b.y() >= a.bottom(), "nodes added with the keyboard do not overlap");
            }
        }
        key(GLFW.GLFW_KEY_ENTER, 0);
        verify(canvas.pinCursor() != null && canvas.pinCursor().pin().equals("then"), "Enter goes into the pins");
        key(GLFW.GLFW_KEY_LEFT, 0);
        key(GLFW.GLFW_KEY_DOWN, 0);
        verify(canvas.pinCursor().equals(PinRef.input(tube, "value")), "arrows choose a pin");
        key(GLFW.GLFW_KEY_DELETE, 0);
        verify(typed.wires().size() == 2, "Delete on a pin removes its wire");
        command(GLFW.GLFW_KEY_Z);
        verify(typed.wires().size() == 3, "Ctrl and Z bring it back");
        canvas.fit();
        frame();
        key(GLFW.GLFW_KEY_ESCAPE, 0);
        canvas.select(every);
        key(GLFW.GLFW_KEY_RIGHT, Shortcut.command(GLFW.GLFW_KEY_A).modifiers());
        verify(canvas.selected().orElse(0) == tube, "Ctrl and an arrow go to the node at that side");
        canvas.clearSelection();
        picture("keyboard", -1000, -1000);
    }

    /** Waits for what glides, as nothing here lasts long enough to see it. */
    private void settle() {
        long end = System.nanoTime() + 5_000_000_000L;
        Bounds last = null, now = null;
        do {
            last = now;
            try {
                Thread.sleep(60);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            }
            frame();
            now = canvas.nodeArea(1);
        } while (!now.equals(last) && System.nanoTime() < end);
    }

    /** The first scene thrown about, and back in order with one key. */
    private void tidy() {
        FlowDemo messy = FlowDemo.tank();
        int every = messy.find(FlowKind.EVERY).id, tank = messy.find(FlowKind.TANK).id, remap = messy.find(FlowKind.REMAP).id, tube = messy.find(FlowKind.TUBE).id;
        messy.edit(new GraphEdit.Move(java.util.List.of(new GraphEdit.Position(every, 320, 104), new GraphEdit.Position(tank, 200, 40), new GraphEdit.Position(tube, 0, 16)), false));
        show(messy);
        settle();
        picture("messy", -1000, -1000);
        java.util.List<?> before = messy.nodes();
        Bounds from = canvas.nodeArea(tube);
        key(GLFW.GLFW_KEY_T, GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_ALT);
        java.util.List<?> after = messy.nodes();
        verify(!after.equals(before), "Shift, Alt and T tidy up");
        settle();
        picture("tidy", -1000, -1000);
        verify(!canvas.nodeArea(tube).equals(from), "nodes end up where they belong");
        Bounds a = canvas.nodeArea(every), b = canvas.nodeArea(tube), c = canvas.nodeArea(tank), d = canvas.nodeArea(remap), around = canvas.frameArea(messy.frame().id());
        verify(a.right() < b.x() && Math.abs(a.y() - b.y()) <= 1 && c.right() < d.x() && d.right() < b.x() && c.y() >= a.bottom(), "what runs is in a line and the readings below it");
        for (Bounds each : new Bounds[]{a, b, c, d}) verify(each.x() > around.x() && each.right() < around.right() && each.bottom() < around.bottom(), "the frame is around its nodes");
        for (Bounds each : new Bounds[]{a, b, c, d, around}) verify(each.x() >= 0 && each.y() >= 0 && each.right() <= uiWidth() && each.bottom() <= uiHeight(), "everything is in sight afterwards");
        command(GLFW.GLFW_KEY_Z);
        verify(messy.nodes().equals(before), "one Ctrl and Z puts everything back");
        settle();
        messy.readOnly = true;
        canvas.arrange();
        verify(messy.nodes().equals(before), "nothing is tidied while the graph is read only");
    }

    /** Two branches, a frame inside the flow, and things that are wrong: how it looks once tidied up. */
    private void branches() {
        FlowDemo flow = FlowDemo.states();
        FlowDemo.Node start = flow.add(FlowKind.EVERY, -400, 500), first = flow.add(FlowKind.LEVER, -300, 600), second = flow.add(FlowKind.TUBE, -200, 700);
        int sequence = flow.find(FlowKind.SEQUENCE).id, clutch = flow.find(FlowKind.CLUTCH).id;
        flow.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(start.id, "then"), PinRef.input(sequence, "run"))));
        flow.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(clutch, "then"), PinRef.input(first.id, "run"))));
        flow.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(sequence, "s2"), PinRef.input(second.id, "run"))));
        FlowDemo.Node scale = flow.add(FlowKind.REMAP, 500, 500);
        flow.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(flow.find(FlowKind.LEVER).id, "position"), PinRef.input(scale.id, "value"))));
        flow.edit(new GraphEdit.Connect(new GraphWire(PinRef.output(scale.id, "result"), PinRef.input(second.id, "value"))));
        show(flow);
        canvas.arrange();
        settle();
        picture("branches", -1000, -1000);
        verify(canvas.nodeArea(second.id).y() >= canvas.nodeArea(clutch).bottom(), "the second branch goes below the first");
    }

    private void minimap() {
        FlowDemo wide = FlowDemo.tank();
        show(wide);
        verify(canvas.minimapArea() == null, "there is no map while everything is in sight");
        FlowDemo.Node far = wide.add(FlowKind.CLUTCH, 4000, 1600);
        canvas.fit();
        frame();
        while (canvas.zoom() < 1) canvas.zoomBy(1);
        frame();
        Bounds map = canvas.minimapArea();
        verify((map != null) == (uiWidth() >= 336 && uiHeight() >= 140), "the map shows when something is out of sight, if there is room");
        if (map == null) return;
        picture("minimap", -1000, -1000);
        // The graph is much wider than it is tall, so it takes the whole width of the map, around its middle.
        click(map.right() - 5, map.centerY() + 20, LEFT);
        verify(inSight(far.id), "a click on the map goes there");
        verify(canvas.selection().isEmpty() && wide.size() == 5, "and touches nothing behind it");
        map = canvas.minimapArea();
        double before = canvas.canvasTransform().x();
        press(map.right() - 8, map.bottom() - 8, LEFT);
        move(map.right() - 28, map.bottom() - 8, LEFT);
        double after = canvas.canvasTransform().x();
        release(map.right() - 28, map.bottom() - 8, LEFT);
        verify(after > before + 100, "dragging on the map moves the view");
        double zoom = canvas.zoom();
        wheel(map.centerX(), map.centerY(), -1);
        verify(canvas.zoom() < zoom, "the wheel over the map zooms");
    }

    private boolean inSight(int id) {
        Bounds at = canvas.nodeArea(id);
        return at.x() < uiWidth() && at.right() > 0 && at.y() < uiHeight() && at.bottom() > 0;
    }

    /** How long a frame of a big graph takes to build, at each zoom. Only written down: the computer decides. */
    private void large() {
        // The background of the game is part of every frame, and here it is drawn without a graphics card.
        show(new FlowDemo());
        StringBuilder times = new StringBuilder("empty canvas: ").append(measure(null));
        FlowDemo many = FlowDemo.large(200);
        many.frozen = 203L;
        verify(many.size() == 200 && many.wires().size() == 400, "the big flow has 200 nodes and 400 wires");
        show(many);
        while (canvas.zoom() > 0.26) {
            double before = canvas.zoom();
            canvas.zoomBy(-1);
            if (canvas.zoom() == before) break;
        }
        frame();
        picture("large", -1000, -1000);
        double last = 0;
        while (canvas.zoom() != last) {
            last = canvas.zoom();
            long seen = many.nodes().stream().filter(node -> inSight(node.id())).count();
            times.append(String.format(java.util.Locale.ROOT, "zoom %.2f, %d nodes in sight: ", last, seen)).append(measure(many));
            canvas.zoomBy(1);
        }
        try {
            java.nio.file.Files.writeString(folder.resolve(name + "-large.txt"), times);
        } catch (java.io.IOException failed) {
            throw new java.io.UncheckedIOException(failed);
        }
    }

    private String measure(FlowDemo live) {
        // The first frames cut every text.
        for (int i = 0; i < 5; i++) frame();
        long[] took = new long[21];
        for (int i = 0; i < took.length; i++) {
            if (live != null) live.frozen = 203L + i;
            long start = System.nanoTime();
            frame();
            took[i] = System.nanoTime() - start;
        }
        java.util.Arrays.sort(took);
        return String.format(java.util.Locale.ROOT, "middle %.2f ms, slowest %.2f ms%n", took[10] / 1e6, took[20] / 1e6);
    }

    /** The panels of the full screen example, on a screen of their own size. */
    private void panels() {
        FlowDemo empty = FlowDemo.tank();
        UiView[] holder = {null};
        NodeCanvas other = new NodeCanvas(empty, empty) {
            @Override protected UiView view() { return holder[0]; }
        };
        NodePalette palette = new NodePalette(other).setChoices(empty.everything());
        int[] changes = {0};
        SidePanel nodes = new SidePanel(Component.literal("Nodes"), palette).setOnChange(() -> changes[0]++);
        SidePanels all = new SidePanels(nodes, other, new SidePanel(Component.literal("Keys"), new Label(Component.literal("Tab"))).setFolded(true));
        UiScreen screen = new UiScreen(Component.literal("Panels"), all, theme()) {
            @Override protected int uiPixelScale(int width, int height) { return ownScale; }
        };
        holder[0] = screen;
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        screen.init(minecraft, width, height);
        Runnable draw = () -> {
            graphics.flush();
            com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, false);
            screen.render(graphics, -1000, -1000, 0);
        };
        FlowDemoScreen whole = new FlowDemoScreen(this, theme());
        whole.init(minecraft, width, height);
        var window = minecraft.getWindow();
        double pixels = whole.uiTransform().scale() * window.getGuiScale();
        verify(pixels == Math.min(window.getGuiScale(), Math.min(window.getWidth() / 600, window.getHeight() / 320)), "the full screen editor follows the GUI scale while there is room");
        draw.run();
        verify(nodes.bounds().width() == Math.min(130, Math.max(80, uiWidth() / 3)) && other.bounds().x() == nodes.bounds().right(), "the canvas gets the room the panels leave");
        Bounds from = palette.choiceArea("CLUTCH");
        UiTransform own = uiTransform();
        double x = own.toOuterX(from.x() + 30), y = own.toOuterY(from.centerY());
        double toX = own.toOuterX(other.bounds().x() + 40), toY = own.toOuterY(other.bounds().bottom() - 30);
        screen.mouseClicked(x, y, LEFT);
        screen.mouseDragged(x + 30, y, LEFT, 30, 0);
        screen.mouseDragged(toX, toY, LEFT, 0, 0);
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, false);
        screen.render(graphics, (int) toX, (int) toY, 0);
        UiLayoutShots.save(graphics, folder.resolve(name + "-panels.png")).close();
        screen.mouseReleased(toX, toY, LEFT);
        verify(empty.find(FlowKind.CLUTCH) != null, "a node dragged from the palette lands on the canvas");
        Bounds landed = other.nodeArea(empty.find(FlowKind.CLUTCH).id);
        verify(landed.contains(own.toInnerX(toX), own.toInnerY(toY)), "it lands under the pointer");
        from = palette.choiceArea("SEQUENCE");
        x = own.toOuterX(from.x() + 30);
        y = own.toOuterY(from.centerY());
        screen.mouseClicked(x, y, LEFT);
        screen.mouseReleased(x, y, LEFT);
        verify(empty.find(FlowKind.SEQUENCE) != null, "a click in the palette adds too");
        int width = nodes.bounds().width();
        double edgeX = own.toOuterX(nodes.bounds().right() - 0.5), edgeY = own.toOuterY(uiHeight() / 2.0);
        screen.mouseClicked(edgeX, edgeY, LEFT);
        screen.mouseDragged(own.toOuterX(nodes.bounds().right() - 20.5), edgeY, LEFT, 0, 0);
        screen.mouseReleased(own.toOuterX(nodes.bounds().right() - 20.5), edgeY, LEFT);
        draw.run();
        verify(Math.abs(nodes.bounds().width() - Math.max(80, width - 20)) <= 1 && changes[0] == 1, "the edge of a panel changes its width");
        Bounds kept = other.nodeArea(empty.find(FlowKind.TUBE).id);
        Bounds fold = nodes.buttonArea();
        screen.mouseClicked(own.toOuterX(fold.centerX()), own.toOuterY(fold.centerY()), LEFT);
        screen.mouseReleased(own.toOuterX(fold.centerX()), own.toOuterY(fold.centerY()), LEFT);
        draw.run();
        verify(nodes.isFolded() && nodes.bounds().width() < 20 && changes[0] == 2, "its button folds it");
        verify(Math.abs(other.nodeArea(empty.find(FlowKind.TUBE).id).x() - kept.x()) <= 1, "the graph stays in place when a panel folds");
    }

    private void states() {
        for (boolean broken : new boolean[]{false, true}) {
            FlowDemo shown = broken ? FlowDemo.states() : FlowDemo.tank();
            shown.frozen = 201L;
            canvas.setGraph(shown);
            picture(broken ? "states" : "tank", -1000, -1000);
        }
    }
}
