package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.ScrollView;
import com.radaeli.ruilib.ui.Shortcut;
import com.radaeli.ruilib.ui.SidePanel;
import com.radaeli.ruilib.ui.SidePanels;
import com.radaeli.ruilib.ui.SurfaceVariant;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.NodePalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The node canvas on the whole window, at the GUI scale of the game while it leaves enough room. Escape goes back. */
final class FlowDemoScreen extends UiScreen {
    private static final int[] WIDTHS = {130, 130};
    private static final boolean[] FOLDED = {false, true};
    private static final String[][] KEYS = {{"Tab", "add after, or connect"}, {"Enter", "go into the pins"}, {"Ctrl+arrow", "go to a node"},
            {"Arrows", "move the selection"}, {"Shift+click", "add to the selection"}, {"Ctrl+A", "select everything"},
            {"Ctrl+Z / Ctrl+Y", "undo, redo"}, {"Ctrl+C / X / V / D", "copy, cut, paste, duplicate"}, {"Delete", "delete"},
            {"Ctrl+G", "put in a frame"}, {"Shift+Alt+T", "tidy up"}, {"F2", "write"}, {"1 / 2", "show all, selection"}, {"[ / ]", "fold the panels"}, {"#", "try 200 nodes"}};

    private final Screen parent;
    private final NodeCanvas canvas;

    FlowDemoScreen(Screen parent, UiTheme theme) {
        this(parent, theme, FlowDemo.tank());
    }

    private FlowDemoScreen(Screen parent, UiTheme theme, FlowDemo flow) { this(parent, theme, flow, FlowDemo.canvas(flow)); }

    private FlowDemoScreen(Screen parent, UiTheme theme, FlowDemo flow, NodeCanvas canvas) {
        super(Component.literal("Flow editor"), panels(flow, canvas), theme);
        this.parent = parent;
        this.canvas = canvas;
        SidePanels panels = (SidePanels) root();
        shortcuts().bind(Shortcut.character('['), Component.literal("Fold the nodes"), () -> panels.left().setFolded(!panels.left().isFolded()));
        shortcuts().bind(Shortcut.character(']'), Component.literal("Fold the keys"), () -> panels.right().setFolded(!panels.right().isFolded()));
        shortcuts().bind(Shortcut.character('#'), Component.literal("Try 200 nodes"), () -> {
            FlowDemo large = FlowDemo.large(200);
            canvas.setGraph(large, large);
        });
    }

    /** What can be added at the left, the keys at the right, as wide as they were the last time. */
    static SidePanels panels(FlowDemo flow, NodeCanvas canvas) {
        ScrollView keys = new ScrollView(3).setSurface(SurfaceVariant.PLAIN);
        for (String[] each : KEYS) {
            keys.add(new Label(Component.literal(each[0])));
            keys.add(new Label(Component.literal(each[1]), 0xFF9AA4B2));
        }
        return new SidePanels(remembered(0, new SidePanel(Component.literal("Nodes"), new NodePalette(canvas).setChoices(flow.everything()))), canvas,
                remembered(1, new SidePanel(Component.literal("Keys"), keys)));
    }

    private static SidePanel remembered(int side, SidePanel panel) {
        panel.setPanelWidth(WIDTHS[side]).setFolded(FOLDED[side]);
        return panel.setOnChange(() -> {
            WIDTHS[side] = panel.panelWidth();
            FOLDED[side] = panel.isFolded();
        });
    }

    @Override
    protected void init() {
        super.init();
        focusComponent(canvas);
    }

    @Override
    protected int uiPixelScale(int windowWidth, int windowHeight) {
        return guiScaleWithRoom(windowWidth, windowHeight, 600, 320);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }
}
