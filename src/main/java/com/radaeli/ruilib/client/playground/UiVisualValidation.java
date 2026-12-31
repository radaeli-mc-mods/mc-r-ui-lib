package com.radaeli.ruilib.client.playground;

import com.mojang.blaze3d.platform.NativeImage;
import com.radaeli.ruilib.ui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * Second part of the automated validation: real frames at GUI scales 1 to 4, with and without a scale of
 * the screen's own. It reads back pixels at the edges of clips and leaves the pictures for a person to look at.
 */
final class UiVisualValidation {
    private final Queue<Runnable> steps = new ArrayDeque<>();
    private BooleanSupplier ready = () -> true;

    /** Dark metal and brass, square corners: far from both bundled themes. */
    private static final UiTheme BRASS = new UiTheme(new UiPalette(0xE6141416, 0xF2262628, 0xFF353535, 0xFF9E6947, 0xFF464647,
            0xFFF6EDD8, 0xFFB6AEA1, 0xFFCEA05A, 0xFF3B3B3C, 0xFF595858, 0xFF2B2B2B, 0xFF676161, 0xFFF7CB6C, 0x99000000,
            0xFF8DB86B, 0xFFF7CB6C, 0xFFE5534B), new UiTokens(Insets.all(8), Insets.all(6), 4, 8, 16, Insets.symmetric(10, 5),
            64, 20, UiTypography.DEFAULT, new UiRadii(0, 0, 0, 0), UiMotion.DEFAULT));

    UiVisualValidation(Path output, BiConsumer<Boolean, String> check) {
        steps.add(() -> FlowValidation.inPlayground(check));
        for (int scale = 1; scale <= 4; scale++) {
            int guiScale = scale;
            for (int own = 0; own <= 3; own++) {
                int ownScale = own;
                for (UiTheme theme : List.of(UiTheme.DARK, UiTheme.WORKSHOP)) {
                    String name = "overlays-" + label(theme) + "-gui" + scale + "-own" + own;
                    steps.add(() -> {
                        useGuiScale(guiScale);
                        Scene scene = new Scene(theme, ownScale, output.resolve(name + ".png"), check, name);
                        ready = () -> scene.done;
                        Minecraft.getInstance().setScreen(scene);
                    });
                }
            }
            for (int own = 0; own <= 3; own++) {
                for (UiTheme theme : List.of(UiTheme.DARK, UiTheme.WORKSHOP, BRASS)) {
                    // Colors change nothing in the gestures, so the other themes go once.
                    if (theme != UiTheme.DARK && (own != 2 || scale != 2)) continue;
                    FlowValidation flow = FlowValidation.of(theme, own, output.resolve("flow"),
                            label(theme) + "-gui" + scale + "-own" + own, check);
                    steps.add(() -> {
                        useGuiScale(guiScale);
                        ready = flow::done;
                        Minecraft.getInstance().setScreen(flow);
                    });
                }
            }
            for (var layout : UiPlaygroundScreen.builtInLayouts()) {
                for (UiTheme theme : List.of(UiTheme.DARK, UiTheme.WORKSHOP)) {
                    steps.add(() -> {
                        useGuiScale(guiScale);
                        UiLayoutShots shot = UiLayoutShots.of(layout.id(), theme, output.resolve("layouts")
                                .resolve(layout.id() + "-" + label(theme) + "-gui" + guiScale + ".png"));
                        ready = shot::taken;
                        Minecraft.getInstance().setScreen(shot);
                    });
                }
            }
        }
    }

    private static String label(UiTheme theme) { return theme == UiTheme.DARK ? "dark" : theme == BRASS ? "brass" : "workshop"; }

