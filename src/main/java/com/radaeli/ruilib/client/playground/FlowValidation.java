package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTransform;
import com.radaeli.ruilib.ui.graph.GraphWire;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.PinRef;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.function.BiConsumer;

/** Builds the first scene of the flow editor with the mouse alone, tries every gesture, and takes pictures. */
final class FlowValidation extends UiScreen {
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
        return new FlowValidation(flow, FlowDemo.canvas(flow), theme, ownScale, folder, name, check);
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
        verify(overlays().size() == 1 && ((ContextMenu) overlays().get(0)).items().size() == 1, "the plus on a wire offers only what fits between");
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

    private void states() {
        for (boolean broken : new boolean[]{false, true}) {
            FlowDemo shown = broken ? FlowDemo.states() : FlowDemo.tank();
            shown.frozen = 201L;
            canvas.setGraph(shown);
            picture(broken ? "states" : "tank", -1000, -1000);
        }
    }
}