    private static void useGuiScale(int scale) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.guiScale().get() == scale && minecraft.getWindow().getGuiScale() == scale) return;
        minecraft.options.guiScale().set(scale);
        minecraft.resizeDisplay();
    }

    /** Starts the next picture once the last one is taken. Returns true when none is left. */
    boolean advance() {
        if (!ready.getAsBoolean()) return false;
        Runnable next = steps.poll();
        if (next == null) return true;
        next.run();
        return false;
    }

    /** Pure colors under a fractional zoom, one through a clip and one in a batch, to read their edges back. */
    private static final class EdgeProbe extends UiComponent {
        static final int CLIPPED = 0xFFFF0000;
        static final int BATCHED = 0xFF00FF00;
        static final int NESTED = 0xFF0000FF;
        static final Bounds CLIP = new Bounds(5, 3, 31, 17);
        static final Bounds BATCH = new Bounds(45, 3, 21, 17);
        /** At this zoom no edge falls on the middle of a pixel, which could go either way. */
        final UiTransform zoom = new UiTransform(1, 1, 0.6);

        @Override protected UiSize measureIntrinsic(Font font, UiTheme theme, int width, int height) { return new UiSize(60, 24); }

        UiTransform placed() { return zoom.within(UiTransform.translated(bounds().x(), bounds().y())); }

        @Override
        public void render(UiContext context) {
            UiPaint.rect(context, bounds(), 0xFF000000);
            var pose = context.graphics().pose();
            pose.pushPose();
            placed().applyTo(pose);
            try (UiClip outer = UiClip.push(context, CLIP)) {
                UiPaint.rect(context, new Bounds(-100, -100, 400, 400), CLIPPED);
                try (UiClip inner = UiClip.push(context, new Bounds(20, -50, 100, 100))) {
                    UiPaint.rect(context, new Bounds(-100, -100, 400, 400), NESTED);
                }
                // Back in the outer clip, whose exact edge must hold again.
                UiPaint.rect(context, new Bounds(-100, 11, 400, 400), CLIPPED);
            }
            new UiQuads().quad(BATCH.x(), BATCH.y(), BATCH.right(), BATCH.y(), BATCH.right(), BATCH.bottom(),
                    BATCH.x(), BATCH.bottom(), BATCHED).draw(context);
            pose.popPose();
        }
    }

    private static final class Scene extends UiScreen {
        private final int ownScale;
        private final Path file;
        private final BiConsumer<Boolean, String> check;
        private final String name;
        private final EdgeProbe edges = new EdgeProbe();
        private final ZoomDemo zoom = new ZoomDemo();
        private final Button anchor = new Button(Component.literal("Anchor"), () -> { });
        private final ScrollView list = new ScrollView(2);
        private int frames;
        private boolean done;

        Scene(UiTheme theme, int ownScale, Path file, BiConsumer<Boolean, String> check, String name) {
            super(Component.literal("Overlay picture"), new AbsoluteLayout(), theme);
            this.ownScale = ownScale;
            this.file = file;
            this.check = check;
            this.name = name;
            for (int i = 0; i < 12; i++) list.add(new Button(Component.literal("Row " + i), () -> { }));
            zoom.setZoom(2);
        }

        @Override protected int uiPixelScale(int windowWidth, int windowHeight) { return ownScale; }

        @Override
        protected void layoutRoot(UiTheme theme) {
            AbsoluteLayout root = (AbsoluteLayout) root();
            for (UiComponent child : List.copyOf(root.children())) root.remove(child);
            root.addAt(edges, new Bounds(5, 5, 60, 24));
            root.addAt(zoom, new Bounds(5, 34, 150, 70));
            root.addAt(list, new Bounds(5, uiHeight() - 75, 90, 70));
            root.addAt(anchor, new Bounds(uiWidth() - 70, uiHeight() - 30, 60, 20));
            super.layoutRoot(theme);
        }

        private void verify(boolean success, String what) { check.accept(success, name + ": " + what); }

        /** Pixels per unit of this screen. */
        private double unit() { return ownScale == 0 ? Minecraft.getInstance().getWindow().getGuiScale() : ownScale; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            if (done) {
                super.render(graphics, -1000, -1000, 0);
                return;
            }
            if (frames++ == 0) {
                Popover popover = OverlayDemos.popover(anchor, value -> { });
                super.render(graphics, -1000, -1000, 0);
                geometry();
                showOverlay(popover);
                Bounds at = popover.bounds();
                verify(at.bottom() <= anchor.bounds().y() || at.right() <= anchor.bounds().x(), "popover turns at the edge without covering its anchor");
                verify(at.x() >= 0 && at.y() >= 0 && at.right() <= uiWidth() && at.bottom() <= uiHeight(), "popover stays on the screen");
                click(anchor.bounds().centerX(), anchor.bounds().centerY());
                verify(!popover.isOpen(), "an outside click at the screen's own scale closes the popover");
                showOverlay(OverlayDemos.popover(anchor, value -> { }));
                ContextMenu menu = new ContextMenu(75, 40, OverlayDemos.menuItems(value -> { }));
                showOverlay(menu);
                keyPressed(GLFW.GLFW_KEY_END, 0, 0);
                for (int i = 0; i < 2; i++) keyPressed(GLFW.GLFW_KEY_UP, 0, 0);
                keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
                verify(overlays().size() == 3 && menu.openSubmenu() != null, "arrows open the submenu");
                for (UiOverlay overlay : overlays()) {
                    Bounds bounds = overlay.bounds();
                    verify(bounds.x() >= 0 && bounds.y() >= 0 && bounds.right() <= uiWidth() && bounds.bottom() <= uiHeight(), "overlays stay on the screen");
                }
                return;
            }
            // The pointer rests on the disabled item, whose reason shows as the tooltip.
            Bounds disabled = ((ContextMenu) overlays().get(1)).itemBounds(2);
            Bounds pointer = toGui(new Bounds(disabled.x() + 20, disabled.centerY(), 1, 1));
            super.render(graphics, pointer.x(), pointer.y(), 0);
            try (NativeImage image = UiLayoutShots.save(graphics, file)) {
                edge(image, EdgeProbe.CLIP, EdgeProbe.CLIPPED, "clip under a zoom ends at its pixel");
                edge(image, EdgeProbe.BATCH, EdgeProbe.BATCHED, "batched quad fills its pixels");
                double x = edges.placed().toOuterX(20.0 + 6) * unit();
                verify(pixel(image, (int) x, (int) (edges.placed().toOuterY(6) * unit())) == EdgeProbe.NESTED, "nested clip draws inside both");
            }
            done = true;
        }

        private void click(double x, double y) {
            UiTransform toGui = uiTransform();
            mouseClicked(toGui.toOuterX(x), toGui.toOuterY(y), 0);
            mouseReleased(toGui.toOuterX(x), toGui.toOuterY(y), 0);
        }

        private void geometry() {
            Minecraft minecraft = Minecraft.getInstance();
            verify(uiWidth() == (int) Math.ceil(minecraft.getWindow().getWidth() / unit())
                    && uiHeight() == (int) Math.ceil(minecraft.getWindow().getHeight() / unit()), "the tree gets the whole window");
            verify(root().bounds().width() == uiWidth(), "root fills the screen's own size");
            Bounds jei = toGui(jeiGuiBounds());
            verify(Math.abs(jei.width() - width) <= 1 && Math.abs(jei.height() - height) <= 1, "JEI is told the area in GUI units");
            Bounds card = zoom.cardBounds(0);
            click(card.centerX(), card.centerY());
            verify(zoom.marked() == 0, "a click lands on scaled content");
        }

        private static int pixel(NativeImage image, int x, int y) {
            int abgr = image.getPixelRGBA(x, y);
            return 0xFF000000 | (abgr & 0xFF) << 16 | abgr & 0xFF00 | abgr >> 16 & 0xFF;
        }

        private void edge(NativeImage image, Bounds inner, int color, String what) {
            UiTransform placed = edges.placed();
            int left = (int) Math.round(placed.toOuterX(inner.x()) * unit());
            int right = (int) Math.round(placed.toOuterX(inner.right()) * unit());
            int top = (int) Math.round(placed.toOuterY(inner.y()) * unit());
            int bottom = (int) Math.round(placed.toOuterY(inner.bottom()) * unit());
            // The lower strip has the same color from side to side.
            int y = bottom - 1;
            boolean inside = pixel(image, left, y) == color && pixel(image, right - 1, y) == color && pixel(image, left, top) == color;
            boolean outside = pixel(image, left - 1, y) == 0xFF000000 && pixel(image, right, y) == 0xFF000000
                    && pixel(image, left, bottom) == 0xFF000000 && pixel(image, left, top - 1) == 0xFF000000;
            verify(inside && outside, what + " (inside " + inside + ", outside " + outside + ")");
        }
    }
}
